package id.sch.siskul;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import id.sch.siskul.tenant.School;
import id.sch.siskul.tenant.SchoolRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Aturan kode sekolah sengaja juga ditegakkan database, bukan hanya DTO, agar jalur lain (migrasi
 * data, skrip operator) tidak bisa menyelundupkan nilai yang tidak sah.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("test")
class SchoolCodeConstraintTest {

  @Autowired private SchoolRepository schools;
  @Autowired private JdbcTemplate jdbc;

  @Test
  void kode_huruf_besar_ditolak() {
    assertThatThrownBy(
            () -> schools.save(School.forBootstrap(UUID.randomUUID(), "Sekolah-Besar", "X")))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void kode_dengan_tanda_hubung_di_ujung_ditolak() {
    assertThatThrownBy(() -> schools.save(School.forBootstrap(UUID.randomUUID(), "-awal", "X")))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThatThrownBy(() -> schools.save(School.forBootstrap(UUID.randomUUID(), "akhir-", "X")))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void kode_cadangan_ditolak() {
    assertThatThrownBy(() -> schools.save(School.forBootstrap(UUID.randomUUID(), "admin", "X")))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void kode_dua_kali_ditolak() {
    String code = "sama-" + UUID.randomUUID().toString().substring(0, 8);
    schools.save(School.forBootstrap(UUID.randomUUID(), code, "Pertama"));

    assertThatThrownBy(() -> schools.save(School.forBootstrap(UUID.randomUUID(), code, "Kedua")))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void kode_tidak_bisa_diubah_setelah_dibuat() {
    String code = "tetap-" + UUID.randomUUID().toString().substring(0, 8);
    School school = schools.save(School.forBootstrap(UUID.randomUUID(), code, "Tetap"));

    assertThatThrownBy(() ->
            jdbc.update(
                "update schools set code = ? where id = ?", "ganti-" + code, school.getId()))
        .hasMessageContaining("tidak boleh diubah");
  }
}
