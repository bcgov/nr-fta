package ca.bc.gov.nrs.fta.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

/**
 * Pins who reaches the tenure application tab's document actions (legacy FTA950's Exhibit A
 * link / FTA304, FTA306 Regenerate Exhibit A, FTA307 Upload Exhibit A, Download Final Permit, Adjudication Report). A 403 is
 * the filter chain refusing; a 404 means the request got past it, as no controller is loaded.
 */
@SpringJUnitWebConfig(TenureAppDocumentsAuthorizationRulesTest.Config.class)
@DisplayName("Unit Test | tenure application document URL rules (FTA950, 304, 306, 307)")
class TenureAppDocumentsAuthorizationRulesTest {

  private static final String APP = "/api/fta/tenures/RAN1/tenure-applications/7";

  @Configuration
  @EnableWebMvc
  @EnableWebSecurity
  @Import(ApiAuthorizationCustomizer.class)
  static class Config {
    @Bean
    SecurityFilterChain chain(HttpSecurity http, ApiAuthorizationCustomizer rules)
        throws Exception {
      return http.authorizeHttpRequests(rules).build();
    }
  }

  @Autowired private WebApplicationContext context;
  private MockMvc mvc;

  @BeforeEach
  void setUp() {
    mvc = webAppContextSetup(context).apply(SecurityMockMvcConfigurers.springSecurity()).build();
  }

  @ParameterizedTest(name = "{0} {1} as {2} is {3}")
  @CsvSource({
    // Upload Exhibit A: super user, feature admin, senior admin → Admin, HA Senior.
    "POST, /exhibit-a, FTA_ADMIN, 404",
    "POST, /exhibit-a, FTA_HARVEST_AUTH_SENIOR_ADMIN, 404",
    "POST, /exhibit-a, FTA_HARVEST_AUTH_DISTRICT_ADMIN, 403",
    "POST, /exhibit-a, FTA_RANGE_DISTRICT_ADMIN, 403",
    "POST, /exhibit-a, FTA_RANGE_HEADQUARTERS_ADMIN, 403",
    "POST, /exhibit-a, FTA_VIEWER, 403",
    "POST, /exhibit-a, FTA_TIMBER_MARK_HEADQUARTERS_ADMIN, 403",
    // Regenerate Exhibit A (FTA306): Upload's roles, for its popup's lists and the request.
    "POST, /exhibit-a/regenerate, FTA_ADMIN, 404",
    "POST, /exhibit-a/regenerate, FTA_HARVEST_AUTH_SENIOR_ADMIN, 404",
    "POST, /exhibit-a/regenerate, FTA_HARVEST_AUTH_DISTRICT_ADMIN, 403",
    "POST, /exhibit-a/regenerate, FTA_RANGE_DISTRICT_ADMIN, 403",
    "POST, /exhibit-a/regenerate, FTA_RANGE_HEADQUARTERS_ADMIN, 403",
    "POST, /exhibit-a/regenerate, FTA_VIEWER, 403",
    "GET, /exhibit-a/regenerate, FTA_ADMIN, 404",
    "GET, /exhibit-a/regenerate, FTA_HARVEST_AUTH_SENIOR_ADMIN, 404",
    "GET, /exhibit-a/regenerate, FTA_VIEWER, 403",
    "GET, /exhibit-a/regenerate, FTA_HARVEST_AUTH_DISTRICT_ADMIN, 403",
    "GET, /exhibit-a/regenerate, FTA_RANGE_DISTRICT_ADMIN, 403",
    // The Exhibit A (FTA304): every reader of the tab but Range HQ (legacy FPB had no link).
    "GET, /exhibit-a, FTA_ADMIN, 404",
    "GET, /exhibit-a/image, FTA_VIEWER, 404",
    "GET, /exhibit-a/image, FTA_HARVEST_AUTH_DISTRICT_ADMIN, 404",
    "GET, /exhibit-a/image, FTA_TIMBER_MARK_DISTRICT_ADMIN, 404",
    "GET, /exhibit-a/image, FTA_RANGE_DISTRICT_ADMIN, 404",
    "GET, /exhibit-a, FTA_RANGE_HEADQUARTERS_ADMIN, 403",
    "GET, /exhibit-a/image, FTA_RANGE_HEADQUARTERS_ADMIN, 403",
    "GET, /exhibit-a/image, FTA_APT_ADMIN, 403",
    // Final permit and adjudication report: FTA950 reads, both range roles included.
    "GET, /final-permit, FTA_VIEWER, 404",
    "GET, /final-permit, FTA_RANGE_HEADQUARTERS_ADMIN, 404",
    "GET, /final-permit, FTA_RANGE_DISTRICT_ADMIN, 404",
    "GET, /adjudication-report, FTA_TIMBER_MARK_HEADQUARTERS_ADMIN, 404",
    "GET, /adjudication-report, FTA_RANGE_HEADQUARTERS_ADMIN, 404",
    "GET, /adjudication-report, FTA_APT_VIEWER, 403",
  })
  void enforcesTheRoleMatrix(String method, String path, String role, int expected)
      throws Exception {
    mvc.perform(request(HttpMethod.valueOf(method), APP + path)
            .with(user("u").authorities(AuthorityUtils.createAuthorityList(role)))
            .with(csrf()))
        .andExpect(status().is(expected));
  }
}
