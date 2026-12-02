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
 * Pins who reaches the tenure note writes (FTA970). A 403 is the filter chain refusing; a 404
 * means the request got past it, as no controller is loaded here. Who may change a given note
 * (its author or an Administrator) is NotesService's.
 */
@SpringJUnitWebConfig(TenureNotesAuthorizationRulesTest.Config.class)
@DisplayName("Unit Test | tenure notes URL rules")
class TenureNotesAuthorizationRulesTest {

  private static final String ADMIN = "FTA_ADMIN";
  private static final String VIEWER = "FTA_VIEWER";
  private static final String TM_DISTRICT = "FTA_TIMBER_MARK_DISTRICT_ADMIN";
  private static final String HARVEST = "FTA_HARVEST_AUTH_DISTRICT_ADMIN";
  private static final String APT = "FTA_APT_ADMIN";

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
    "PUT, /api/fta/tenures/A1/notes/7, " + ADMIN + ", 404",
    "PUT, /api/fta/tenures/A1/notes/7, " + TM_DISTRICT + ", 404",
    "PUT, /api/fta/tenures/A1/notes/7, " + HARVEST + ", 404",
    "PUT, /api/fta/tenures/A1/notes/7, " + VIEWER + ", 403",
    "PUT, /api/fta/tenures/A1/notes/7, " + APT + ", 403",
    "POST, /api/fta/tenures/A1/notes, " + HARVEST + ", 404",
    "POST, /api/fta/tenures/A1/notes, " + VIEWER + ", 403",
    // No delete: notes are kept.
    "DELETE, /api/fta/tenures/A1/notes/7, " + HARVEST + ", 403",
  })
  void enforcesTheRoleMatrix(String method, String path, String role, int expected)
      throws Exception {
    mvc.perform(request(HttpMethod.valueOf(method), path)
            .with(user("u").authorities(AuthorityUtils.createAuthorityList(role)))
            .with(csrf()))
        .andExpect(status().is(expected));
  }
}
