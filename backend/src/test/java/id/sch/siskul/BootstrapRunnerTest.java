package id.sch.siskul;

import static org.assertj.core.api.Assertions.assertThat;

import id.sch.siskul.auth.UserRepository;
import id.sch.siskul.tenant.BootstrapRunner;
import id.sch.siskul.tenant.School;
import id.sch.siskul.tenant.SchoolContext;
import id.sch.siskul.tenant.SchoolRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Bootstrap harus benar-benar membuat admin yang bisa login. Test ini menangkap kesalahan tenant:
 * dengan transaksi menyelubungi seluruh bootstrap, admin tersimpan dengan tenant sentinel dan tidak
 * akan pernah ditemukan.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(
    properties = {
      // Profil "test" mengecualikan BootstrapRunner, jadi test ini sengaja tanpa
      // profil dan mengisi konfigurasi yang dibutuhkan secara langsung.
      "siskul.auth.jwt.secret=test-only-secret-key-for-jwt-32bytes!",
      "siskul.auth.access-token-ttl=PT15M",
      "siskul.auth.refresh-token-ttl=P30D",
      "siskul.auth.rate-limit.per-account=5",
      "siskul.auth.rate-limit.per-account-window=PT15M",
      "siskul.auth.rate-limit.per-school=300",
      "siskul.auth.rate-limit.per-school-window=PT15M",
      "siskul.bootstrap.admin-password=rahasia-bootstrap-uji",
      "siskul.bootstrap.school-code=boot-tes",
      "siskul.bootstrap.admin-email=admin.boot@uji.local"
    })
class BootstrapRunnerTest {

  @Autowired private BootstrapRunner runner;
  @Autowired private SchoolRepository schools;
  @Autowired private UserRepository users;
  @Autowired private JdbcTemplate jdbc;

  @Test
  void bootstrap_membuat_sekolah_dan_admin_yang_terlihat_di_tenant_nya() {
    // Kosongkan tabel agar bootstrap benar-benar berjalan.
    jdbc.execute("delete from refresh_tokens");
    jdbc.execute("delete from users");
    jdbc.execute("delete from schools");

    runner.run(new DefaultApplicationArguments(new String[0]));

    School school = schools.findByCode("boot-tes").orElseThrow();
    assertThat(school.getName()).isNotBlank();

    SchoolContext.set(school.getId());
    try {
      assertThat(users.findByEmailAndDeletedAtIsNull("admin.boot@uji.local")).isPresent();
    } finally {
      SchoolContext.unset();
    }

    // Admin tidak boleh tersimpan dengan tenant sentinel.
    Integer sentinel =
        jdbc.queryForObject(
            "select count(*) from users where school_id = ?", Integer.class, new UUID(0L, 0L));
    assertThat(sentinel).isZero();
  }

  @Test
  void bootstrap_tidak_berjalan_dua_kali() {
    runner.run(new DefaultApplicationArguments(new String[0]));
    long sebelum = schools.count();
    runner.run(new DefaultApplicationArguments(new String[0]));

    assertThat(schools.count()).isEqualTo(sebelum);
  }
}
