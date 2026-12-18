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
 * Pins who reaches a map feature's image (legacy FTA305 Feature Image, linked from FTA952 and
 * FTA905): legacy's FTA305 row is FTA304's, so the Exhibit A's readers — every role but Range HQ
 * (legacy FPB had no link) and the APT roles. A 403 is the filter chain refusing; a 404 means the
 * request got past it, as no controller is loaded.
 */
@SpringJUnitWebConfig(MapFeatureImageAuthorizationRulesTest.Config.class)
@DisplayName("Unit Test | map feature image URL rules (FTA305)")
class MapFeatureImageAuthorizationRulesTest {

  private static final String FEATURE = "/api/fta/tenures/A12345/map-features/9";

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
    "GET, /exhibit-a, FTA_ADMIN, 404",
    "GET, /exhibit-a/image, FTA_ADMIN, 404",
    "GET, /exhibit-a, FTA_VIEWER, 404",
    "GET, /exhibit-a/image, FTA_VIEWER, 404",
    "GET, /exhibit-a, FTA_HARVEST_AUTH_SENIOR_ADMIN, 404",
    "GET, /exhibit-a/image, FTA_HARVEST_AUTH_SENIOR_ADMIN, 404",
    "GET, /exhibit-a, FTA_HARVEST_AUTH_DISTRICT_ADMIN, 404",
    "GET, /exhibit-a/image, FTA_HARVEST_AUTH_DISTRICT_ADMIN, 404",
    "GET, /exhibit-a, FTA_TIMBER_MARK_HEADQUARTERS_ADMIN, 404",
    "GET, /exhibit-a/image, FTA_TIMBER_MARK_HEADQUARTERS_ADMIN, 404",
    "GET, /exhibit-a, FTA_TIMBER_MARK_DISTRICT_ADMIN, 404",
    "GET, /exhibit-a/image, FTA_TIMBER_MARK_DISTRICT_ADMIN, 404",
    "GET, /exhibit-a, FTA_RANGE_DISTRICT_ADMIN, 404",
    "GET, /exhibit-a/image, FTA_RANGE_DISTRICT_ADMIN, 404",
    "GET, /exhibit-a, FTA_RANGE_HEADQUARTERS_ADMIN, 403",
    "GET, /exhibit-a/image, FTA_RANGE_HEADQUARTERS_ADMIN, 403",
    "GET, /exhibit-a, FTA_APT_ADMIN, 403",
    "GET, /exhibit-a/image, FTA_APT_ADMIN, 403",
    "GET, /exhibit-a, FTA_APT_VIEWER, 403",
    "GET, /exhibit-a/image, FTA_APT_VIEWER, 403",
    // Reads only.
    "POST, /exhibit-a, FTA_HARVEST_AUTH_SENIOR_ADMIN, 403",
    "PUT, /exhibit-a, FTA_VIEWER, 403",
  })
  void enforcesTheRoleMatrix(String method, String path, String role, int expected)
      throws Exception {
    mvc.perform(request(HttpMethod.valueOf(method), FEATURE + path)
            .with(user("u").authorities(AuthorityUtils.createAuthorityList(role)))
            .with(csrf()))
        .andExpect(status().is(expected));
  }
}
