package id.sch.siskul.auth;

import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * Menerbitkan access token JWT berumur pendek. Klaim {@code sid} berisi id sekolah dan menjadi
 * satu-satunya sumber tenant pada request berikutnya; klien tidak pernah mengirim school_id.
 */
@Service
public class AccessTokenService {

  static final String ROLE_CLAIM = "role";
  static final String SCHOOL_CLAIM = "sid";

  private final JwtEncoder encoder;
  private final Duration ttl;

  public AccessTokenService(
      JwtEncoder encoder, @Value("${siskul.auth.access-token-ttl}") Duration ttl) {
    this.encoder = encoder;
    this.ttl = ttl;
  }

  /**
   * @return token dan waktu kedaluwarsa absolut.
   */
  public IssuedToken issue(User user, Instant now) {
    Instant expiresAt = now.plus(ttl);
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer("siskul")
            .subject(user.getId().toString())
            .issuedAt(now)
            .expiresAt(expiresAt)
            .claim(SCHOOL_CLAIM, user.getSchoolId().toString())
            .claim(ROLE_CLAIM, user.getRole().name())
            .build();

    String value =
        encoder
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();
    return new IssuedToken(value, expiresAt);
  }

  public record IssuedToken(String value, Instant expiresAt) {}
}
