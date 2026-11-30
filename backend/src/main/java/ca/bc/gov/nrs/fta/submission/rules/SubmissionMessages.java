package ca.bc.gov.nrs.fta.submission.rules;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The text for a legacy FTA submission message key, written {@code key} or
 * {@code key:param1,param2}, as {@code FTA_XML_ERRORS.add_error_message} built it: the message
 * from {@code THE.FTA_ERROR_REFERENCE}, its {@code {…}} placeholders filled in order from the
 * comma-separated parameters, and the key itself when the counts do not match or there is no
 * text.
 *
 * <p>No copy of FTA_ERROR_REFERENCE's rows is in any repository, so where the table has no row
 * the bundled texts are used: FTASVC's FTAAgentValidationErrorMessages.properties, then this
 * port's fallback-messages.properties.
 */
@Component
public class SubmissionMessages {

  private static final Logger LOG = LoggerFactory.getLogger(SubmissionMessages.class);

  static final String MESSAGE_SQL =
      "SELECT error_message FROM the.fta_error_reference WHERE error_message_id = ?";

  private final JdbcTemplate jdbc;
  private final Properties bundled = new Properties();

  public SubmissionMessages(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
    load("submission/fallback-messages.properties");
    load("submission/legacy-messages.properties");
  }

  /** The text for {@code key[:params]}. */
  public String text(String keyAndParams) {
    int colon = keyAndParams.indexOf(':');
    String key = colon < 0 ? keyAndParams : keyAndParams.substring(0, colon);
    String params = colon < 0 ? null : keyAndParams.substring(colon + 1);
    String template = database(key).or(() -> Optional.ofNullable(bundled.getProperty(key)))
        .orElse(null);
    if (template == null) {
      return key;
    }
    String filled = fill(template, params);
    return filled == null ? key : filled;
  }

  /**
   * FTA_XML_ERRORS.replace_parameter_value: each {@code {…}} in turn takes the next parameter;
   * null when there are placeholders but no parameters, or the counts differ.
   */
  static String fill(String template, String params) {
    int placeholders = 0;
    for (int i = template.indexOf('{'); i >= 0; i = template.indexOf('{', i + 1)) {
      placeholders++;
    }
    if (params == null) {
      return placeholders == 0 ? template : null;
    }
    String[] values = params.split(",", -1);
    if (values.length != placeholders) {
      return null;
    }
    StringBuilder out = new StringBuilder();
    int from = 0;
    for (String value : values) {
      int open = template.indexOf('{', from);
      int close = template.indexOf('}', open);
      out.append(template, from, open).append(value);
      from = close + 1;
    }
    return out.append(template.substring(from)).toString();
  }

  private Optional<String> database(String key) {
    try {
      List<String> rows = jdbc.queryForList(MESSAGE_SQL, String.class, key);
      return rows.stream().filter(s -> s != null && !s.isBlank()).findFirst();
    } catch (DataAccessException e) {
      LOG.warn("FTA_ERROR_REFERENCE lookup failed for {}: {}", key, e.getMessage());
      return Optional.empty();
    }
  }

  private void load(String resource) {
    try (InputStream in = getClass().getClassLoader().getResourceAsStream(resource)) {
      if (in != null) {
        Properties p = new Properties();
        p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        p.forEach(bundled::putIfAbsent);
      }
    } catch (IOException e) {
      throw new IllegalStateException("Cannot read " + resource, e);
    }
  }
}
