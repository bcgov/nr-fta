package ca.bc.gov.nrs.fta.tenure.tab.saleinfo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The Payment Method a Sale info save stores (legacy's super-user field, now Administrator's). */
class SaleInfoPaymentMethodTest {

  @Test
  void aChosenCodeIsStored() {
    assertThat(SaleInfoService.paymentMethod("C", "A")).isEqualTo("C");
    assertThat(SaleInfoService.paymentMethod(" c ", "A")).isEqualTo("C");
  }

  @Test
  void blankKeepsTheStoredCode() {
    assertThat(SaleInfoService.paymentMethod(null, "C")).isEqualTo("C");
    assertThat(SaleInfoService.paymentMethod("  ", "C")).isEqualTo("C");
  }

  @Test
  void blankWithNothingStoredIsA() {
    assertThat(SaleInfoService.paymentMethod(null, null)).isEqualTo("A");
  }
}
