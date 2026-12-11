# Branch Protection `main`

Panduan ini mencatat status proteksi branch `main` dan cara mengubahnya.
Sumber kebenaran tetap pengaturan GitHub, bukan dokumen ini.

## Status aktif

Diatur lewat GitHub REST API (`PUT /repos/{owner}/{repo}/branches/main/protection`):

- Wajib pull request sebelum merge.
- Wajib 1 approval.
- Review yang basi dibatalkan (`dismiss_stale_reviews`).
- Semua komentar review harus selesai (`required_conversation_resolution`).
- Admin juga terikat (`enforce_admins`).
- Force-push dilarang.
- Penghapusan branch dilarang.

## Belum aktif

- **Wajib status check CI**: belum bisa dipasang karena workflow CI belum pernah
  menghasilkan check. GitHub menolak mendaftarkan check yang belum ada.
- **Wajib branch up-to-date** (`strict`): ikut dipasang bersama status check.

## Cara mengaktifkan setelah CI pertama hijau

```bash
gh api -X PUT repos/mzidanrifqirtkj/siskul/branches/main/protection --input - <<'EOF'
{
  "required_status_checks": {
    "strict": true,
    "contexts": ["Backend (build, test, format)"]
  },
  "enforce_admins": true,
  "required_pull_request_reviews": {
    "dismiss_stale_reviews": true,
    "require_code_owner_reviews": false,
    "required_approving_review_count": 1
  },
  "restrictions": null,
  "allow_force_pushes": false,
  "allow_deletions": false,
  "required_conversation_resolution": true
}
EOF
```

Nama context harus sama persis dengan nama job di `.github/workflows/ci.yml`.

## Alur kerja wajib

1. Buat branch dari `main`: `feat/fase-{n}-{ringkas}`.
2. Commit kecil, Conventional Commits.
3. Push, buka PR memakai `.github/pull_request_template.md`, beri label.
4. Tunggu CI hijau dan 1 approval.
5. Squash merge.
