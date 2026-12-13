# ADR 0001 — Login dengan kode sekolah

Tanggal: 2026-12-12
Status: diterima

## Konteks

Fase 1 memperkenalkan `schools` dan `users`. Spec bagian 5 menetapkan email
unik **per sekolah**, bukan global, sehingga login harus tahu sekolah mana yang
dituju sebelum mencari akun. Model data belum memiliki identitas sekolah yang
bisa diketik manusia: satu-satunya penanda adalah `id` (UUID).

## Keputusan

1. `schools` mendapat kolom `code` yang wajib, unik, dan dipakai pada form login.
2. DTO login: `{schoolCode, email, password}`. Klien tidak mengirim `schoolId`.
3. Tenant request berikutnya diambil dari klaim JWT `sid`, bukan dari input.
4. Pesan gagal login seragam ("Email atau password salah") dan waktu respons
   disamakan dengan menjalankan pengecekan hash tiruan bila sekolah atau email
   tidak ditemukan, untuk mencegah enumerasi akun.
5. Batas percobaan: ketat (5 / 15 menit) per IP + kode sekolah + email; longgar
   (300 / 15 menit) per kode sekolah, karena satu sekolah sering berbagi IP
   (lab komputer / wifi kantor) dan batas ketat di sana akan mengunci seluruh
   sekolah.
6. Aturan kode ditegakkan di database: `code = lower(code)`, format
   `^[a-z0-9]([a-z0-9-]{1,62})[a-z0-9]$`, kata cadangan ditolak, dan trigger
   menolak perubahan `code` setelah baris dibuat.
7. Kode sekolah awal diisi lewat environment (`SISKUL_BOOTSTRAP_SCHOOL_CODE`),
   dipakai oleh bootstrap yang hanya berjalan saat tabel `schools` kosong.

## Alasan

UUID adalah penghitung sekolah, bukan identitas yang bisa dihafal; menaruhnya
di form login harian akan menyulitkan guru dan mendorong frontend menyimpan
UUID sebagai konstanta yang salah saat sekolah kedua memakai instance sama.
Kode yang bisa diketik juga berguna kelak sebagai slug atau nama berkas ekspor.

Aturan ditegakkan di database karena migrasi data dan skrip operator tidak
melewati validasi DTO; kode yang tidak sah di sana akan merusak form login
tanpa ketahuan.

## Konsekuensi dan keterbatasan

- **Wali dengan anak di dua sekolah tidak bisa dilayani model ini.** `users`
  memiliki satu `school_id`, jadi satu akun hanya terikat ke satu sekolah.
  Portal wali masih backlog; bila nanti dibutuhkan, opsi yang harus dipilih
  lebih dulu: akun per sekolah (wali punya dua akun) atau tabel pemetaan
  `user_school_memberships`. Keputusan itu ditunda sampai portal wali
  dikerjakan.
- SUPER_ADMIN (lintas sekolah) juga tidak dimodelkan di Fase 1; lihat ADR 0002.
- Mengganti kode sekolah memerlukan aksi manual operator (drop trigger, ubah,
  pasang ulang) dan akan memutus kebiasaan login pengguna.
