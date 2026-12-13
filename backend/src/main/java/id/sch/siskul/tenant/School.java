package id.sch.siskul.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Sekolah (tenant). Tabel ini sengaja tidak punya {@code school_id} karena ia sendiri adalah sumber
 * tenant.
 *
 * <p>{@code code} adalah identitas yang diketik pengguna saat login. Kode tidak boleh berubah
 * setelah dibuat; aturan itu dijaga trigger database, bukan hanya validasi aplikasi.
 */
@Entity
@Table(name = "schools")
public class School {

  @Id private UUID id;

  @Column(nullable = false, length = 64)
  private String code;

  @Column(nullable = false)
  private String name;

  @Column private String address;

  @Column(name = "logo_url")
  private String logoUrl;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false)
  private String settings = "{}";

  @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
  private Instant updatedAt;

  protected School() {}

  /** Dipakai bootstrap untuk membuat sekolah pertama; bukan jalur API. */
  public static School forBootstrap(UUID id, String code, String name) {
    School school = new School();
    school.id = id;
    school.code = code;
    school.name = name;
    return school;
  }

  public UUID getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public String getName() {
    return name;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }
}
