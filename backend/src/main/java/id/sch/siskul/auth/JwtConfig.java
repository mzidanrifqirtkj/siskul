package id.sch.siskul.auth;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Encoder/decoder JWT dengan HMAC-SHA256.
 *
 * <p>Dipilih HS256 karena aplikasi ini satu service dan satu kunci; RSA hanya akan menambah
 * pengelolaan pasangan kunci tanpa manfaat. Bila kelak ada service lain yang perlu memverifikasi
 * token tanpa memegang kunci rahasia, ganti bean ini dengan pasangan RSA dan biarkan kelas lain
 * tetap.
 */
@Configuration
public class JwtConfig {

  @Bean
  SecretKey jwtSecretKey(@Value("${siskul.auth.jwt.secret}") String secret) {
    // HS256 butuh kunci minimal 256 bit; konfigurasi yang terlalu pendek harus
    // gagal saat start, bukan menghasilkan token lemah secara diam-diam.
    byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
    if (bytes.length < 32) {
      throw new IllegalStateException(
          "siskul.auth.jwt.secret minimal 32 byte (256 bit); periksa environment");
    }
    return new SecretKeySpec(bytes, "HmacSHA256");
  }

  @Bean
  JwtEncoder jwtEncoder(SecretKey key) {
    return new NimbusJwtEncoder(new ImmutableSecret<>(key));
  }

  @Bean
  JwtDecoder jwtDecoder(SecretKey key) {
    return NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
  }
}
