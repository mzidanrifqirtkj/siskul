# PROJECT_SPEC: Sistem Administrasi Sekolah (PAUD/TK sampai SD, siap SMP/SMA)

> File ini adalah panduan untuk AI coding agent. Baca seluruhnya sebelum menulis kode.
> Kerjakan **satu fase per sesi** (lihat bagian "Tahapan Kerja"). Jangan melompat fase.

## 1. Konteks

Aplikasi web untuk mengelola administrasi sekolah: data siswa dan kelas, penilaian, rapor, dan dokumen berbasis template.
Pengguna awal: satu sekolah percontohan jenjang PAUD/TK, dengan rapor **deskriptif (naratif)**.
Sistem harus dirancang agar jenjang SD dan seterusnya bisa ditambah tanpa mengubah skema inti.

Tujuan ganda:
1. Dipakai sekolah setiap hari (kualitas production).
2. Menjadi portofolio backend Java untuk melamar kerja luar negeri.

## 2. Stack (tetap, jangan diganti tanpa persetujuan)

| Lapisan | Pilihan |
|---|---|
| Backend | Java 21, Spring Boot 4.2.x, Spring Web, Spring Data JPA, Spring Security (JWT), Bean Validation |
| Dokumentasi API | springdoc-openapi **3.x** (wajib 3.x untuk Boot 4; 2.x hanya untuk Boot 3) |
| Database | PostgreSQL, migrasi dengan Flyway |
| Cache/antrean | Redis (tambah saat dibutuhkan, bukan di fase awal) |
| Frontend | React + TypeScript + Vite, React Router, TanStack Query, komponen UI (shadcn/ui atau MUI) |
| Editor teks | TipTap (untuk template dokumen) |
| PDF | HTML ke PDF (OpenHTMLToPDF) |
| Test | JUnit 5, Mockito, Testcontainers (PostgreSQL); Vitest di frontend |
| Deploy | Docker Compose di VPS, GitHub Actions |

Struktur repo:

```
/backend    Spring Boot (modular monolith)
/frontend   React + TS
/docker     compose, konfigurasi
/docs       keputusan desain, ERD
```

## 3. Aturan Arsitektur dan Kode

- **Modular monolith.** Base package `id.sch.siskul`, lalu sub-package per fitur: `auth`, `tenant`, `student`, `guardian`, `teacher`, `academic`, `classroom`, `enrollment`, `learning`, `report`, `document`, `audit`. Dilarang membuat microservices.
- **Zona waktu tetap `Asia/Jakarta`.** Semua tanggal bisnis memakai ini, bukan UTC atau zona server.
- **Keputusan arsitektur dan jawaban bagian 11 dicatat di `/docs/decisions.md`** (satu entri ringkas per keputusan: tanggal, keputusan, alasan).
- **Multi-tenant lewat `school_id`.** Semua tabel bisnis punya `school_id`. Filter tenant diterapkan terpusat (Hibernate filter atau base repository), bukan di tiap query. Tulis test yang membuktikan data sekolah A tidak terbaca oleh sekolah B.
- Entity JPA tidak boleh bocor ke API. Gunakan DTO (record Java) terpisah.
- ID publik memakai **UUID**. Penghapusan data utama memakai **soft delete** (`deleted_at`).
- Semua tabel punya `created_at`, `updated_at`.
- Skema database hanya diubah lewat migrasi Flyway (`V{n}__deskripsi.sql`). Jangan memakai `ddl-auto=update`.
- Error API memakai format Problem Details (RFC 7807).
- Validasi di DTO dengan Bean Validation; aturan bisnis di service layer.
- Konfigurasi rahasia lewat environment variable. Jangan commit rahasia.
- Setiap fitur baru wajib punya test (service dan integrasi). Fase dianggap selesai bila test lulus.
- Nama tabel dan kolom `snake_case`; kode Java mengikuti konvensi standar. Komentar dan dokumen dalam Bahasa Indonesia, nama identifier dalam Bahasa Inggris.
- Jangan menambah dependency baru tanpa menyebut alasannya di deskripsi perubahan.

## 4. Peran dan Hak Akses

| Role | Akses |
|---|---|
| `SUPER_ADMIN` | Kelola sekolah (tenant) dan admin sekolah |
| `SCHOOL_ADMIN` | Semua data di sekolahnya, template, penerbitan rapor |
| `TEACHER` | Data kelas yang diampu, mengisi dan mengajukan rapor |
| `GUARDIAN` | Hanya data anaknya, melihat rapor yang sudah terbit (fase backlog) |

## 5. Model Data (PostgreSQL)

Semua tabel di bawah punya `id uuid pk`, `created_at`, `updated_at`, dan (kecuali `schools`) `school_id`.

### Sekolah dan pengguna
- `schools`: name, address, logo_url, settings (jsonb)
- `users`: email (unik per sekolah), password_hash, full_name, role, is_active

### Akademik
- `academic_years`: name, start_date, end_date, is_active
- `semesters`: academic_year_id, name, start_date, end_date, is_active
- `classes`: academic_year_id, name, education_level (`PAUD|TK|SD|SMP|SMA`), homeroom_teacher_id
- `students`: full_name, nickname, gender, birth_date, birth_place, student_number, photo_url, status
- `teachers`: user_id, full_name, employee_number, phone
- `guardians`: user_id (nullable), full_name, phone, email, occupation, address
- `student_guardians`: student_id, guardian_id, relationship (`FATHER|MOTHER|GUARDIAN`), is_primary_contact, can_pickup
- `enrollments`: student_id, class_id, academic_year_id, status (`ACTIVE|MOVED|GRADUATED|LEFT`), enrolled_at, left_at
  - Satu siswa punya satu enrollment aktif per tahun ajaran. Riwayat kelas tidak pernah ditimpa.

### Penilaian
- `learning_areas`: education_level, code, name, description, sort_order
  - PAUD/TK: aspek perkembangan (contoh: Nilai Agama dan Moral, Fisik Motorik, Bahasa, Sosial Emosional, Kognitif, Seni). SD: mata pelajaran.
- `class_learning_areas`: class_id, learning_area_id, teacher_id
- `grading_scales`: name, type (`NUMERIC|LETTER|CATEGORY`), definition (jsonb). Skala disimpan sebagai konfigurasi, tidak ditulis mati di kode.
- `assessments` dan `grades` (opsional, fase SD): `grades` punya `score` (numeric, nullable), `grade_label` (nullable), `description` (text, nullable). Untuk PAUD/TK cukup memakai `description` langsung di item rapor.

### Rapor
- `report_templates`: education_level, name, structure (jsonb: bagian dan aspek yang tampil, kop), is_default
- `report_cards`: enrollment_id, semester_id, template_id, status (`DRAFT|SUBMITTED|APPROVED|PUBLISHED`), homeroom_note, attendance_sick, attendance_permit, attendance_absent, approved_by, published_at
  - Unik per (enrollment_id, semester_id).
- `report_card_items`: report_card_id, learning_area_id, score (nullable), grade_label (nullable), description (text), sort_order, ai_generated (boolean, default false)

### Dokumen
- `document_templates`: name, category (`LETTER|INVITATION|REPORT|CERTIFICATE|OTHER`), body_html (HTML tersanitasi), placeholders (jsonb), is_active
- `generated_documents`: template_id, student_id (nullable), file_path, created_by

### Audit
- `audit_logs`: user_id, entity_type, entity_id, action (`CREATE|UPDATE|DELETE|PUBLISH`), old_value (jsonb), new_value (jsonb)
  - Wajib mencatat perubahan pada `report_card_items`, `report_cards`, dan `grades`.

## 6. Template Dokumen (MVP)

- Admin membuat dan mengedit template lewat **editor teks di web** (TipTap).
- Teks boleh berisi placeholder, contoh: `{{student.full_name}}`, `{{student.nickname}}`, `{{class.name}}`, `{{school.name}}`, `{{date}}`.
- Saat dicetak, sistem mengganti placeholder dengan data, lalu membuat PDF.
- HTML dari editor **wajib disanitasi** di backend sebelum disimpan dan sebelum dirender. Placeholder yang tidak dikenal ditolak.
- Upload file Word yang diisi otomatis **tidak termasuk MVP** (lihat Backlog).

## 7. Alur Rapor (MVP, deskriptif)

1. Admin menyiapkan tahun ajaran, semester, kelas, aspek, dan template rapor.
2. Guru membuka rapor siswa (`DRAFT`), mengisi deskripsi tiap aspek dan catatan wali kelas, lalu mengajukan (`SUBMITTED`).
3. Admin menyetujui (`APPROVED`) dan menerbitkan (`PUBLISHED`). Rapor terbit tidak boleh diubah; koreksi membuat revisi dan tercatat di audit log.
4. PDF rapor dibuat dari `report_templates` + data item. Pembuatan PDF massal dijalankan secara asinkron.

## 8. Keamanan dan Privasi

- Ini data anak. Simpan hanya data yang benar-benar perlu (jangan simpan NIK kecuali diwajibkan).
- Password di-hash (BCrypt atau Argon2). JWT berumur pendek dengan refresh token.
- Otorisasi di level service, bukan hanya di controller.
- Rate limit pada endpoint login. Log tidak boleh memuat data pribadi anak.
- Fitur AI di masa depan: data siswa harus dianonimkan sebelum dikirim ke API eksternal, dan hasilnya selalu berupa draf yang disetujui guru.

## 9. Tahapan Kerja

Kerjakan berurutan. Setiap fase berakhir dengan: test lulus, migrasi Flyway rapi, dan ringkasan perubahan.

- [ ] **Fase 0, Fondasi:** struktur repo, Docker Compose (app + PostgreSQL), Flyway baseline, Swagger, CI GitHub Actions (build + test + format), template Pull Request, `CODEOWNERS`, dan panduan branch protection (lihat bagian 13.3).
- [ ] **Fase 1, Auth dan tenant:** `schools`, `users`, login JWT, role, filter tenant, test isolasi tenant.
- [ ] **Fase 2, Data master:** tahun ajaran, semester, kelas, siswa, wali, guru (CRUD + validasi + paginasi).
- [ ] **Fase 3, Enrollment dan aspek:** enrollment, `learning_areas`, `class_learning_areas`, `grading_scales`.
- [ ] **Fase 4, Rapor deskriptif:** `report_templates`, `report_cards`, `report_card_items`, alur status, PDF, audit log.
- [ ] **Fase 5, Template dokumen:** editor TipTap, placeholder, sanitasi, generate PDF.
- [ ] **Fase 6, Frontend:** halaman login, master data, input rapor, unduh PDF (bisa berjalan paralel setelah API fase terkait selesai).
- [ ] **Fase 7, Production:** backup database terjadwal, monitoring dan logging, hardening, deploy ke VPS, dokumentasi (README berbahasa Inggris).

## 10. Backlog (belum dikerjakan)

- Upload template Word (.docx) yang terisi otomatis
- Portal orang tua (role `GUARDIAN`) dan notifikasi
- Penilaian numerik dan huruf untuk SD (`assessments`, `grades`) dan rapor berbasis nilai
- Draf deskripsi rapor otomatis dengan LLM (Spring AI), disetujui guru
- PWA atau aplikasi mobile (React Native)
- Tanya jawab dari dokumen sekolah (RAG dengan pgvector)

## 11. Keputusan Terbuka (konfirmasi dengan sekolah sebelum Fase 4)

- Format rapor resmi sekolah target dan kurikulum yang dipakai (nama aspek, kategori capaian)
- Skala penilaian dan istilah yang dipakai
- Apakah kehadiran dicatat harian atau cukup ringkasan per semester
- Siapa yang berhak menerbitkan rapor di sekolah tersebut

## 12. Cara Bekerja untuk AI Agent

1. Mulai dengan menyebut fase yang sedang dikerjakan dan rencana singkatnya.
2. Jika ada ambiguitas pada bagian "Keputusan Terbuka", **tanyakan**, jangan menebak.
3. Jangan mengubah stack atau struktur tabel tanpa persetujuan; usulkan perubahan beserta alasannya.
4. Jalankan test sebelum menyatakan fase selesai, dan laporkan hasilnya apa adanya.
5. Jaga perubahan tetap kecil dan mudah ditinjau.
6. Patuhi bagian 13 (batas lingkup dan anti-halusinasi), bagian 14 (alur PR dan review), dan bagian 15 (komentar untuk pembelajaran).

## 13. Disiplin AI Agent (anti-halusinasi)

Aturan ini mengikat setiap sesi AI. Tujuannya: AI hanya mengerjakan apa yang diminta, tidak mengarang fitur, dan tidak mengklaim sesuatu yang belum diverifikasi.

### 13.1 Batas lingkup
- **Kerjakan hanya fase yang disebut pengguna.** Jika pengguna tidak menyebut fase, tanyakan dulu; jangan menebak lalu mengerjakan fase lain.
- **Satu fase per sesi.** Jangan menyentuh tabel, package, atau endpoint di luar daftar fase tersebut.
- **Dilarang menambah fitur yang tidak ada di spec.** Tidak ada endpoint "sekalian", tidak ada kolom "untuk nanti", tidak ada abstraksi yang belum dipakai. Jika menurut AI sebuah fitur perlu ada, **usulkan di ringkasan**, jangan implementasikan.
- **Dilarang mengubah stack, skema, atau dependency** tanpa persetujuan eksplisit. Usulan perubahan = 1 paragraf alasan + dampak, lalu tunggu jawaban.
- **Jangan mengarang nama file, kelas, endpoint, atau konfigurasi.** Jika belum ada di repo, tulis sebagai rencana, bukan sebagai fakta.
- **Verifikasi sebelum klaim.** Setiap pernyataan "sudah jalan" harus disertai output perintah yang benar-benar dijalankan. Jika test tidak dijalankan, katakan "belum dijalankan".

### 13.2 Alur kerja wajib per fase
1. **Baca** `CLAUDE.md` dan file terkait sebelum menulis kode.
2. **Sebutkan rencana** singkat: file yang akan dibuat/diubah, migrasi Flyway yang akan ditambah, test yang akan ditulis.
3. **Implementasi kecil**: satu perubahan = satu tujuan. Jangan refactor file yang tidak terkait.
4. **Tulis test bersamaan** (lihat 13.4), bukan setelahnya.
5. **Jalankan** `./mvnw -q verify` (backend) dan `npm test` (frontend) bila ada.
6. **Laporkan apa adanya**: perintah yang dijalankan, hasil lulus/gagal, dan yang belum dikerjakan.

### 13.3 Branch, commit, dan pull request
- Satu fase = satu branch: `feat/fase-{n}-{ringkas}` (contoh `feat/fase-1-auth-tenant`).
- Commit kecil dan bermakna; format Conventional Commits: `feat(auth): login JWT`, `test(report): status transisi`, `chore(ci): tambah workflow`.
- Setiap fase diakhiri **Pull Request** ke `main`. PR wajib memakai template di `.github/pull_request_template.md`.
- Branch protection `main`: wajib PR, wajib 1 approval, wajib CI hijau, wajib branch up-to-date, dilarang force-push, dilarang commit langsung.
- PR harus bisa ditinjau < 400 baris diff. Jika lebih, pecah menjadi beberapa PR dalam fase yang sama.

### 13.4 Test wajib menyertai kode
- Setiap service/endpoint baru **wajib** punya test di PR yang sama. PR tanpa test untuk logika baru ditolak.
- Minimal per fitur:
  - **Unit test service** (JUnit 5 + Mockito) untuk aturan bisnis dan transisi status.
  - **Integration test** (Testcontainers PostgreSQL) untuk repository, migrasi Flyway, dan endpoint.
  - **Test isolasi tenant** untuk setiap entity baru yang punya `school_id`.
- Nama test menjelaskan perilaku: `tidak_bisa_membaca_data_sekolah_lain()`, bukan `test1()`.
- Test harus gagal jika fitur dihapus. Jangan menulis test yang hanya mengulang implementasi.
- Frontend: Vitest untuk hook/komponen yang punya logika; tidak wajib untuk komponen presentasional.

### 13.5 Larangan halusinasi teknis
- Jangan mengarang API/library yang tidak ada. Jika ragu, cek dokumentasi resmi atau kode di repo.
- Jangan menulis konfigurasi yang tidak pernah dijalankan (mis. `application.yml` berisi properti fiktif).
- Jangan mengklaim migrasi "sudah dibuat" jika file SQL tidak ada di `backend/src/main/resources/db/migration`.
- Jangan mengarang hasil test. Tempel ringkasan output nyata.

## 14. Code Review di GitHub

Tujuan: perubahan AI bisa ditinjau manusia dengan cepat dan tidak lolos begitu saja.

### 14.1 Yang wajib ada di setiap PR
- Deskripsi memakai template: fase, ringkasan perubahan, daftar migrasi, daftar test, cara verifikasi manual, dan hal yang **tidak** dikerjakan.
- Label: `fase-{n}` dan salah satu `backend`/`frontend`/`infra`.
- Screenshot/Swagger untuk endpoint baru (bila ada).
- Checklist di template dicentang hanya jika benar-benar dilakukan.

### 14.2 Yang diperiksa reviewer
1. Apakah perubahan sesuai fase dan tidak melebar?
2. Apakah ada test untuk logika baru, dan apakah test itu bermakna?
3. Apakah `school_id` terisi dan terfilter di semua query baru?
4. Apakah DTO dipakai (entity tidak bocor ke API)?
5. Apakah migrasi Flyway reversible secara operasional (tidak mengubah data lama tanpa rencana)?
6. Apakah error memakai Problem Details dan validasi ada di DTO?
7. Apakah ada rahasia, data pribadi anak, atau log yang membocorkan data?
8. Apakah komentar menjelaskan **mengapa**, bukan **apa**?

### 14.3 Otomasi review
- CI wajib: build, test, dan format check. PR merah tidak boleh di-merge.
- Gunakan GitHub Actions untuk menjalankan `./mvnw -q verify` dan `npm ci && npm test`.
- Aktifkan CodeQL (Java + TypeScript) dan Dependabot untuk dependency.
- Review AI (Copilot code review) boleh dipakai sebagai penyaring awal, **bukan** pengganti approval manusia.

## 15. Komentar untuk Pembelajaran

Kode ini juga portofolio, jadi harus mudah dipelajari pengembang lain.

- Komentar menjelaskan **mengapa** keputusan diambil, bukan mengulang kode. Contoh: `// Filter tenant dipasang di level Hibernate agar tidak ada query yang lupa memfilter.`
- Beri komentar pada bagian yang tidak jelas dari kode saja: filter tenant, transisi status rapor, sanitasi HTML, penanganan JWT, dan query yang tidak biasa.
- Setiap kelas service publik punya Javadoc singkat: tujuan, aturan bisnis yang dijaga, dan exception yang dilempar.
- Setiap migrasi Flyway diberi komentar header: tujuan migrasi dan alasan perubahan skema.
- Jangan mengomentari hal trivial (`// increment i`). Jangan meninggalkan komentar usang setelah kode berubah.
- Dokumentasi desain (ERD, keputusan arsitektur) masuk ke `/docs` dalam Bahasa Indonesia; README utama berbahasa Inggris (Fase 7).
