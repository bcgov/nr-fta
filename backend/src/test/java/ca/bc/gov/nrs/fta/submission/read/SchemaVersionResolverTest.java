package ca.bc.gov.nrs.fta.submission.read;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

@DisplayName("Unit Test | SchemaVersionResolver")
class SchemaVersionResolverTest {

  @Test
  void theVersionIsReadFromTheUrlWhenEsfTablesAreNotGranted() {
    JdbcTemplate jdbc = mock(JdbcTemplate.class);
    when(jdbc.query(anyString(), any(RowMapper.class), any(), any()))
        .thenThrow(new BadSqlGrammarException("x", "q", new java.sql.SQLException("ORA-00942")));

    assertThat(new SchemaVersionResolver(jdbc).resolve("https://x.test/fta/10/mof-fta.xsd"))
        .hasValueSatisfying(v -> {
          assertThat(v.version()).isEqualTo(10);
          assertThat(v.supported()).isTrue();
        });
  }

  @Test
  void urlVersionsAreFoundInTheirUsualShapes() {
    assertThat(SchemaVersionResolver.fromUrl("http://a/schema/fta/9/mof-fta.xsd"))
        .hasValueSatisfying(v -> assertThat(v.version()).isEqualTo(9));
    assertThat(SchemaVersionResolver.fromUrl("http://a/FTA_SUBMISSION_xmlschemas_v10/xsd/MOF/mof-fta.xsd"))
        .hasValueSatisfying(v -> assertThat(v.version()).isEqualTo(10));
    assertThat(SchemaVersionResolver.fromUrl("http://a/fta/8/mof-fta.xsd"))
        .hasValueSatisfying(v -> assertThat(v.supported()).isFalse());
    assertThat(SchemaVersionResolver.fromUrl("http://a/schema/mof-fta.xsd")).isEmpty();
  }
}
