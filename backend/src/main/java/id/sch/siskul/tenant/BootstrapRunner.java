package id.sch.siskul.tenant;

import id.sch.siskul.auth.Role;
import id.sch.siskul.auth.User;
import id.sch.siskul.auth.UserRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Membuat sekolah percontohan dan akun admin pertamanya saat database masih kosong.
 *
 * <p>Dijalankan sebagai kode, bukan seed SQL, karena password harus di-hash di runtime dan harus
 * bisa diganti lewat environment tanpa menulis hash ke repo. Aman dijalankan berulang: bila sudah
 * ada sekolah, tidak ada yang berubah.
 *
 * <p>Tidak aktif di profil {@code test} agar test mengendalikan datanya sendiri.
 */
@Component
@Profile("!test")
public class BootstrapRunner implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(BootstrapRunner.class);

  private final SchoolRepository schools;
  private final UserRepository users;
  private final PasswordEncoder passwordEncoder;
  private final String schoolCode;
  private final String schoolName;
  private final String adminEmail;
  private final String adminPassword;
  private final String adminName;

  public BootstrapRunner(
      SchoolRepository schools,
      UserRepository users,
      PasswordEncoder passwordEncoder,
      @Value("${siskul.bootstrap.school-code}") String schoolCode,
      @Value("${siskul.bootstrap.school-name}") String schoolName,
      @Value("${siskul.bootstrap.admin-email}") String adminEmail,
      @Value("${siskul.bootstrap.admin-password}") String adminPassword,
      @Value("${siskul.bootstrap.admin-name}") String adminName) {
    this.schools = schools;
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.schoolCode = schoolCode;
    this.schoolName = schoolName;
    this.adminEmail = adminEmail;
    this.adminPassword = adminPassword;
    this.adminName = adminName;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (schools.count() > 0) {
      return;
    }
    if (adminPassword.isBlank()) {
      log.warn(
          "Bootstrap dilewati: SISKUL_BOOTSTRAP_ADMIN_PASSWORD belum diisi. "
              + "Tidak ada akun yang dibuat.");
      return;
    }

    // Sengaja tanpa @Transactional: Hibernate menetapkan tenant saat session
    // dibuka. Bila seluruh metode berjalan dalam satu transaksi, session sudah
    // terbuka sebelum sekolah dibuat dan admin akan tersimpan dengan tenant
    // sentinel — tidak terlihat dan tidak bisa login. Setiap repository di sini
    // memakai transaksinya sendiri.
    School school = schools.save(School.forBootstrap(UUID.randomUUID(), schoolCode, schoolName));
    SchoolContext.set(school.getId());
    try {
      users.save(
          new User(
              UUID.randomUUID(),
              school.getId(),
              adminEmail.toLowerCase(java.util.Locale.ROOT),
              passwordEncoder.encode(adminPassword),
              adminName,
              Role.SCHOOL_ADMIN));
      log.info("Bootstrap membuat sekolah '{}' dan admin '{}'", schoolCode, adminEmail);
    } finally {
      SchoolContext.unset();
    }
  }
}
