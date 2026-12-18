package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ca.bc.gov.nrs.fta.integration.IntegrationException;
import ca.bc.gov.nrs.fta.integration.IntegrationNotConfiguredException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** The ArcGIS "Export Web Map" call, with addresses only from configuration. */
class ExhibitAMapClientTest {

  private static final String PRINT = "https://print.example/Export/execute";
  private static final String BASE = "https://maps.example/fta/{scale}/MapServer";
  private static final String IMAGE = "https://print.example/output/map.jpg";

  @Test
  void unsetIsNotConfiguredAndNamesBothVariables() {
    ExhibitAMapClient client = new ExhibitAMapClient(RestClient.create(), "", " ");
    assertThat(client.isConfigured()).isFalse();
    assertThatThrownBy(client::requireConfigured)
        .isInstanceOf(IntegrationNotConfiguredException.class)
        .hasMessageContaining("FTA_EXHIBIT_A_MAP_SERVICE_URL")
        .hasMessageContaining("FTA_EXHIBIT_A_ARCGIS_SERVERS");
    assertThatThrownBy(() -> client.export("{}"))
        .isInstanceOf(IntegrationNotConfiguredException.class);
    assertThatThrownBy(() -> new ExhibitAMapClient(RestClient.create(), PRINT, null)
            .baseMapUrl(20000))
        .isInstanceOf(IntegrationNotConfiguredException.class);
  }

  @Test
  void theBaseMapIsPerScale() {
    assertThat(new ExhibitAMapClient(RestClient.create(), PRINT, BASE).baseMapUrl(20000))
        .isEqualTo("https://maps.example/fta/20000/MapServer");
    assertThat(new ExhibitAMapClient(RestClient.create(), PRINT,
            "https://maps.example/fta/%d/MapServer").baseMapUrl(5000))
        .isEqualTo("https://maps.example/fta/5000/MapServer");
  }

  @Test
  void postsTheWebMapAndDownloadsTheImage() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    server.expect(requestTo(PRINT))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().formDataContains(java.util.Map.of(
            "Web_Map_as_JSON", "{\"a\":1}", "Format", "jpg", "f", "json")))
        .andRespond(withSuccess(
            "{\"results\":[{\"paramName\":\"Output_File\",\"value\":{\"url\":\"" + IMAGE
                + "\"}}]}", MediaType.APPLICATION_JSON));
    server.expect(requestTo(IMAGE))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess(new byte[] {1, 2, 3}, MediaType.IMAGE_JPEG));

    byte[] image = new ExhibitAMapClient(builder.build(), PRINT, BASE).export("{\"a\":1}");

    assertThat(image).containsExactly(1, 2, 3);
    server.verify();
  }

  @Test
  void theServicesRefusalIsReported() {
    ExhibitAMapClient client = new ExhibitAMapClient(RestClient.create(), PRINT, BASE);
    assertThatThrownBy(() -> client.imageUrl(
            "{\"error\":{\"code\":400,\"message\":\"Unable to complete operation.\","
                + "\"details\":[\"Bad extent\"]}}"))
        .isInstanceOf(IntegrationException.class)
        .hasMessage("The Exhibit A map service refused the map: Unable to complete operation."
            + " Bad extent");
    assertThatThrownBy(() -> client.imageUrl("{\"results\":[]}"))
        .isInstanceOf(IntegrationException.class)
        .hasMessage("The Exhibit A map service returned no image.");
    assertThatThrownBy(() -> client.imageUrl("not json"))
        .isInstanceOf(IntegrationException.class);
  }

  @Test
  void anHttpFailureIsAnIntegrationFailure() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    server.expect(requestTo(PRINT)).andRespond(withServerError());

    ExhibitAMapClient client = new ExhibitAMapClient(builder.build(), PRINT, BASE);
    assertThatThrownBy(() -> client.export("{}"))
        .isInstanceOf(IntegrationException.class)
        .hasMessageStartingWith("The Exhibit A map could not be rendered");
  }
}
