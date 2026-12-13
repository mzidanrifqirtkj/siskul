# ADR 0002 — Refresh token, tenant filter, dan peran lintas sekolah

Tanggal: 2026-12-12
Status: diterima

## Konteks

Spec bagian 8 mewajibkan refresh token, tetapi model data bagian 5 tidak
memuat tabelnya. Spec bagian 3 juga mewajibkan filter tenant terpusat, dan
bagian 5 menyatakan semua tabel bisnis punya `school_id`. Section 4 memuat
SUPER_ADMIN yang mengelola lintas sekolah, yang tidak cocok dengan aturan itu.

## Keputusan

### Refresh token

1. Tabel `refresh_tokens` ditambahkan lewat migrasi V2, meski tidak ada di
   bagian 5 — kebutuhannya berasal dari bagian 8.
2. Yang disimpan hanya hash SHA-256 token; token asli dikirim sekali ke klien.
3. **Tabel ini sengaja tanpa `@TenantId`.** Token dicari berdasarkan hash
   sebelum identitas pengguna diketahui; filter tenant otomatis akan membuat
   token tidak pernah ditemukan. `school_id` tetap disimpan sebagai kolom biasa
   untuk pencabutan per sekolah dan audit.
4. Rotasi sederhana: setiap pemakaian mencabut token lama dan menerbitkan yang
   baru. Deteksi pemakaian ulang token yang sudah dicabut belum diimplementasikan.

### Filter tenant

5. `users.school_id` memakai `@TenantId` Hibernate. Tenant diisi dari klaim JWT
   oleh filter khusus yang dipasang setelah `BearerTokenAuthenticationFilter`.
6. Fail-closed: tanpa konteks tenant, resolver mengembalikan sentinel yang tidak
   cocok dengan sekolah mana pun, sehingga query tetap terfilter dan tidak
   berubah menjadi query lintas sekolah.
7. `AuthService.login` dan `refresh` sengaja **tanpa** `@Transactional`: Hibernate
   menetapkan tenant saat session dibuka, bukan saat query. Satu transaksi
   menyelubungi seluruh login akan membuka session sebelum sekolah diketahui.

### Peran lintas sekolah

8. SUPER_ADMIN **ditunda** dari Fase 1. `users.role` hanya berisi `SCHOOL_ADMIN`
   dan `TEACHER`, dijaga CHECK constraint. Sekolah percontohan hanya butuh admin
   sekolahnya sendiri, dan belum ada sekolah kedua yang perlu dikelola.

## Alasan

Menunda SUPER_ADMIN menghindari tiga desain yang semuanya buruk pada tahap ini:
`school_id` nullable (setiap query butuh cabang, persis kebocoran yang ingin
dicegah), tabel pengguna terpisah (jalur login dan test kedua sebelum ada
kebutuhan), atau sekolah "root" fiktif di tabel bisnis. Penambahan nanti bersifat
aditif; tidak perlu migrasi data lama.

## Konsekuensi

- Menambah SUPER_ADMIN kelak memerlukan migrasi baru; jangan mengubah CHECK
  constraint diam-diam.
- Filter tenant berlaku global, termasuk untuk calon SUPER_ADMIN. Fitur lintas
  sekolah nanti harus memakai jalur eksplisit (root tenant Hibernate atau
  repository tanpa filter), bukan token biasa.
- Rate limit in-memory per instance; ganti ke Redis saat deploy lebih dari satu
  instance.
