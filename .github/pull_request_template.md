## Fase

<!-- Isi nomor fase dan nama singkatnya, contoh: Fase 1 — Auth dan tenant -->

Fase:

## Ringkasan perubahan

<!-- 3-6 baris. Apa yang berubah dan mengapa. -->

## Migrasi Flyway

<!-- Daftar file migrasi baru/berubah, atau "tidak ada" -->

- [ ] Tidak ada migrasi
- File:

## Test

<!-- Daftar test yang ditambahkan dan perintah untuk menjalankannya -->

- [ ] Unit test service
- [ ] Integration test (Testcontainers)
- [ ] Test isolasi tenant
- [ ] Test frontend (Vitest)

Perintah:

## Cara verifikasi manual

<!-- Langkah singkat agar reviewer bisa membuktikan perubahan bekerja -->

1.

## Tidak dikerjakan

<!-- Hal yang sengaja dilewati agar reviewer tidak mengira lupa -->

-

## Checklist

- [ ] Perubahan hanya menyentuh lingkup fase ini
- [ ] Tidak ada fitur, kolom, atau endpoint di luar spec
- [ ] Tidak ada dependency baru (atau alasannya dijelaskan di atas)
- [ ] Entity tidak bocor ke API (memakai DTO)
- [ ] `school_id` terisi dan terfilter di semua query baru
- [ ] Error memakai Problem Details, validasi ada di DTO
- [ ] Tidak ada rahasia atau data pribadi anak di kode/log
- [ ] Komentar menjelaskan "mengapa" pada bagian yang tidak jelas
- [ ] CI hijau
