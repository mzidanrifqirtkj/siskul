package id.sch.siskul.auth;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository refresh token; dicari berdasarkan hash, sengaja tanpa filter tenant. */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, java.util.UUID> {

  Optional<RefreshToken> findByTokenHash(String tokenHash);
}
