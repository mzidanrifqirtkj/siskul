package id.sch.siskul;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("test")
class SiskulApplicationTests {

  @Autowired private JdbcTemplate jdbcTemplate;

  // Test ini gagal bila Flyway tidak jalan atau migrasi baseline hilang,
  // sehingga membuktikan fondasi database benar-benar terpasang.
  @Test
  void konteks_spring_boot_boot_dan_migrasi_flyway_terjalankan() {
    Integer applied =
        jdbcTemplate.queryForObject(
            "select count(*) from flyway_schema_history where success", Integer.class);

    assertThat(applied).isNotNull().isPositive();
  }
}
