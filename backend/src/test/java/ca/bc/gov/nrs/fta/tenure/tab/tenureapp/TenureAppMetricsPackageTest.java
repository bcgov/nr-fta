package ca.bc.gov.nrs.fta.tenure.tab.tenureapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.bc.gov.nrs.fta.tenure.tab.tenureapp.TenureAppMetricsDtos.TenureAppFeatureDto;
import java.sql.ResultSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The calls to FTA_952X_TAMF_DET and FTA_953_APPLICATION_HOLD, and the map feature rows. */
@DisplayName("Unit Test | FTA952/953 package calls")
class TenureAppMetricsPackageTest {

  @Test
  void tamfCallBindsEveryParameterInAndOutByNameThenTheCursor() {
    String call = TenureAppMetricsPackage.TAMF_CALL;
    int n = TenureAppMetricsPackage.TAMF_PARAMS.size();
    // Fta952xTamfDet's descriptor: 61 VARCHAR2 parameters and the cursor.
    assertThat(n).isEqualTo(61);
    assertThat(call.chars().filter(ch -> ch == '?').count()).isEqualTo(2L * n + 1);
    assertThat(call)
        .contains("the.fta_952x_tamf_det.mainline(p_action => v1,")
        .contains("p_total_daysonhold => v56")
        .contains("p_error_message => v61, p_map_features_results => v_c);")
        .contains("v_c the.fta_952x_tamf_det.ref_map_features")
        .contains("IF v_c%ISOPEN");
  }

  @Test
  void holdCallBindsTheElevenParametersByName() {
    assertThat(TenureAppMetricsPackage.HOLD_CALL)
        .startsWith("BEGIN the.fta_953_application_hold.mainline(p_action => ?, ")
        .endsWith("p_error_message => ?); END;");
    assertThat(TenureAppMetricsPackage.HOLD_CALL.chars().filter(ch -> ch == '?').count())
        .isEqualTo(11);
  }

  @Test
  void aFeatureRowIsReadByPosition() throws Exception {
    ResultSet rs = mock(ResultSet.class);
    when(rs.getString(1)).thenReturn("77");
    when(rs.getString(5)).thenReturn("12");
    when(rs.getString(8)).thenReturn("MK1");
    when(rs.getString(9)).thenReturn("B1");
    when(rs.getString(20)).thenReturn("900");
    when(rs.getString(25)).thenReturn("Y");
    when(rs.getString(30)).thenReturn("3");
    when(rs.getString(21)).thenReturn("1000");
    when(rs.getString(22)).thenReturn("2000");
    when(rs.getString(23)).thenReturn("3000");
    when(rs.getString(24)).thenReturn("4000");
    when(rs.getString(26)).thenReturn("JPG ");
    TenureAppFeatureDto f = TenureAppMetricsPackage.feature(rs);
    assertThat(f.tenureAppId()).isEqualTo(77L);
    assertThat(f.cuttingPermitId()).isEqualTo("12");
    assertThat(f.mark()).isEqualTo("MK1");
    assertThat(f.cutBlockId()).isEqualTo("B1");
    assertThat(f.mapFeatureId()).isEqualTo(900L);
    assertThat(f.exhibitAImage()).isTrue();
    assertThat(f.hvaSkey()).isEqualTo(3L);
    // FTA305's link type and the Map View extent (rec_map_features' 21st to 26th columns).
    assertThat(f.exhibitAMimeType()).isEqualTo("JPG");
    assertThat(f.minX()).isEqualTo(1000L);
    assertThat(f.minY()).isEqualTo(2000L);
    assertThat(f.maxX()).isEqualTo(3000L);
    assertThat(f.maxY()).isEqualTo(4000L);
  }
}
