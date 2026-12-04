package ca.bc.gov.nrs.fta.batch.cppostponement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.bc.gov.nrs.fta.batch.BatchJob;
import ca.bc.gov.nrs.fta.batch.BatchJobRunner;
import ca.bc.gov.nrs.fta.batch.BatchOutcome;
import ca.bc.gov.nrs.fta.batch.LogCapture;
import ca.bc.gov.nrs.fta.batch.cppostponement.CpPostponementPackage.Result;
import ca.bc.gov.nrs.fta.batch.cppostponement.CpPostponementPackage.Reverted;
import java.sql.CallableStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.CallableStatementCallback;
import org.springframework.jdbc.core.CallableStatementCreator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;

@DisplayName("Unit Test | CpPostponementJob (legacy fta_batch_902_cut_permit_postponement)")
class CpPostponementJobTest {

  private final CpPostponementPackage pkg = mock(CpPostponementPackage.class);
  private final BatchJobRunner runner = mock(BatchJobRunner.class);
  private final Clock clock =
      Clock.fixed(Instant.parse("2026-12-02T09:00:00Z"), ZoneId.of(BatchJob.ZONE));
  private final CpPostponementJob job = new CpPostponementJob(pkg, runner, clock);

  @Test
  void runsThePackageForNowInPacificTime() {
    when(pkg.mainline(any())).thenReturn(new Result("", List.of(
        new Reverted(1L, "A12345", "7", true), new Reverted(2L, "A12345", "8", false))));

    try (LogCapture log = new LogCapture(CpPostponementJob.class)) {
      BatchOutcome outcome = job.execute();

      assertThat(outcome.clean()).isTrue();
      assertThat(outcome.summary()).contains("listed 2 cutting permit(s)");
      assertThat(log.errors()).isEmpty();
    }
    // Derived from the zone rules, not a fixed offset: B.C.'s move to permanent daylight time
    // changes the winter offset depending on the JDK's tz data.
    verify(pkg).mainline(LocalDateTime.ofInstant(clock.instant(), ZoneId.of(BatchJob.ZONE)));
  }

  @Test
  void aPackageErrorIsLoggedAtError() {
    when(pkg.mainline(any())).thenReturn(new Result("fta.web.usr.database.unexpected:x;",
        List.of()));

    try (LogCapture log = new LogCapture(CpPostponementJob.class)) {
      BatchOutcome outcome = job.execute();

      assertThat(outcome.clean()).isFalse();
      assertThat(log.errors()).containsExactly("Batch error: An error occurred in the database"
          + " package FTA_902_CP_POSTPONEMENT: fta.web.usr.database.unexpected:x;");
    }
  }

  @Test
  void theScheduleHandsOverToTheRunner() {
    job.scheduled();
    verify(runner).runScheduled(job);
  }

  @Test
  void lockNameAndCronProperty() throws Exception {
    var m = CpPostponementJob.class.getMethod("scheduled");
    assertThat(m.getAnnotation(SchedulerLock.class).name()).isEqualTo("cp-postponement");
    assertThat(m.getAnnotation(Scheduled.class).cron())
        .isEqualTo("${fta.batch.cp-postponement.cron:-}");
    assertThat(m.getAnnotation(Scheduled.class).zone()).isEqualTo(BatchJob.ZONE);
    assertThat(job.name()).isEqualTo("cp-postponement");
    assertThat(job.legacyName()).isEqualTo("fta_batch_902_cut_permit_postponement");
    assertThat(job.lockAtMostFor()).isEqualTo(Duration.ofHours(1));
    assertThat(job.lockAtLeastFor()).isEqualTo(Duration.ofMinutes(1));
  }

  @Test
  @SuppressWarnings("unchecked")
  void packageCallReadsTheCursorUnlessThereIsAnError() throws Exception {
    JdbcTemplate jdbc = mock(JdbcTemplate.class);
    CallableStatement cs = mock(CallableStatement.class);
    ResultSet rs = mock(ResultSet.class);
    when(jdbc.execute(any(CallableStatementCreator.class), any(CallableStatementCallback.class)))
        .thenAnswer(inv -> inv.<CallableStatementCallback<Object>>getArgument(1)
            .doInCallableStatement(cs));
    when(cs.getObject(4, ResultSet.class)).thenReturn(rs);
    when(rs.next()).thenReturn(true, false);
    when(rs.getLong(1)).thenReturn(42L);
    when(rs.getString(3)).thenReturn("A12345");
    when(rs.getString(4)).thenReturn("7");
    when(rs.getString(5)).thenReturn("Y");

    LocalDateTime run = LocalDateTime.of(2026, 12, 2, 1, 0);
    Result ok = new CpPostponementPackage(jdbc).mainline(run);

    assertThat(ok.error()).isEmpty();
    assertThat(ok.reverted()).containsExactly(new Reverted(42L, "A12345", "7", true));
    verify(cs).setTimestamp(1, Timestamp.valueOf(run));
    verify(cs).setNull(2, Types.VARCHAR);
    verify(cs).registerOutParameter(4, Types.REF_CURSOR);
    assertThat(CpPostponementPackage.CALL).contains("the.fta_902_cp_postponement.mainline(");

    when(cs.getString(3)).thenReturn(" boom; ");
    Result failed = new CpPostponementPackage(jdbc).mainline(run);
    assertThat(failed).isEqualTo(new Result("boom;", List.of()));
  }
}
