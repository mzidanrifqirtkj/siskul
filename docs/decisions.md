# Catatan Keputusan

Satu entri per keputusan. Format: tanggal, keputusan, alasan. Keputusan yang
mengubah stack atau skema wajib disetujui pemilik repo sebelum dicatat di sini.

---

## 2026-12-11 — Pola arsitektur: Spring MVC + layered per fitur

**Keputusan.** Web memakai Spring MVC (`@RestController`). Struktur kode layered
per fitur: `Controller -> Service -> Repository`, dengan entity JPA dan DTO
berada di package fitur yang sama. Antar-fitur hanya boleh saling memanggil
service publik, tidak pernah repository. Entity JPA tidak pernah muncul di
controller.

**Alasan.** Spec sudah mengunci package per fitur. Tidak ada infrastruktur yang
direncanakan akan ditukar (PostgreSQL, PDF, dan auth tetap). Hexagonal atau
clean architecture akan menambah interface dengan satu implementasi dan
beberapa file per fitur tanpa manfaat yang sepadan. Bila suatu saat ada
integrasi luar yang wajib bisa diganti (provider LLM di backlog, storage),
hanya fitur itu yang dibungkus interface, bukan seluruh aplikasi.

## 2026-12-11 — Sekolah percontohan

**Keputusan.** Sekolah percontohan bernama `tk-pgri-muntilan`, jenjang TK/PAUD.

## 2026-12-11 — Branch protection `main`

**Keputusan.** `main` diproteksi: wajib pull request, wajib 1 approval, admin
juga terikat, force-push dan penghapusan branch dilarang, komentar review wajib
selesai sebelum merge. Status check wajib menyusul setelah workflow CI pertama
berjalan dan menghasilkan check.

**Alasan.** Spec bagian 13.3 dan 14.3. Proteksi dipasang sebelum kode backend
pertama agar tidak ada commit langsung yang lolos.
