package ca.bc.gov.nrs.fta.batch.cppostponement;

import java.sql.CallableStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Calls legacy {@code THE.FTA_902_CP_POSTPONEMENT.mainline}, as legacy batch
 * {@code fta_batch_902_cut_permit_postponement} did ({@code Fta902CutPermitPostponement}):
 * {@code P_RUNDATE} (IN DATE, legacy passed "now"), {@code P_TRACE_IND} (IN, passed empty so the
 * {@code dbms_output} trace stays off), {@code P_ERROR_MESSAGE} (OUT) and
 * {@code P_POSTPONEMENT_RESULTS} (OUT REF CURSOR).
 *
 * <p>The package puts every cutting permit still in status HP (postponed) whose latest
 * postponement expired before today back to HI (issued): {@code status_date} the run date, audit
 * id {@code FTA_902_CP_POSTPONEMENT}. The cursor, opened before the update, lists those permits
 * with a "send e-mail" flag (stumpage rates set in the last three months on one of the permit's
 * marks) and the region's {@code GOVERNMENT_GROUP} "POSTPONEMENT GROUP" e-mail address; legacy's
 * Java sent each flagged permit's region an e-mail. Here nothing is e-mailed (mail was dropped):
 * the flagged permits are logged instead.
 *
 * <p>Commits: the package does not commit (its {@code COMMIT} is commented out); on an error it
 * rolls back and returns the error. Legacy called it through a {@code BeanList} on an
 * auto-commit connection, so the update was committed when the call returned; a plain
 * {@link JdbcTemplate} call (auto-commit) does the same.
 */
@Component
public class CpPostponementPackage {

  static final String CALL = "BEGIN the.fta_902_cp_postponement.mainline(p_rundate => ?,"
      + " p_trace_ind => ?, p_error_message => ?, p_postponement_results => ?); END;";

  /** One cursor row ({@code rec_cp_pp_result}), without the region's e-mail address. */
  public record Reverted(long hvaSkey, String forestFileId, String cuttingPermitId,
      boolean sendEmail) {}

  /** The package's error (blank when it succeeded) and the permits it put back to HI. */
  public record Result(String error, List<Reverted> reverted) {}

  private final JdbcTemplate jdbc;

  public CpPostponementPackage(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** Runs the package for {@code runDate} (the package truncates it to the day). */
  public Result mainline(LocalDateTime runDate) {
    return jdbc.execute(
        (java.sql.Connection con) -> con.prepareCall(CALL),
        (CallableStatement cs) -> {
          cs.setTimestamp(1, Timestamp.valueOf(runDate));
          cs.setNull(2, Types.VARCHAR);
          cs.registerOutParameter(3, Types.VARCHAR);
          cs.registerOutParameter(4, Types.REF_CURSOR);
          cs.execute();
          String error = cs.getString(3);
          if (error != null && !error.isBlank()) {
            return new Result(error.trim(), List.of());
          }
          List<Reverted> rows = new ArrayList<>();
          try (ResultSet rs = cs.getObject(4, ResultSet.class)) {
            while (rs != null && rs.next()) {
              rows.add(new Reverted(rs.getLong(1), rs.getString(3), rs.getString(4),
                  "Y".equals(rs.getString(5))));
            }
          }
          return new Result("", rows);
        });
  }
}
