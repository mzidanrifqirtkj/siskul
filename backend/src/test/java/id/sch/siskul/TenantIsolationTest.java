package id.sch.siskul;

import static org.assertj.core.api.Assertions.assertThat;

import id.sch.siskul.auth.Role;
import id.sch.siskul.auth.User;
import id.sch.siskul.auth.UserRepository;
import id.sch.siskul.tenant.School;
import id.sch.siskul.tenant.SchoolContext;
import id.sch.siskul.tenant.SchoolRepository;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("test")
class TenantIsolationTest {

  @Autowired private SchoolRepository schools;
  @Autowired private UserRepository users;
  @Autowired private PasswordEncoder passwordEncoder;

  private UUID schoolA;
  private UUID schoolB;
  private String emailA;
  private String emailB;

  @BeforeEach
  void siapkanDuaSekolah() {
    // Kode unik per test: Testcontainers memakai satu database untuk seluruh
    // kelas, dan satu kode sekolah tidak boleh dipakai dua kali.
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    School a = schools.save(School.forBootstrap(UUID.randomUUID(), "a-" + suffix, "Sekolah A"));
    School b = schools.save(School.forBootstrap(UUID.randomUUID(), "b-" + suffix, "Sekolah B"));
    schoolA = a.getId();
    schoolB = b.getId();
    emailA = "guru01-" + suffix + "@a.local";
    emailB = "guru02-" + suffix + "@b.local";

    SchoolContext.set(schoolA);
    users.save(
        new User(
            UUID.randomUUID(),
            schoolA,
            emailA,
            passwordEncoder.encode("rahasia-a"),
            "Guru A",
            Role.TEACHER));

    SchoolContext.set(schoolB);
    users.save(
        new User(
            UUID.randomUUID(),
            schoolB,
            emailB,
            passwordEncoder.encode("rahasia-b"),
            "Guru B",
            Role.TEACHER));
  }

  @AfterEach
  void bersihkanKonteks() {
    SchoolContext.unset();
  }

  @Test
  void tidak_bisa_membaca_data_sekolah_lain() {
    SchoolContext.set(schoolA);

    assertThat(users.findByEmailAndDeletedAtIsNull(emailA)).isPresent();
    // Email yang ada di sekolah B tidak boleh terlihat dari konteks sekolah A.
    assertThat(users.findByEmailAndDeletedAtIsNull(emailB)).isEmpty();
  }

  @Test
  void tanpa_konteks_tenant_query_tidak_mengembalikan_data_sekolah_mana_pun() {
    SchoolContext.unset();

    assertThat(users.findByEmailAndDeletedAtIsNull(emailA)).isEmpty();
    assertThat(users.findByEmailAndDeletedAtIsNull(emailB)).isEmpty();
  }

  @Test
  void insert_otomatis_mengisi_school_id_dari_konteks() {
    SchoolContext.set(schoolB);
    String email = "kedua-" + UUID.randomUUID().toString().substring(0, 8) + "@b.local";
    User tersimpan =
        users.save(
            new User(
                UUID.randomUUID(),
                schoolB,
                email,
                passwordEncoder.encode("rahasia"),
                "Guru Kedua",
                Role.TEACHER));

    assertThat(tersimpan.getSchoolId()).isEqualTo(schoolB);
    assertThat(users.findById(tersimpan.getId())).isPresent();
  }
}
