package id.sch.siskul.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint login. Controller hanya memetakan HTTP ke {@link AuthService} dan tidak memuat aturan
 * bisnis.
 *
 * <p>Pesan kegagalan login selalu sama dan dikirim sebagai Problem Details (RFC 9457), sesuai spec
 * bagian 3.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @PostMapping("/login")
  public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
    AuthService.AuthResult result =
        authService.login(request.schoolCode(), request.email(), request.password());
    return ResponseEntity.ok(TokenResponse.from(result));
  }

  /** Semua penyebab login gagal dipetakan ke satu jawaban 401 yang sama. */
  @ExceptionHandler(AuthService.InvalidCredentialsException.class)
  public ResponseEntity<ProblemDetail> invalidCredentials() {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Email atau password salah");
    problem.setTitle("Tidak terautentikasi");
    problem.setType(URI.create("about:blank"));
    return ResponseEntity.status(401).body(problem);
  }

  public record LoginRequest(
      @NotBlank
          @Pattern(regexp = "^[a-z0-9]([a-z0-9-]{1,62})[a-z0-9]$", message = "format kode sekolah")
          String schoolCode,
      @NotBlank @Email @Size(max = 320) String email,
      @NotBlank @Size(min = 8, max = 128) String password) {}

  public record TokenResponse(
      String accessToken, String tokenType, String fullName, String role, Instant expiresAt) {
    static TokenResponse from(AuthService.AuthResult result) {
      return new TokenResponse(
          result.accessToken().value(),
          "Bearer",
          result.user().getFullName(),
          result.user().getRole().name(),
          result.accessToken().expiresAt());
    }
  }
}
