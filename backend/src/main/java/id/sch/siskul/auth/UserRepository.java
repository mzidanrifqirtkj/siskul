package id.sch.siskul.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository pengguna. Query otomatis dibatasi tenant Hibernate, jadi tidak ada jalur untuk membaca
 * pengguna sekolah lain lewat repository ini.
 */
public interface UserRepository extends JpaRepository<User, UUID> {

  Optional<User> findByEmailAndDeletedAtIsNull(String email);
}
