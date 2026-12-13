package id.sch.siskul.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Menerbitkan dan mencabut refresh token.
 *
 * <p>Token asli hanya dikirim sekali ke klien; database menyimpan hash SHA-256. Rotasi sederhana
 * dipakai: setiap pemakaian menerbitkan token baru dan mencabut yang lama. Deteksi pemakaian ulang
 * token yang sudah dicabut belum dilakukan (lihat docs/adr).
 */
@Service
public class RefreshTokenService {

  private final RefreshTokenRepository repository;
  private final Duration ttl;
  private final SecureRandom random = new SecureRandom();

  public RefreshTokenService(
      RefreshTokenRepository repository, @Value("${siskul.auth.refresh-token-ttl}") Duration ttl) {
    this.repository = repository;
    this.ttl = ttl;
  }

  /**
   * @return token mentah yang dikirim ke klien; hanya hash-nya yang disimpan.
   */
  @Transactional
  public String issue(User user, Instant now) {
    byte[] raw = new byte[32];
    random.nextBytes(raw);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    repository.save(
        new RefreshToken(
            UUID.randomUUID(), user.getSchoolId(), user.getId(), hash(token), now.plus(ttl)));
    return token;
  }

  /** Mencari token yang masih bisa dipakai. Tidak melempar saat token tidak ada. */
  @Transactional(readOnly = true)
  public RefreshToken findUsable(String token, Instant now) {
    return repository
        .findByTokenHash(hash(token))
        .filter(found -> found.isUsable(now))
        .orElse(null);
  }

  /**
   * Rotasi: cabut token lama lalu terbitkan yang baru untuk pengguna yang sama.
   *
   * <p>Token dimuat ulang di dalam transaksi ini. Entity yang dikembalikan {@link #findUsable}
   * sudah terlepas dari session (transaksi pembacanya selesai), sehingga mengubahnya langsung tidak
   * akan tersimpan.
   */
  @Transactional
  public String rotate(String oldToken, User user, Instant now) {
    repository.findByTokenHash(hash(oldToken)).ifPresent(found -> found.revoke(now));
    return issue(user, now);
  }

  @Transactional
  public void revoke(String token, Instant now) {
    repository.findByTokenHash(hash(token)).ifPresent(found -> found.revoke(now));
  }

  /**
   * Hash deterministik agar pencarian berdasarkan token tetap satu query. Token asli berentropi 256
   * bit, jadi SHA-256 tanpa salt tetap aman dari tebak-tebakan.
   */
  static String hash(String token) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException("SHA-256 wajib tersedia di setiap JRE", impossible);
    }
  }
}
