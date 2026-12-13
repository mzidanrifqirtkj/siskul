package id.sch.siskul.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

/**
 * Akun pengguna sekolah. {@code school_id} memakai {@link TenantId} sehingga Hibernate mengisinya
 * otomatis saat insert dan memfilternya saat query.
 *
 * <p>Email unik per sekolah, bukan global. Perbandingan memakai huruf kecil, dijaga juga oleh
 * unique index di database.
 */
@Entity
@Table(name = "users")
public class User {

  @Id private UUID id;

  @TenantId
  @Column(name = "school_id", nullable = false, updatable = false)
  private UUID schoolId;

  @Column(nullable = false, length = 320)
  private String email;

  @Column(name = "password_hash", nullable = false)
  private String passwordHash;

  @Column(name = "full_name", nullable = false)
  private String fullName;

  @Column(nullable = false, length = 32)
  private String role;

  @Column(name = "is_active", nullable = false)
  private boolean active = true;

  @Column(name = "deleted_at")
  private Instant deletedAt;

  @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
  private Instant updatedAt;

  protected User() {}

  public User(
      UUID id, UUID schoolId, String email, String passwordHash, String fullName, Role role) {
    this.id = id;
    this.schoolId = schoolId;
    this.email = email;
    this.passwordHash = passwordHash;
    this.fullName = fullName;
    this.role = role.name();
  }

  public UUID getId() {
    return id;
  }

  public UUID getSchoolId() {
    return schoolId;
  }

  public String getEmail() {
    return email;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public String getFullName() {
    return fullName;
  }

  public Role getRole() {
    return Role.valueOf(role);
  }

  public boolean isActive() {
    return active && deletedAt == null;
  }
}
