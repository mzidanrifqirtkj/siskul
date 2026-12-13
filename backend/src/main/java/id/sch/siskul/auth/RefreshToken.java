package id.sch.siskul.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Refresh token disimpan sebagai hash, bukan token asli, sehingga bocornya tabel ini tidak langsung
 * memberi akses.
 *
 * <p>Entity ini sengaja tanpa {@code @TenantId}: token dicari berdasarkan hash sebelum pengguna
 * dikenali, jadi filter tenant otomatis akan membuat token tidak pernah ditemukan. {@code schoolId}
 * tetap disimpan sebagai kolom biasa untuk revoke per sekolah dan audit.
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

  @Id private UUID id;

  @Column(name = "school_id", nullable = false, updatable = false)
  private UUID schoolId;

  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Column(name = "token_hash", nullable = false, unique = true)
  private String tokenHash;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(name = "revoked_at")
  private Instant revokedAt;

  @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
  private Instant updatedAt;

  protected RefreshToken() {}

  public RefreshToken(UUID id, UUID schoolId, UUID userId, String tokenHash, Instant expiresAt) {
    this.id = id;
    this.schoolId = schoolId;
    this.userId = userId;
    this.tokenHash = tokenHash;
    this.expiresAt = expiresAt;
  }

  /** Token dianggap hidup hanya bila belum dicabut dan belum kedaluwarsa. */
  public boolean isUsable(Instant now) {
    return revokedAt == null && expiresAt.isAfter(now);
  }

  public void revoke(Instant now) {
    this.revokedAt = now;
  }

  public UUID getUserId() {
    return userId;
  }

  public UUID getSchoolId() {
    return schoolId;
  }
}
