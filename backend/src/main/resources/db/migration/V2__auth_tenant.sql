-- V2: sekolah, pengguna, dan refresh token (Fase 1).
--
-- Alasan: login JWT butuh identitas sekolah dan akun. Tabel bisnis lain
-- (siswa, kelas, rapor) sengaja belum dibuat agar tidak ada skema spekulatif.

create table schools (
    id         uuid primary key default gen_random_uuid(),
    code       varchar(64) not null,
    name       text        not null,
    address    text,
    logo_url   text,
    settings   jsonb       not null default '{}'::jsonb,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    -- Kode sekolah dipakai di form login, jadi dibatasi ke karakter yang bisa
    -- diketik tanpa salah: huruf kecil, angka, tanda hubung di tengah saja.
    constraint schools_code_lower check (code = lower(code)),
    constraint schools_code_format check (code ~ '^[a-z0-9]([a-z0-9-]{1,62})[a-z0-9]$'),
    constraint schools_code_reserved check (code not in (
        'admin', 'api', 'app', 'auth', 'login', 'mail', 'root',
        'siskul', 'support', 'system', 'www'
    ))
);

create unique index schools_code_unique on schools (lower(code));

-- Kode sekolah menjadi alamat login pengguna. Bila boleh berubah, tautan dan
-- kebiasaan pengguna bisa menunjuk sekolah yang salah. Perubahan kode harus
-- dilakukan manual oleh operator dengan sadar (drop trigger, ubah, pasang lagi).
create function schools_code_immutable() returns trigger language plpgsql as $$
begin
    if new.code is distinct from old.code then
        raise exception 'schools.code tidak boleh diubah setelah dibuat';
    end if;
    return new;
end;
$$;

create trigger schools_code_immutable
    before update of code on schools
    for each row execute function schools_code_immutable();

create table users (
    id            uuid primary key default gen_random_uuid(),
    school_id     uuid        not null references schools (id),
    email         varchar(320) not null,
    password_hash text        not null,
    full_name     text        not null,
    role          varchar(32) not null,
    is_active     boolean     not null default true,
    deleted_at    timestamptz,
    created_at    timestamptz not null default now(),
    updated_at    timestamptz not null default now(),
    constraint users_role_valid check (role in ('SCHOOL_ADMIN', 'TEACHER')),
    constraint users_email_lower check (email = lower(email))
);

-- Unik per sekolah, bukan global: dua sekolah boleh punya alamat email sama.
-- Partial index agar email bisa dipakai ulang setelah akun dihapus lunak.
create unique index users_school_email_unique
    on users (school_id, lower(email)) where deleted_at is null;

create index users_school_id_idx on users (school_id);

-- Refresh token sengaja TANPA pemfilteran tenant Hibernate: token dicari
-- berdasarkan hash sebelum identitas pengguna diketahui, sehingga filter
-- school_id otomatis akan membuat token tidak pernah ditemukan.
-- school_id tetap dicatat untuk revoke per sekolah dan audit.
create table refresh_tokens (
    id         uuid primary key default gen_random_uuid(),
    school_id  uuid        not null references schools (id),
    user_id    uuid        not null references users (id),
    token_hash text        not null unique,
    expires_at timestamptz not null,
    revoked_at timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index refresh_tokens_user_idx on refresh_tokens (user_id);
create index refresh_tokens_expires_idx on refresh_tokens (expires_at);
