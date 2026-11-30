package ca.bc.gov.nrs.fta.submission.read;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The {@code fta} schema version a submission names, from ESF's own tables: legacy ESF looked the
 * location URL up in {@code XML_SCHEMA_VERSION} ({@code ESF_XML_SCHEMA_VER_BY_URL_GET}) and
 * refused versions not {@code SUPPORTED_IND = 'Y'}. The schema row also carries the id and
 * version the {@code ELECTRONIC_SUBMISSION} record needs.
 *
 * <p>FTA's database user has no grant on ESF's tables (ORA-00942 on TEST, 2026-11-27). Until it
 * has one, the version is read from the location URL itself — the number in its path, such as
 * {@code …/fta/10/mof-fta.xsd} or {@code …_v10/…} — and the bundled schema versions count as
 * supported.
 */
@Component
public class SchemaVersionResolver {

  /** One XML_SCHEMA_VERSION row of the {@code fta} schema. */
  public record SchemaVersion(long schemaId, int version, boolean supported,
      boolean validateSpatial, String coordinateSystemCode) {}

  static final String VERSION_BY_URL_SQL = """
      SELECT v.xml_schema_id, v.xml_schema_version, v.supported_ind, v.validate_spatial_ind,
             v.coordinate_system_code
        FROM the.xml_schema_version v
        JOIN the.xml_schema s ON s.xml_schema_id = v.xml_schema_id
       WHERE s.schema_namespace = ?
         AND v.schema_url = ?
      """;

  private static final Logger LOG = LoggerFactory.getLogger(SchemaVersionResolver.class);

  /** A version number standing alone in a path segment: /10/, _v10/, -v9., v10.xsd. */
  private static final Pattern URL_VERSION =
      Pattern.compile("(?:^|[/_\\-])v?(\\d{1,2})(?=[/._-]|$)", Pattern.CASE_INSENSITIVE);

  private final JdbcTemplate jdbc;

  public SchemaVersionResolver(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public Optional<SchemaVersion> resolve(String url) {
    try {
      return fromTable(url);
    } catch (DataAccessException e) {
      LOG.warn("XML_SCHEMA_VERSION is not readable ({}); reading the version from the URL",
          e.getMostSpecificCause().getMessage());
      return fromUrl(url);
    }
  }

  /** The last stand-alone version number in the URL, if it is one this app bundles. */
  static Optional<SchemaVersion> fromUrl(String url) {
    Matcher m = URL_VERSION.matcher(url == null ? "" : url.trim());
    Integer last = null;
    while (m.find()) {
      last = Integer.valueOf(m.group(1));
    }
    if (last == null) {
      return Optional.empty();
    }
    return Optional.of(new SchemaVersion(0L, last,
        SubmissionReader.SUPPORTED_VERSIONS.contains(last), true, "EPSG:3005"));
  }

  private Optional<SchemaVersion> fromTable(String url) {
    List<SchemaVersion> rows = jdbc.query(VERSION_BY_URL_SQL, (rs, n) -> new SchemaVersion(
        rs.getLong("xml_schema_id"),
        rs.getInt("xml_schema_version"),
        "Y".equals(rs.getString("supported_ind")),
        "Y".equals(rs.getString("validate_spatial_ind")),
        rs.getString("coordinate_system_code")), SubmissionReader.FTA_NS, url.trim());
    return rows.stream().findFirst();
  }
}
