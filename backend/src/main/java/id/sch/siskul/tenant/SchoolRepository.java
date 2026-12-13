package id.sch.siskul.tenant;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository sekolah. Tidak bertenant, jadi tidak terkena filter {@code school_id}. */
public interface SchoolRepository extends JpaRepository<School, UUID> {

  /** Login mencari sekolah lewat kode yang diketik pengguna. */
  Optional<School> findByCode(String code);
}
