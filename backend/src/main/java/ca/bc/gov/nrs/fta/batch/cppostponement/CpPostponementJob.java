package ca.bc.gov.nrs.fta.batch.cppostponement;

import ca.bc.gov.nrs.fta.batch.BatchJob;
import ca.bc.gov.nrs.fta.batch.BatchJobRunner;
import ca.bc.gov.nrs.fta.batch.BatchOutcome;
import ca.bc.gov.nrs.fta.batch.cppostponement.CpPostponementPackage.Reverted;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Legacy batch {@code fta_batch_902_cut_permit_postponement} ({@code DBProcTask
 * .processFtaBatch902CutPermitPostponement}): runs {@code FTA_902_CP_POSTPONEMENT.mainline}
 * ({@link CpPostponementPackage}), which puts postponed (HP) cutting permits whose postponement
 * has expired back to issued (HI).
 *
 * <p>Legacy never scheduled it (no Automate task); it is restored at the client's request (change
 * #12). Legacy e-mailed the region's postponement group for each reverted permit that had
 * stumpage rates set in the last three months; mail was dropped, so those permits are logged at
 * INFO instead. A package error is logged at ERROR with {@link BatchJob#PACKAGE_ERROR}.
 *
 * <p>The cron {@code fta.batch.cp-postponement.cron} defaults to {@code -} (disabled).
 */
@Component
public class CpPostponementJob implements BatchJob {

  private static final Logger LOG = LoggerFactory.getLogger(CpPostponementJob.class);

  static final String NAME = "cp-postponement";
  static final String LEGACY_NAME = "fta_batch_902_cut_permit_postponement";
  static final String LOCK_AT_MOST = "PT1H";
  static final String LOCK_AT_LEAST = "PT1M";

  /** As legacy's error e-mail named it, and the error log line names it. */
  static final String PACKAGE = "FTA_902_CP_POSTPONEMENT";

  private final CpPostponementPackage pkg;
  private final BatchJobRunner runner;
  private final Clock clock;

  @Autowired
  public CpPostponementJob(CpPostponementPackage pkg, BatchJobRunner runner) {
    this(pkg, runner, Clock.system(ZoneId.of(BatchJob.ZONE)));
  }

  CpPostponementJob(CpPostponementPackage pkg, BatchJobRunner runner, Clock clock) {
    this.pkg = pkg;
    this.runner = runner;
    this.clock = clock;
  }

  @Scheduled(cron = "${fta.batch.cp-postponement.cron:-}", zone = BatchJob.ZONE)
  @SchedulerLock(name = NAME, lockAtMostFor = LOCK_AT_MOST, lockAtLeastFor = LOCK_AT_LEAST)
  public void scheduled() {
    runner.runScheduled(this);
  }

  @Override
  public String name() {
    return NAME;
  }

  @Override
  public String legacyName() {
    return LEGACY_NAME;
  }

  @Override
  public Duration lockAtMostFor() {
    return Duration.parse(LOCK_AT_MOST);
  }

  @Override
  public Duration lockAtLeastFor() {
    return Duration.parse(LOCK_AT_LEAST);
  }

  @Override
  public BatchOutcome execute() {
    CpPostponementPackage.Result result = pkg.mainline(LocalDateTime.now(clock));
    if (!result.error().isEmpty()) {
      LOG.error(BatchJob.PACKAGE_ERROR, PACKAGE, result.error());
      return BatchOutcome.withErrors(PACKAGE + " returned an error: " + result.error());
    }
    for (Reverted cp : result.reverted()) {
      LOG.info("Cutting permit {} {} (hva_skey {}) postponement expired: HP -> HI{}",
          cp.forestFileId(), cp.cuttingPermitId(), cp.hvaSkey(),
          cp.sendEmail() ? "; stumpage rates set in the last 3 months (legacy e-mailed the region)"
              : "");
    }
    // The cursor lists only permits whose region has a postponement group, so it can undercount.
    return BatchOutcome.ok("Expired postponements put back to issued; package listed "
        + result.reverted().size() + " cutting permit(s).");
  }
}
