package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import java.sql.Blob;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Types;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * The database side of the tab's document actions, through legacy's own code:
 *
 * <ul>
 *   <li>{@code FTA_304_TENUREMAP.mainline('GET', …)} — the Exhibit A image and FTA304's header;
 *   <li>{@code FTA_305_FEATUREMAP.mainline('GET', …)} — one map feature's image
 *       ({@code TENURE_APPLICATION_MF_IMAGE}) and FTA305's header;
 *   <li>{@code FTA_307_UPLOAD_EXHIBIT_A.mainline} — {@code GET_BLOB} (creates the
 *       {@code TENURE_APPLICATION_IMAGE} row when there is none, empties it otherwise, and locks
 *       it), the file written into that BLOB, then {@code UPLOAD} (sets the application's image
 *       type to PDF and stamps both rows), as Fta307UploadExhibitAAction did;
 *   <li>{@code FTA_FIND_CONFLICT} — FindConflictsValidator's unresolved-conflict check;
 *   <li>{@code FTA_GET_CP_DOCUMENT_URI} / {@code FTA_GET_ADJUDICATION_RPT_URI} — the issued
 *       permit's and the adjudication report's recorded links.
 * </ul>
 */
@Repository
public class TenureAppDocumentsDao {

  /** The application, when it is on the file (directly or by a map feature). */
  private static final String TARGET_SQL =
      """
      SELECT ta.tenure_application_state_code AS state_code,
             ta.image_create_in_progress_ind  AS regen_ind,
             ta.current_assigned_to           AS assigned_to,
             ta.revision_count                AS revision_count,
             tai.revision_count               AS image_revision_count
        FROM the.tenure_application ta
        LEFT JOIN the.tenure_application_image tai ON tai.tenure_app_id = ta.tenure_app_id
       WHERE ta.tenure_app_id = :tenureAppId
         AND (ta.forest_file_id = :forestFileId
              OR EXISTS (SELECT 1 FROM the.tenure_application_map_feature tamf
                          WHERE tamf.tenure_app_id = ta.tenure_app_id
                            AND tamf.forest_file_id = :forestFileId))
      """;

  private static final String EXHIBIT_A_CALL =
      "DECLARE"
          + " v_action VARCHAR2(30) := 'GET';"
          + " v_app VARCHAR2(30) := ?;"
          + " v_file VARCHAR2(4000); v_type VARCHAR2(4000); v_desc VARCHAR2(4000);"
          + " v_date VARCHAR2(4000); v_scale VARCHAR2(4000); v_to VARCHAR2(4000);"
          + " v_area VARCHAR2(4000); v_err VARCHAR2(4000); v_cascade VARCHAR2(4000);"
          + " v_client VARCHAR2(4000); v_bcgs VARCHAR2(4000); v_datum VARCHAR2(4000);"
          + " v_rev_by VARCHAR2(4000); v_rev_date VARCHAR2(4000); v_utm VARCHAR2(4000);"
          + " v_mime VARCHAR2(4000); v_image BLOB;"
          + " BEGIN the.fta_304_tenuremap.mainline(v_action, v_app, v_file, v_type, v_desc,"
          + " v_date, v_scale, v_to, v_area, v_err, v_cascade, v_client, v_bcgs, v_datum,"
          + " v_rev_by, v_rev_date, v_utm, v_mime, v_image);"
          + " ? := v_err; ? := v_file; ? := v_type; ? := v_desc; ? := v_date; ? := v_scale;"
          + " ? := v_to; ? := v_area; ? := v_cascade; ? := v_client; ? := v_bcgs; ? := v_datum;"
          + " ? := v_rev_by; ? := v_rev_date; ? := v_utm; ? := v_mime; ? := v_image; END;";

  /**
   * Legacy's two passes in one block: GET_BLOB, the file appended to the locked, emptied BLOB
   * (legacy's {@code blob.putBytes(1, …)}), UPLOAD. Then — the client's request (Future FTA list
   * item 29), not legacy — the application is flagged as having an Exhibit A: UPLOAD never sets
   * {@code IMAGE_CREATED_IND}, so an upload to an application without an image (whose image row
   * GET_BLOB creates) stayed "N" and could not be opened.
   */
  private static final String UPLOAD_CALL =
      "DECLARE"
          + " v_action VARCHAR2(30) := 'GET_BLOB';"
          + " v_app VARCHAR2(30) := ?;"
          + " v_blob BLOB;"
          + " v_type VARCHAR2(30); v_assigned VARCHAR2(30);"
          + " v_user VARCHAR2(100) := ?;"
          + " v_rev VARCHAR2(30) := ?;"
          + " v_tai_rev VARCHAR2(30) := ?;"
          + " v_err VARCHAR2(4000);"
          + " v_src BLOB := ?;"
          + " BEGIN"
          + " the.fta_307_upload_exhibit_a.mainline(v_action, v_app, v_blob, v_type, v_assigned,"
          + " v_user, v_rev, v_tai_rev, v_err);"
          + " IF v_err IS NULL THEN"
          + "   IF DBMS_LOB.GETLENGTH(v_src) > 0 THEN DBMS_LOB.APPEND(v_blob, v_src); END IF;"
          + "   v_action := 'UPLOAD';"
          + "   the.fta_307_upload_exhibit_a.mainline(v_action, v_app, v_blob, v_type,"
          + "   v_assigned, v_user, v_rev, v_tai_rev, v_err);"
          + " END IF;"
          + " IF v_err IS NULL THEN"
          + "   UPDATE the.tenure_application SET image_created_ind = 'Y'"
          + "    WHERE tenure_app_id = TO_NUMBER(v_app) AND NVL(image_created_ind, 'N') <> 'Y';"
          + " END IF;"
          + " ? := v_err; END;";

  /** The map feature, when its application is on the file (as {@link #TARGET_SQL}). */
  private static final String FEATURE_ON_FILE_SQL =
      """
      SELECT COUNT(*)
        FROM the.tenure_application_map_feature tamf
        JOIN the.tenure_application ta ON ta.tenure_app_id = tamf.tenure_app_id
       WHERE tamf.map_feature_id = :mapFeatureId
         AND (ta.forest_file_id = :forestFileId
              OR EXISTS (SELECT 1 FROM the.tenure_application_map_feature f
                          WHERE f.tenure_app_id = ta.tenure_app_id
                            AND f.forest_file_id = :forestFileId))
      """;

  /** FTA_305_FEATUREMAP's GET: its 24 outputs, then the image. */
  private static final String FEATURE_IMAGE_CALL =
      "DECLARE"
          + " v_action VARCHAR2(30) := 'GET';"
          + " v_mf VARCHAR2(4000) := ?;"
          + " v_type VARCHAR2(4000); v_file VARCHAR2(4000); v_cp VARCHAR2(4000);"
          + " v_cb VARCHAR2(4000); v_chart VARCHAR2(4000); v_block VARCHAR2(4000);"
          + " v_ftype VARCHAR2(4000); v_desc VARCHAR2(4000); v_date VARCHAR2(4000);"
          + " v_scale VARCHAR2(4000); v_to VARCHAR2(4000); v_area VARCHAR2(4000);"
          + " v_length VARCHAR2(4000); v_err VARCHAR2(4000); v_cascade VARCHAR2(4000);"
          + " v_client VARCHAR2(4000); v_bcgs VARCHAR2(4000); v_datum VARCHAR2(4000);"
          + " v_rev_by VARCHAR2(4000); v_rev_date VARCHAR2(4000); v_utm VARCHAR2(4000);"
          + " v_hide_cp VARCHAR2(4000); v_mime VARCHAR2(4000); v_image BLOB;"
          + " BEGIN the.fta_305_featuremap.mainline(v_action, v_mf, v_type, v_file, v_cp, v_cb,"
          + " v_chart, v_block, v_ftype, v_desc, v_date, v_scale, v_to, v_area, v_length, v_err,"
          + " v_cascade, v_client, v_bcgs, v_datum, v_rev_by, v_rev_date, v_utm, v_hide_cp,"
          + " v_mime, v_image);"
          + " ? := v_err; ? := v_type; ? := v_file; ? := v_cp; ? := v_cb; ? := v_chart;"
          + " ? := v_block; ? := v_ftype; ? := v_desc; ? := v_date; ? := v_scale; ? := v_to;"
          + " ? := v_area; ? := v_cascade; ? := v_client; ? := v_bcgs; ? := v_datum;"
          + " ? := v_rev_by; ? := v_rev_date; ? := v_utm; ? := v_hide_cp; ? := v_mime;"
          + " ? := v_image; END;";

  private static final String FIND_CONFLICT_SQL = "SELECT the.fta_find_conflict(?) FROM dual";
  private static final String CP_DOCUMENT_URI_SQL =
      "SELECT the.fta_get_cp_document_uri(?) FROM dual";
  private static final String ADJUDICATION_URI_SQL =
      "SELECT the.fta_get_adjudication_rpt_uri(?) FROM dual";

  /** The application's state and what Upload Exhibit A passes back to legacy's package. */
  public record Target(
      String stateCode,
      boolean regenInProgress,
      String assignedTo,
      String revisionCount,
      String imageRevisionCount) {}

  /** What {@code FTA_304_TENUREMAP.GET} returned; {@code image} is null when none is stored. */
  public record ExhibitA(
      String error,
      String forestFileId,
      String fileType,
      String description,
      String submissionDate,
      String imageScale,
      String submittedTo,
      String submissionArea,
      String cascadeSplitCode,
      String clientName,
      String bcgsMapSheetReferences,
      String datum,
      String revisedBy,
      String revisedDate,
      String utmZone,
      String mimeType,
      byte[] image) {}

  /**
   * What {@code FTA_305_FEATUREMAP.GET} returned for one map feature; {@code image} is null when
   * none is stored. {@code submissionArea} is the feature's own area, as the package formats it.
   */
  public record FeatureImage(
      String error,
      String featureTypeCode,
      String forestFileId,
      String cuttingPermitId,
      String cutBlockId,
      String chartAreaId,
      String mapBlockId,
      String fileType,
      String description,
      String submissionDate,
      String imageScale,
      String submittedTo,
      String submissionArea,
      String cascadeSplitCode,
      String clientName,
      String bcgsMapSheetReferences,
      String datum,
      String revisedBy,
      String revisedDate,
      String utmZone,
      boolean hideCuttingPermit,
      String mimeType,
      byte[] image) {}

  /** The lookup found more than one recorded document (the function's TOO_MANY_ROWS). */
  public static class AmbiguousDocumentException extends RuntimeException {
    AmbiguousDocumentException(Throwable cause) {
      super(cause);
    }
  }

  private final NamedParameterJdbcTemplate named;
  private final JdbcTemplate jdbc;

  public TenureAppDocumentsDao(NamedParameterJdbcTemplate named) {
    this.named = named;
    this.jdbc = named.getJdbcTemplate();
  }

  /** The application, when it is on the file. */
  public Optional<Target> target(String forestFileId, long tenureAppId) {
    List<Target> rows = named.query(
        TARGET_SQL,
        new MapSqlParameterSource()
            .addValue("forestFileId", forestFileId)
            .addValue("tenureAppId", tenureAppId, Types.NUMERIC),
        (rs, n) -> new Target(
            rs.getString("state_code"),
            "Y".equals(trim(rs.getString("regen_ind"))),
            trim(rs.getString("assigned_to")),
            rs.getString("revision_count"),
            rs.getString("image_revision_count")));
    return rows.stream().findFirst();
  }

  /** FTA_304_TENUREMAP's GET, the image read while the call's connection is open. */
  public ExhibitA exhibitA(long tenureAppId) {
    return jdbc.execute(
        (Connection con) -> con.prepareCall(EXHIBIT_A_CALL),
        (CallableStatement cs) -> {
          cs.setString(1, Long.toString(tenureAppId));
          for (int i = 2; i <= 17; i++) {
            cs.registerOutParameter(i, Types.VARCHAR);
          }
          cs.registerOutParameter(18, Types.BLOB);
          cs.execute();
          Blob blob = cs.getBlob(18);
          byte[] image = null;
          if (blob != null) {
            long length = blob.length();
            image = length == 0 ? new byte[0] : blob.getBytes(1, (int) length);
            blob.free();
          }
          return new ExhibitA(
              cs.getString(2), cs.getString(3), cs.getString(4), cs.getString(5),
              cs.getString(6), cs.getString(7), cs.getString(8), cs.getString(9),
              cs.getString(10), cs.getString(11), cs.getString(12), cs.getString(13),
              cs.getString(14), cs.getString(15), cs.getString(16), trim(cs.getString(17)),
              image);
        });
  }

  /** Whether the map feature's application is on the file. */
  public boolean featureOnFile(String forestFileId, long mapFeatureId) {
    Integer n = named.queryForObject(
        FEATURE_ON_FILE_SQL,
        new MapSqlParameterSource()
            .addValue("forestFileId", forestFileId)
            .addValue("mapFeatureId", mapFeatureId, Types.NUMERIC),
        Integer.class);
    return n != null && n > 0;
  }

  /** FTA_305_FEATUREMAP's GET, the image read while the call's connection is open. */
  public FeatureImage featureImage(long mapFeatureId) {
    return jdbc.execute(
        (Connection con) -> con.prepareCall(FEATURE_IMAGE_CALL),
        (CallableStatement cs) -> {
          cs.setString(1, Long.toString(mapFeatureId));
          for (int i = 2; i <= 23; i++) {
            cs.registerOutParameter(i, Types.VARCHAR);
          }
          cs.registerOutParameter(24, Types.BLOB);
          cs.execute();
          Blob blob = cs.getBlob(24);
          byte[] image = null;
          if (blob != null) {
            long length = blob.length();
            image = length == 0 ? new byte[0] : blob.getBytes(1, (int) length);
            blob.free();
          }
          return new FeatureImage(
              cs.getString(2), trim(cs.getString(3)), cs.getString(4), cs.getString(5),
              cs.getString(6), cs.getString(7), cs.getString(8), cs.getString(9),
              cs.getString(10), cs.getString(11), cs.getString(12), cs.getString(13),
              cs.getString(14), cs.getString(15), cs.getString(16), cs.getString(17),
              cs.getString(18), cs.getString(19), cs.getString(20), cs.getString(21),
              "Y".equals(trim(cs.getString(22))), trim(cs.getString(23)), image);
        });
  }

  /** FTA_FIND_CONFLICT: 'Y' unresolved conflicts without exclusion, 'W' only excluded, 'N'. */
  public String findConflict(long tenureAppId) {
    return jdbc.queryForObject(FIND_CONFLICT_SQL, String.class, Long.toString(tenureAppId));
  }

  /**
   * Stores the file as the application's Exhibit A (in the caller's transaction).
   *
   * @return the package's {@code p_error_message} (blank when it passed)
   */
  public String uploadExhibitA(
      long tenureAppId, byte[] content, String userId, Target target) {
    return jdbc.execute(
        (Connection con) -> con.prepareCall(UPLOAD_CALL),
        (CallableStatement cs) -> {
          Blob source = cs.getConnection().createBlob();
          try {
            source.setBytes(1, content);
            cs.setString(1, Long.toString(tenureAppId));
            cs.setString(2, userId);
            cs.setString(3, target.revisionCount());
            cs.setString(4, target.imageRevisionCount());
            cs.setBlob(5, source);
            cs.registerOutParameter(6, Types.VARCHAR);
            cs.execute();
            return cs.getString(6);
          } finally {
            source.free();
          }
        });
  }

  /** FTA_GET_CP_DOCUMENT_URI: the issued permit's recorded link, or null when none. */
  public String cpDocumentUri(long tenureAppId) {
    return uri(CP_DOCUMENT_URI_SQL, tenureAppId);
  }

  /** FTA_GET_ADJUDICATION_RPT_URI: the adjudication report's recorded link, or null. */
  public String adjudicationReportUri(long tenureAppId) {
    return uri(ADJUDICATION_URI_SQL, tenureAppId);
  }

  /**
   * Both functions SELECT … INTO one link. Called from SQL, finding none returns null; finding
   * several (a permit issued twice — ISSUE_PERMIT's clean-up of the earlier documents deletes
   * nothing) raises ORA-01422.
   */
  private String uri(String sql, long tenureAppId) {
    try {
      String uri = jdbc.queryForObject(sql, String.class, Long.toString(tenureAppId));
      return uri == null || uri.isBlank() ? null : uri.trim();
    } catch (DataAccessException e) {
      String why = e.getMostSpecificCause().getMessage();
      if (why != null && why.contains("ORA-01422")) {
        throw new AmbiguousDocumentException(e);
      }
      throw e;
    }
  }

  private static String trim(String s) {
    return s == null ? null : s.trim();
  }
}
