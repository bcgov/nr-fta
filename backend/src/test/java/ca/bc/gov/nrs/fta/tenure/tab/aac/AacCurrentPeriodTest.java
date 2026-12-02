package ca.bc.gov.nrs.fta.tenure.tab.aac;

import static org.assertj.core.api.Assertions.assertThat;

import ca.bc.gov.nrs.fta.tenure.tab.aac.AacDtos.AacResponse;
import ca.bc.gov.nrs.fta.tenure.tab.aac.AacDtos.AacRow;
import ca.bc.gov.nrs.fta.tenure.tab.aac.AacDtos.AacSaveRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** #25: AAC applies by effective date — a future-dated period is saved but not yet current. */
@DisplayName("Unit Test | AAC period in effect")
class AacCurrentPeriodTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

  private static AacRow row(long periodId, LocalDate date) {
    return new AacRow(periodId * 10, periodId, date, "M3", "B", null, "C", null,
        BigDecimal.TEN, "NEW", null, "U", null, null, null, null, 1, 1);
  }

  @Test
  void picksTheLatestPeriodOnOrBeforeToday() {
    // Most recent first, as the GET orders them.
    List<AacRow> rows = List.of(
        row(3, TODAY.plusMonths(3)), row(2, TODAY.minusYears(1)), row(1, TODAY.minusYears(5)));
    assertThat(AacResponse.currentPeriodId(rows, TODAY)).isEqualTo(2L);
    // A period starting today is in effect today.
    assertThat(AacResponse.currentPeriodId(List.of(row(4, TODAY), row(2, TODAY.minusYears(1))),
        TODAY)).isEqualTo(4L);
  }

  @Test
  void noneInEffectWhenEveryPeriodIsFuture() {
    assertThat(AacResponse.currentPeriodId(List.of(row(1, TODAY.plusDays(1))), TODAY)).isNull();
    assertThat(AacResponse.currentPeriodId(List.of(), TODAY)).isNull();
  }

  @Test
  void acceptsAFutureDatedRow() {
    AacSaveRequest q = new AacSaveRequest(TODAY.plusYears(1), "M3", "B", "C",
        new BigDecimal("1000"), "NEW", null, "N", null, null, null);
    List<AacRow> rows = List.of(row(1, TODAY.minusYears(2)));
    assertThat(AacFieldChecks.save(q, rows, null, TODAY.minusYears(10), TODAY.plusYears(10),
        "A01")).isEmpty();
  }
}
