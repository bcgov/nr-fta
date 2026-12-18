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
 * Pins who reaches a tenure application's metrics and holds (legacy FTA952 / FTA953). A 403 is
 * the filter chain refusing; a 404 means the request got past it, as no controller is loaded
 * here. Reading (and Export) is the tenure application tab's read; the writes are FTA_ADMIN's
 * and the two harvest roles' — legacy's Feature Admin, Senior Admin and Admin Staff.
 */
@SpringJUnitWebConfig(TenureAppMetricsAuthorizationRulesTest.Config.class)
@DisplayName("Unit Test | FTA952/953 tenure application metrics URL rules")
class TenureAppMetricsAuthorizationRulesTest {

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

  private static final String M = "/api/fta/tenures/A12345/tenure-applications/77/metrics";

  @Autowired private WebApplicationContext context;
  private MockMvc mvc;

  @BeforeEach
  void setUp() {
    mvc = webAppContextSetup(context).apply(SecurityMockMvcConfigurers.springSecurity()).build();
  }

  @ParameterizedTest(name = "{0} {1} as {2} is {3}")
  @CsvSource({
    // Reads: everyone who reads the tenure application tab.
    "GET, " + M + ", FTA_ADMIN, 404",
    "GET, " + M + ", FTA_VIEWER, 404",
    "GET, " + M + ", FTA_HARVEST_AUTH_SENIOR_ADMIN, 404",
    "GET, " + M + ", FTA_HARVEST_AUTH_DISTRICT_ADMIN, 404",
    "GET, " + M + ", FTA_TIMBER_MARK_HEADQUARTERS_ADMIN, 404",
    "GET, " + M + ", FTA_TIMBER_MARK_DISTRICT_ADMIN, 404",
    "GET, " + M + ", FTA_RANGE_HEADQUARTERS_ADMIN, 404",
    "GET, " + M + ", FTA_RANGE_DISTRICT_ADMIN, 404",
    "GET, " + M + ", FTA_APT_ADMIN, 403",
    "GET, " + M + ", NONE, 403",
    "GET, " + M + "/export, FTA_VIEWER, 404",
    "GET, " + M + "/export, FTA_APT_VIEWER, 403",
    // Save.
    "PUT, " + M + ", FTA_ADMIN, 404",
    "PUT, " + M + ", FTA_HARVEST_AUTH_SENIOR_ADMIN, 404",
    "PUT, " + M + ", FTA_HARVEST_AUTH_DISTRICT_ADMIN, 404",
    "PUT, " + M + ", FTA_VIEWER, 403",
    "PUT, " + M + ", FTA_TIMBER_MARK_HEADQUARTERS_ADMIN, 403",
    "PUT, " + M + ", FTA_RANGE_HEADQUARTERS_ADMIN, 403",
    "PUT, " + M + ", FTA_RANGE_DISTRICT_ADMIN, 403",
    "PUT, " + M + ", FTA_APT_ADMIN, 403",
    // Place on Hold, edit, end, delete.
    "POST, " + M + "/holds, FTA_ADMIN, 404",
    "POST, " + M + "/holds, FTA_HARVEST_AUTH_SENIOR_ADMIN, 404",
    "POST, " + M + "/holds, FTA_HARVEST_AUTH_DISTRICT_ADMIN, 404",
    "POST, " + M + "/holds, FTA_VIEWER, 403",
    "POST, " + M + "/holds, FTA_TIMBER_MARK_DISTRICT_ADMIN, 403",
    "POST, " + M + "/holds, FTA_RANGE_DISTRICT_ADMIN, 403",
    "PUT, " + M + "/holds/5, FTA_HARVEST_AUTH_DISTRICT_ADMIN, 404",
    "PUT, " + M + "/holds/5, FTA_VIEWER, 403",
    "POST, " + M + "/holds/5/end, FTA_HARVEST_AUTH_DISTRICT_ADMIN, 404",
    "POST, " + M + "/holds/5/end, FTA_RANGE_HEADQUARTERS_ADMIN, 403",
    "DELETE, " + M + "/holds/5, FTA_HARVEST_AUTH_SENIOR_ADMIN, 404",
    "DELETE, " + M + "/holds/5, FTA_TIMBER_MARK_HEADQUARTERS_ADMIN, 403",
    "DELETE, " + M + "/holds/5, NONE, 403",
    // Nothing else under the application opens to the harvest roles by this rule.
    "POST, /api/fta/tenures/A12345/tenure-applications/77/issue-permit, "
        + "FTA_HARVEST_AUTH_DISTRICT_ADMIN, 403",
  })
  void enforcesTheRoleMatrix(String method, String path, String role, int expected)
      throws Exception {
    mvc.perform(request(HttpMethod.valueOf(method), path)
            .with(user("u").authorities(AuthorityUtils.createAuthorityList(role)))
            .with(csrf()))
        .andExpect(status().is(expected));
  }
}
