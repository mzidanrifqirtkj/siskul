package id.sch.siskul.tenant;

import java.util.UUID;

/**
 * Menyimpan sekolah dari permintaan yang sedang diproses. Nilainya hanya diisi setelah JWT
 * diverifikasi atau saat bootstrap; kelas lain tidak boleh menulis.
 *
 * <p>Ada dua keadaan yang harus dibedakan dengan tegas:
 *
 * <ul>
 *   <li>belum diatur — tidak ada konteks tenant sama sekali;
 *   <li>diatur ke {@code null} — konteks sengaja lintas sekolah (mis. login sebelum identitas
 *       diketahui).
 * </ul>
 *
 * <p>Filter Hibernate memperlakukan keduanya sebagai "tidak ada tenant" dan menolak query
 * bertenant, sehingga tidak ada jalan untuk membaca data sekolah lain hanya karena konteks belum
 * diisi.
 */
public final class SchoolContext {

  private static final ThreadLocal<Holder> CURRENT = new ThreadLocal<>();

  private SchoolContext() {}

  /** Mengisi tenant untuk thread ini. Dipanggil filter JWT setelah verifikasi. */
  public static void set(UUID schoolId) {
    CURRENT.set(new Holder(schoolId));
  }

  /** Menandai thread ini sengaja tanpa tenant (mis. saat login). */
  public static void clear() {
    CURRENT.set(new Holder(null));
  }

  /** Mencabut nilai thread-local agar tidak bocor antar-request. */
  public static void unset() {
    CURRENT.remove();
  }

  /**
   * @return tenant aktif, atau {@code null} bila sengaja lintas sekolah.
   */
  public static UUID get() {
    Holder holder = CURRENT.get();
    return holder == null ? null : holder.schoolId;
  }

  private record Holder(UUID schoolId) {}
}
