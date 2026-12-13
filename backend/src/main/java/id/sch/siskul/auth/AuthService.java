package id.sch.siskul.auth;

import id.sch.siskul.tenant.School;
import id.sch.siskul.tenant.SchoolContext;
import id.sch.siskul.tenant.SchoolRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Login dan refresh token.
 *
 * <p>Semua kegagalan login menghasilkan pesan dan kelas yang sama ({@link
 * InvalidCredentialsException}) supaya tidak bisa dipakai menebak akun mana yang ada. Waktu respons
 * juga disamakan: bila sekolah atau email tidak ditemukan, password tetap dicek terhadap hash
 * tiruan, sehingga waktu respons tidak membocorkan keberadaan akun.
 *
 * <p>Peran kelas ini adalah penjaga aturan bisnis auth; controller hanya menerjemahkan HTTP.
 */
@Service
public class AuthService {

  /**
   * Hash BCrypt dari string acak. Dipakai hanya untuk menyamakan waktu respons; tidak ada password
   * sah yang cocok dengan hash ini.
   */
  private static final String DUMMY_HASH =
      "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

  private final SchoolRepository schools;
  private final UserRepository users;
  private final PasswordEncoder passwordEncoder;
  private final AccessTokenService accessTokens;
  private final RefreshTokenService refreshTokens;
  private final Clock clock;

  public AuthService(
      SchoolRepository schools,
      UserRepository users,
      PasswordEncoder passwordEncoder,
      AccessTokenService accessTokens,
      RefreshTokenService refreshTokens,
      Clock clock) {
    this.schools = schools;
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.accessTokens = accessTokens;
    this.refreshTokens = refreshTokens;
    this.clock = clock;
  }

  /**
   * Login memakai kode sekolah yang diketik pengguna. Konteks tenant sengaja diisi sekolah itu
   * sebelum query pengguna, sehingga filter tenant tetap berlaku dan pencarian email hanya mencakup
   * sekolah tersebut.
   *
   * <p>Sengaja tanpa {@code @Transactional}: Hibernate menetapkan tenant pada saat session dibuka,
   * bukan pada saat query. Bila seluruh metode berada dalam satu transaksi, session sudah terbuka
   * sebelum sekolah diketahui dan filter tenant akan memakai nilai kosong, sehingga pengguna sah
   * pun tidak ditemukan. Setiap panggilan repository di sini membuka session sendiri setelah
   * konteks terisi.
   */
  public AuthResult login(String schoolCode, String email, String password) {
    Instant now = Instant.now(clock);
    School school = schools.findByCode(schoolCode).orElse(null);
    if (school == null) {
      passwordEncoder.matches(password, DUMMY_HASH);
      throw new InvalidCredentialsException();
    }

    SchoolContext.set(school.getId());
    try {
      User user =
          users
              .findByEmailAndDeletedAtIsNull(email.toLowerCase(java.util.Locale.ROOT))
              .filter(User::isActive)
              .orElse(null);
      if (user == null) {
        // Sekolah ada tetapi email tidak: cek hash tiruan agar waktu respons
        // tetap sebanding dengan login sungguhan.
        passwordEncoder.matches(password, DUMMY_HASH);
        throw new InvalidCredentialsException();
      }
      if (!passwordEncoder.matches(password, user.getPasswordHash())) {
        throw new InvalidCredentialsException();
      }
      return issue(user, now);
    } finally {
      SchoolContext.unset();
    }
  }

  /** Menukar refresh token yang sah dengan pasangan token baru. */
  public AuthResult refresh(String refreshToken) {
    Instant now = Instant.now(clock);
    RefreshToken stored = refreshTokens.findUsable(refreshToken, now);
    if (stored == null) {
      throw new InvalidCredentialsException();
    }

    SchoolContext.set(stored.getSchoolId());
    try {
      User user =
          users
              .findById(stored.getUserId())
              .filter(User::isActive)
              .orElseThrow(InvalidCredentialsException::new);
      return new AuthResult(
          accessTokens.issue(user, now), refreshTokens.rotate(refreshToken, user, now), user);
    } finally {
      SchoolContext.unset();
    }
  }

  @Transactional
  public void logout(String refreshToken) {
    refreshTokens.revoke(refreshToken, Instant.now(clock));
  }

  private AuthResult issue(User user, Instant now) {
    return new AuthResult(accessTokens.issue(user, now), refreshTokens.issue(user, now), user);
  }

  /** Pasangan token yang dikembalikan ke klien. */
  public record AuthResult(
      AccessTokenService.IssuedToken accessToken, String refreshToken, User user) {}

  /** Kegagalan login yang sengaja tidak membedakan penyebabnya bagi klien. */
  public static class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
      super("Email atau password salah");
    }
  }
}
