package ca.bc.gov.nrs.fta.tenure.tab.tenureapp.exhibita;

import ca.bc.gov.nrs.fta.integration.IntegrationException;
import ca.bc.gov.nrs.fta.integration.IntegrationNotConfiguredException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Legacy FTASVC's map call (JsonMap.refreshSync): the ArcGIS PrintingTools "Export Web Map Task"
 * {@code execute} endpoint, posted the web map as {@code Web_Map_as_JSON} with {@code Format=jpg}
 * and {@code f=json}, then the image fetched from the result's {@code value.url}.
 *
 * <p>Both addresses come only from configuration, as legacy's did ({@code mapService} and
 * {@code cfg_fta.arc.gis.servers}):
 *
 * <ul>
 *   <li>{@code fta.exhibit-a.map-service-url} ({@code FTA_EXHIBIT_A_MAP_SERVICE_URL}) — the print
 *       task's {@code execute} URL;
 *   <li>{@code fta.exhibit-a.arcgis-servers} ({@code FTA_EXHIBIT_A_ARCGIS_SERVERS}) — the base
 *       map's MapServer URL with the map scale in place of {@code %d} (or {@code {scale}}): FTA
 *       publishes one base map per scale.
 * </ul>
 *
 * Unset, {@link #requireConfigured()} fails with a message naming both variables.
 */
@Component
public class ExhibitAMapClient {

  private static final Logger LOG = LoggerFactory.getLogger(ExhibitAMapClient.class);

  static final String NOT_CONFIGURED =
      "Exhibit A map rendering is not configured for this environment (set"
          + " FTA_EXHIBIT_A_MAP_SERVICE_URL and FTA_EXHIBIT_A_ARCGIS_SERVERS).";

  private final RestClient http;
  private final ObjectMapper json = new ObjectMapper();
  private final String mapServiceUrl;
  private final String arcGisServers;

  @Autowired
  public ExhibitAMapClient(
      @Value("${fta.exhibit-a.map-service-url:}") String mapServiceUrl,
      @Value("${fta.exhibit-a.arcgis-servers:}") String arcGisServers,
      @Value("${fta.exhibit-a.connect-timeout:10s}") Duration connectTimeout,
      @Value("${fta.exhibit-a.read-timeout:180s}") Duration readTimeout) {
    this(build(connectTimeout, readTimeout), mapServiceUrl, arcGisServers);
    List<String> missing = missing();
    if (!missing.isEmpty()) {
      LOG.info("Exhibit A map rendering inactive ({} unset) — Regenerate Exhibit A will fail",
          String.join(" / ", missing));
    }
  }

  /** Test hook: a pre-built {@link RestClient}. */
  ExhibitAMapClient(RestClient http, String mapServiceUrl, String arcGisServers) {
    this.http = http;
    this.mapServiceUrl = trim(mapServiceUrl);
    this.arcGisServers = trim(arcGisServers);
  }

  private static RestClient build(Duration connectTimeout, Duration readTimeout) {
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Math.toIntExact(connectTimeout.toMillis()));
    factory.setReadTimeout(Math.toIntExact(readTimeout.toMillis()));
    return RestClient.builder().requestFactory(factory).build();
  }

  /** Whether both addresses are set. */
  public boolean isConfigured() {
    return missing().isEmpty();
  }

  /**
   * @throws IntegrationNotConfiguredException when either address is unset
   */
  public void requireConfigured() {
    if (!isConfigured()) {
      throw new IntegrationNotConfiguredException(NOT_CONFIGURED);
    }
  }

  /**
   * The base map for a scale: legacy's {@code String.format(arcGisServer, scale)}.
   *
   * @throws IntegrationNotConfiguredException when unset
   */
  public String baseMapUrl(int scale) {
    requireConfigured();
    return arcGisServers.contains("{scale}")
        ? arcGisServers.replace("{scale}", Integer.toString(scale))
        : arcGisServers.replace("%d", Integer.toString(scale));
  }

  /**
   * Renders the web map and returns the image.
   *
   * @throws IntegrationNotConfiguredException when unset
   * @throws IntegrationException when the service fails or returns no image
   */
  public byte[] export(String webMapJson) {
    requireConfigured();
    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("Web_Map_as_JSON", webMapJson);
    form.add("Format", "jpg");
    form.add("f", "json");
    String body;
    try {
      body = http.post()
          .uri(URI.create(mapServiceUrl))
          .contentType(MediaType.APPLICATION_FORM_URLENCODED)
          .body(form)
          .retrieve()
          .body(String.class);
    } catch (RestClientException e) {
      throw new IntegrationException("The Exhibit A map could not be rendered: " + e.getMessage(),
          e);
    }
    String imageUrl = imageUrl(body);
    try {
      byte[] image = http.get().uri(URI.create(imageUrl)).retrieve().body(byte[].class);
      if (image == null || image.length == 0) {
        throw new IntegrationException("The Exhibit A map service returned an empty image.");
      }
      return image;
    } catch (RestClientException | IllegalArgumentException e) {
      throw new IntegrationException(
          "The Exhibit A map image could not be downloaded: " + e.getMessage(), e);
    }
  }

  /** The result's {@code results[0].value.url} (legacy JsonImageResult), or the error. */
  String imageUrl(String body) {
    JsonNode root;
    try {
      root = body == null ? null : json.readTree(body);
    } catch (IOException e) {
      throw new IntegrationException("The Exhibit A map service returned an unreadable answer.",
          e);
    }
    if (root == null) {
      throw new IntegrationException("The Exhibit A map service returned no answer.");
    }
    JsonNode error = root.path("error");
    if (!error.isMissingNode()) {
      String message = error.path("message").asText("");
      JsonNode details = error.path("details");
      if (details.isArray() && !details.isEmpty()) {
        List<String> d = new ArrayList<>();
        details.forEach(n -> d.add(n.asText()));
        message = message + " " + String.join(" ", d);
      }
      throw new IntegrationException(
          "The Exhibit A map service refused the map: " + message.trim());
    }
    String url = root.path("results").path(0).path("value").path("url").asText("");
    if (url.isBlank()) {
      throw new IntegrationException("The Exhibit A map service returned no image.");
    }
    return url;
  }

  private List<String> missing() {
    List<String> missing = new ArrayList<>();
    if (mapServiceUrl.isEmpty()) {
      missing.add("FTA_EXHIBIT_A_MAP_SERVICE_URL");
    }
    if (arcGisServers.isEmpty()) {
      missing.add("FTA_EXHIBIT_A_ARCGIS_SERVERS");
    }
    return missing;
  }

  private static String trim(String s) {
    return s == null ? "" : s.trim();
  }
}
