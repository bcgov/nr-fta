package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import ca.bc.gov.nrs.fta.shared.dto.CodeOptionDto;
import java.sql.Blob;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.Optional;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.WKBReader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * The database side of Regenerate Exhibit A, through legacy's own code where legacy had it:
 *
 * <ul>
 *   <li>reads — the application and its map features (the columns legacy FTA's exaregen DAOs
 *       read), {@code FTA_SUBMISSION.FTA_TA_EXHIBITA_INFO_GET} (area, region, district,
 *       management unit, amendment), {@code GEOMETRY_GET} (each feature's shape, handed over as
 *       WKB), {@code COMMUNICATION_SITE_GET} / {@code REAL_PROPERTY_PROJECT_GET} (label names),
 *       and the feature action comments ({@code FEATURE_ACTION_COMMENTS_GET}'s query);
 *   <li>the request — {@code SET_IMAGE_REGEN_IN_PROGRESS} (FTA306's in-progress flag);
 *   <li>the result — legacy RenderAgent's writes: {@code TENURE_APP_IMG_BLOB_UPD} and
 *       {@code TENURE_APPLICATION_IMG_UPD} for the Exhibit A, {@code TEN_MAP_FTR_IMG_BLOB_UPD}
 *       and {@code TEN_MAP_FEATURE_IMG_UPD} per feature, {@code SET_IMAGE_GENERATION_COMPLETE},
 *       {@code IMAGE_CREATED_IND_UPD} and {@code UPDATE_DRAFT};
 *   <li>a failure — {@code SET_IMAGE_GENERATION_COMPLETE}, so the flag does not stay set.
 * </ul>
 */
@Repository
public class ExhibitADao {

  /** The application row (legacy exaregen TenureApplicationDAO.fetch). */
  public record AppRow(
      long tenureAppId,
      String typeCode,
      String forestFileId,
      String cuttingPermitId,
      String bcgsMapsheetNo,
      String landDistrict,
      String pulpwoodAgreement,
      Integer utmZone,
      long submissionId) {}

  /** FTA_TA_EXHIBITA_INFO_GET's first row. */
  public record Info(
      double areaOrLength,
      String fileTypeCode,
      String forestRegion,
      String forestDistrict,
      String mgmtUnitTypeDescr,
      String mgmtUnitId,
      String amendmentId) {}

  /** A TENURE_APPLICATION_MAP_FEATURE row. */
  public record FeatureRow(
      long mapFeatureId,
      String featureTypeCode,
      String forestFileId,
      String cuttingPermitId,
      String cutBlockId,
      String permitBlockId,
      String mapBlockId,
      String amendmentId,
      double objectArea,
      double objectLength,
      String bcgsMapsheetNo,
      String landDistrict,
      String pulpwoodAgreement,
      Integer utmZone) {}

  /** A FEATURE_ACTION_COMMENT row. */
  public record CommentRow(
      long mapFeatureId,
      String overlapDescription,
      String featureCommentTypeCode,
      String additionalActionShortCmt) {}

  /** What a stored image records about itself (DBRenderedImage). */
  public record ImageInfo(
      String sizeCode,
      String orientationCode,
      double metersPerPixel,
      int imageScale,
      int height,
      int width) {}

  private static final String APP_SQL =
      """
      SELECT tenure_app_id, tenure_application_type_code, forest_file_id, cutting_permit_id,
             bcgs_mapsheet_no, land_district, pulpwood_agreement, utm_zone, submission_id
        FROM the.tenure_application
       WHERE tenure_app_id = ?
      """;

  private static final String FEATURES_SQL =
      """
      SELECT map_feature_id, feature_type_code, forest_file_id, cutting_permit_id, cut_block_id,
             permit_block_id, map_block_id, amendment_id, object_area, object_length,
             bcgs_mapsheet_no, land_district, pulpwood_agreement, utm_zone
        FROM the.tenure_application_map_feature
       WHERE tenure_app_id = ?
       ORDER BY map_feature_id
      """;

  /** FEATURE_ACTION_COMMENTS_GET's query, ordered for a stable page. */
  private static final String COMMENTS_SQL =
      """
      SELECT fac.map_feature_id, fac.overlap_description, fac.feature_comment_type_code,
             fac.additional_action_short_cmt
        FROM the.feature_action_comment fac
        JOIN the.tenure_application_map_feature tamf ON tamf.map_feature_id = fac.map_feature_id
        JOIN the.tenure_application ta ON ta.tenure_app_id = tamf.tenure_app_id
       WHERE ta.tenure_app_id = ?
         AND ta.submission_id = ?
       ORDER BY fac.map_feature_id
      """;

  private static final String INFO_CALL =
      "DECLARE v_c SYS_REFCURSOR; v_e VARCHAR2(4000); v_m VARCHAR2(4000);"
          + " BEGIN v_c := the.fta_submission.fta_ta_exhibita_info_get(?, v_e, v_m);"
          + " ? := v_c; ? := v_e; ? := v_m; END;";

  /** GEOMETRY_GET's shape as WKB; null when the feature has none. */
  private static final String GEOMETRY_CALL =
      "DECLARE v_c SYS_REFCURSOR; v_g MDSYS.SDO_GEOMETRY; v_e VARCHAR2(4000);"
          + " v_m VARCHAR2(4000); v_wkb BLOB;"
          + " BEGIN v_c := the.fta_submission.geometry_get(?, v_e, v_m);"
          + " BEGIN FETCH v_c INTO v_g; EXCEPTION WHEN OTHERS THEN v_g := NULL; END;"
          + " IF v_c%ISOPEN THEN CLOSE v_c; END IF;"
          + " IF v_g IS NOT NULL THEN v_wkb := SDO_UTIL.TO_WKBGEOMETRY(v_g); END IF;"
          + " ? := v_wkb; ? := v_e; ? := v_m; END;";

  private static final String NAME_CALL =
      "DECLARE v_c SYS_REFCURSOR; v_e VARCHAR2(4000); v_m VARCHAR2(4000);"
          + " BEGIN v_c := the.fta_submission.%s(?, ?, v_e, v_m);"
          + " ? := v_c; ? := v_e; ? := v_m; END;";

  private static final String REGEN_IN_PROGRESS_CALL =
      "BEGIN the.fta_submission.set_image_regen_in_progress(?, ?); END;";

  private static final String GENERATION_COMPLETE_CALL =
      "BEGIN the.fta_submission.set_image_generation_complete(?); END;";

  /**
   * The Exhibit A into TENURE_APPLICATION_IMAGE and its description onto the application. Legacy
   * skipped the BLOB when the application had no image row; the row is created first, as
   * FTA_307_UPLOAD_EXHIBIT_A's GET_BLOB does, so a first image is not lost.
   */
  private static final String STORE_EXHIBIT_CALL =
      "DECLARE v_id NUMBER := ?; v_user VARCHAR2(30) := ?; v_src BLOB := ?;"
          + " v_c SYS_REFCURSOR; v_blob BLOB; v_e VARCHAR2(4000); v_m VARCHAR2(4000);"
          + " v_n NUMBER;"
          + " BEGIN"
          + " SELECT COUNT(*) INTO v_n FROM the.tenure_application_image WHERE tenure_app_id = v_id;"
          + " IF v_n = 0 THEN"
          + "  INSERT INTO the.tenure_application_image (tenure_app_id, exhibit_a_image,"
          + "  revision_count, entry_userid, entry_timestamp, update_userid, update_timestamp)"
          + "  VALUES (v_id, EMPTY_BLOB(), 1, v_user, SYSDATE, v_user, SYSDATE);"
          + " END IF;"
          + " v_c := the.fta_submission.tenure_app_img_blob_upd(v_id, v_e, v_m);"
          + " IF v_e IS NULL THEN"
          + "  FETCH v_c INTO v_blob; CLOSE v_c;"
          + "  DBMS_LOB.APPEND(v_blob, v_src);"
          + "  the.fta_submission.tenure_application_img_upd(v_id, 'PDF', ?, ?, ?, ?, ?, ?, v_user,"
          + "  v_e, v_m);"
          + " END IF;"
          + " ? := v_e; ? := v_m; END;";

  /** A feature's PDF into TENURE_APPLICATION_MF_IMAGE (the row created when missing). */
  private static final String STORE_FEATURE_CALL =
      "DECLARE v_id NUMBER := ?; v_user VARCHAR2(30) := ?; v_src BLOB := ?;"
          + " v_c SYS_REFCURSOR; v_blob BLOB; v_e VARCHAR2(4000); v_m VARCHAR2(4000);"
          + " v_n NUMBER;"
          + " BEGIN"
          + " SELECT COUNT(*) INTO v_n FROM the.tenure_application_mf_image"
          + "  WHERE map_feature_id = v_id;"
          + " IF v_n = 0 THEN"
          + "  INSERT INTO the.tenure_application_mf_image (map_feature_id, exhibit_a_image,"
          + "  revision_count, entry_userid, entry_timestamp, update_userid, update_timestamp)"
          + "  VALUES (v_id, EMPTY_BLOB(), 1, v_user, SYSDATE, v_user, SYSDATE);"
          + " END IF;"
          + " v_c := the.fta_submission.ten_map_ftr_img_blob_upd(v_id, v_e, v_m);"
          + " IF v_e IS NULL THEN"
          + "  FETCH v_c INTO v_blob; CLOSE v_c;"
          + "  DBMS_LOB.APPEND(v_blob, v_src);"
          + "  the.fta_submission.ten_map_feature_img_upd(v_id, 'PDF', ?, ?, ?, ?, ?, ?, v_user,"
          + "  v_e, v_m);"
          + " END IF;"
          + " ? := v_e; ? := v_m; END;";

  /** RenderAgent's closing calls: flag off, image created, the draft moved on. */
  private static final String FINISH_CALL =
      "DECLARE v_id NUMBER := ?; v_user VARCHAR2(30) := ?; v_e VARCHAR2(4000);"
          + " v_m VARCHAR2(4000);"
          + " BEGIN the.fta_submission.set_image_generation_complete(v_id);"
          + " the.fta_submission.image_created_ind_upd(v_id, 'Y', v_user, v_e, v_m);"
          + " IF v_e IS NULL THEN the.fta_submission.update_draft(v_id, v_user, v_e, v_m);"
          + " END IF;"
          + " ? := v_e; ? := v_m; END;";

  private static final String CODE_SQL =
      """
      SELECT %1$s AS code, %1$s || ' - ' || description AS description
        FROM the.%2$s
       WHERE SYSDATE BETWEEN effective_date AND expiry_date
       ORDER BY %1$s
      """;

  private final JdbcTemplate jdbc;

  public ExhibitADao(NamedParameterJdbcTemplate named) {
    this.jdbc = named.getJdbcTemplate();
  }

  /** The dialog's lists: IMAGE_MAP_SIZE_CODE, IMAGE_ORIENTATION_CODE, IMAGE_SCALE_SIZE_CODE. */
  public List<CodeOptionDto> codes(String table) {
    String column = switch (table) {
      case "image_map_size_code", "image_orientation_code", "image_scale_size_code" -> table;
      default -> throw new IllegalArgumentException(table);
    };
    return jdbc.query(CODE_SQL.formatted(column, table),
        (rs, n) -> new CodeOptionDto(trim(rs.getString("code")), rs.getString("description")));
  }

  public Optional<AppRow> app(long tenureAppId) {
    return jdbc.query(APP_SQL, (rs, n) -> new AppRow(
        rs.getLong("tenure_app_id"),
        trim(rs.getString("tenure_application_type_code")),
        trim(rs.getString("forest_file_id")),
        trim(rs.getString("cutting_permit_id")),
        rs.getString("bcgs_mapsheet_no"),
        rs.getString("land_district"),
        rs.getString("pulpwood_agreement"),
        integer(rs, "utm_zone"),
        rs.getLong("submission_id")), tenureAppId).stream().findFirst();
  }

  /** FTA_TA_EXHIBITA_INFO_GET; empty when it returns no row. */
  public Optional<Info> info(long tenureAppId) {
    return jdbc.execute(
        (Connection con) -> con.prepareCall(INFO_CALL),
        (CallableStatement cs) -> {
          cs.setLong(1, tenureAppId);
          cs.registerOutParameter(2, Types.REF_CURSOR);
          cs.registerOutParameter(3, Types.VARCHAR);
          cs.registerOutParameter(4, Types.VARCHAR);
          cs.execute();
          failOn(cs.getString(3), cs.getString(4), "FTA_TA_EXHIBITA_INFO_GET");
          try (ResultSet rs = cs.getObject(2, ResultSet.class)) {
            if (rs == null || !rs.next()) {
              return Optional.empty();
            }
            return Optional.of(new Info(
                rs.getDouble("AREA_OR_LENGTH"),
                trim(rs.getString("FILE_TYPE_CODE")),
                rs.getString("FOREST_REGION"),
                rs.getString("FOREST_DISTRICT"),
                rs.getString("MGMT_UNIT_TYPE_DESCR"),
                rs.getString("MGMT_UNIT_ID"),
                rs.getString("AMENDMENT_ID")));
          }
        });
  }

  public List<FeatureRow> features(long tenureAppId) {
    return jdbc.query(FEATURES_SQL, (rs, n) -> new FeatureRow(
        rs.getLong("map_feature_id"),
        trim(rs.getString("feature_type_code")),
        trim(rs.getString("forest_file_id")),
        trim(rs.getString("cutting_permit_id")),
        trim(rs.getString("cut_block_id")),
        trim(rs.getString("permit_block_id")),
        trim(rs.getString("map_block_id")),
        trim(rs.getString("amendment_id")),
        rs.getDouble("object_area"),
        rs.getDouble("object_length"),
        rs.getString("bcgs_mapsheet_no"),
        rs.getString("land_district"),
        rs.getString("pulpwood_agreement"),
        integer(rs, "utm_zone")), tenureAppId);
  }

  /** GEOMETRY_GET's shape (BC Albers, SRID 1000003005), or null. */
  public Geometry geometry(long mapFeatureId) {
    byte[] wkb = jdbc.execute(
        (Connection con) -> con.prepareCall(GEOMETRY_CALL),
        (CallableStatement cs) -> {
          cs.setLong(1, mapFeatureId);
          cs.registerOutParameter(2, Types.BLOB);
          cs.registerOutParameter(3, Types.VARCHAR);
          cs.registerOutParameter(4, Types.VARCHAR);
          cs.execute();
          failOn(cs.getString(3), cs.getString(4), "GEOMETRY_GET");
          Blob blob = cs.getBlob(2);
          if (blob == null) {
            return null;
          }
          try {
            return blob.getBytes(1, (int) blob.length());
          } finally {
            blob.free();
          }
        });
    if (wkb == null || wkb.length == 0) {
      return null;
    }
    try {
      Geometry g = new WKBReader().read(wkb);
      g.setSRID(3005);
      return g;
    } catch (ParseException e) {
      throw new IllegalStateException(
          "The shape of map feature " + mapFeatureId + " could not be read.", e);
    }
  }

  /** COMMUNICATION_SITE_GET's SITE_NAME. */
  public String communicationSiteName(String forestFileId, String amendmentId) {
    return name("communication_site_get", forestFileId, amendmentId,
        rs -> rs.getString("SITE_NAME"));
  }

  /** REAL_PROPERTY_PROJECT_GET as legacy labelled it: "number - name". */
  public String realPropertyProject(String forestFileId, String amendmentId) {
    return name("real_property_project_get", forestFileId, amendmentId,
        rs -> rs.getString("RPP_PROJECT_NUMBER") + " - " + rs.getString("PROJECT_NAME"));
  }

  @FunctionalInterface
  private interface Column {
    String read(ResultSet rs) throws SQLException;
  }

  private String name(String function, String forestFileId, String amendmentId, Column column) {
    return jdbc.execute(
        (Connection con) -> con.prepareCall(NAME_CALL.formatted(function)),
        (CallableStatement cs) -> {
          cs.setString(1, forestFileId);
          cs.setString(2, amendmentId);
          cs.registerOutParameter(3, Types.REF_CURSOR);
          cs.registerOutParameter(4, Types.VARCHAR);
          cs.registerOutParameter(5, Types.VARCHAR);
          cs.execute();
          failOn(cs.getString(4), cs.getString(5), function.toUpperCase());
          try (ResultSet rs = cs.getObject(3, ResultSet.class)) {
            return rs != null && rs.next() ? column.read(rs) : null;
          }
        });
  }

  public List<CommentRow> comments(long tenureAppId, long submissionId) {
    return jdbc.query(COMMENTS_SQL, (rs, n) -> new CommentRow(
        rs.getLong("map_feature_id"),
        rs.getString("overlap_description"),
        trim(rs.getString("feature_comment_type_code")),
        rs.getString("additional_action_short_cmt")), tenureAppId, submissionId);
  }

  /** FTA306's request: SET_IMAGE_REGEN_IN_PROGRESS (flag, requester, date). */
  public void setRegenInProgress(long tenureAppId, String userId) {
    jdbc.update(con -> {
      CallableStatement cs = con.prepareCall(REGEN_IN_PROGRESS_CALL);
      cs.setLong(1, tenureAppId);
      cs.setString(2, userId);
      return cs;
    });
  }

  /** SET_IMAGE_GENERATION_COMPLETE: the in-progress flag off. */
  public void setGenerationComplete(long tenureAppId) {
    jdbc.update(con -> {
      CallableStatement cs = con.prepareCall(GENERATION_COMPLETE_CALL);
      cs.setLong(1, tenureAppId);
      return cs;
    });
  }

  /** The Exhibit A and its description. */
  public void storeExhibitA(long tenureAppId, byte[] pdf, ImageInfo info, String userId) {
    store(STORE_EXHIBIT_CALL, tenureAppId, pdf, info, userId, "TENURE_APPLICATION_IMG_UPD");
  }

  /** A feature's PDF and its description. */
  public void storeFeature(long mapFeatureId, byte[] pdf, ImageInfo info, String userId) {
    store(STORE_FEATURE_CALL, mapFeatureId, pdf, info, userId, "TEN_MAP_FEATURE_IMG_UPD");
  }

  private void store(
      String call, long id, byte[] pdf, ImageInfo info, String userId, String what) {
    jdbc.execute(
        (Connection con) -> con.prepareCall(call),
        (CallableStatement cs) -> {
          Blob source = cs.getConnection().createBlob();
          try {
            source.setBytes(1, pdf);
            cs.setLong(1, id);
            cs.setString(2, userId);
            cs.setBlob(3, source);
            cs.setString(4, info.sizeCode());
            cs.setString(5, info.orientationCode());
            cs.setDouble(6, info.metersPerPixel());
            cs.setInt(7, info.imageScale());
            cs.setInt(8, info.height());
            cs.setInt(9, info.width());
            cs.registerOutParameter(10, Types.VARCHAR);
            cs.registerOutParameter(11, Types.VARCHAR);
            cs.execute();
            failOn(cs.getString(10), cs.getString(11), what);
            return null;
          } finally {
            source.free();
          }
        });
  }

  /** SET_IMAGE_GENERATION_COMPLETE, IMAGE_CREATED_IND_UPD('Y'), UPDATE_DRAFT. */
  public void finish(long tenureAppId, String userId) {
    jdbc.execute(
        (Connection con) -> con.prepareCall(FINISH_CALL),
        (CallableStatement cs) -> {
          cs.setLong(1, tenureAppId);
          cs.setString(2, userId);
          cs.registerOutParameter(3, Types.VARCHAR);
          cs.registerOutParameter(4, Types.VARCHAR);
          cs.execute();
          failOn(cs.getString(3), cs.getString(4), "IMAGE_CREATED_IND_UPD / UPDATE_DRAFT");
          return null;
        });
  }

  private static void failOn(String code, String message, String what) {
    if (code != null && !code.isBlank()) {
      throw new IllegalStateException(what + " failed: " + code.trim()
          + (message == null ? "" : " " + message.trim()));
    }
  }

  private static Integer integer(ResultSet rs, String column) throws SQLException {
    int v = rs.getInt(column);
    return rs.wasNull() ? null : v;
  }

  private static String trim(String s) {
    return s == null ? null : s.trim();
  }
}
