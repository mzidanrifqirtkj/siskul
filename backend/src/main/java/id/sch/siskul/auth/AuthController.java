package id.sch.siskul.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint auth. Controller hanya memetakan HTTP ke {@link AuthService} dan tidak memuat aturan
 * bisnis.
 *
 * <p>Pesan kegagalan login selalu sama dan dikirim sebagai Problem Details (RFC 9457), sesuai spec
 * bagian 3.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final AuthService authService;
  private final LoginRateLimiter rateLimiter;

  public AuthController(AuthService authService, LoginRateLimiter rateLimiter) {
    this.authService = authService;
    this.rateLimiter = rateLimiter;
  }

  @PostMapping("/login")
  public ResponseEntity<?> login(
      @Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
    String ip = httpRequest.getRemoteAddr();
    if (!rateLimiter.tryAcquire(ip, request.schoolCode(), request.email())) {
      return ResponseEntity.status(429)
          .header("Retry-After", "900")
          .body(problem(429, "Terlalu banyak percobaan login", "Coba lagi nanti."));
    }

    AuthService.AuthResult result =
        authService.login(request.schoolCode(), request.email(), request.password());
    rateLimiter.reset(ip, request.schoolCode(), request.email());
    return ResponseEntity.ok(TokenResponse.from(result));
  }

  @PostMapping("/refresh")
  public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshRequest request) {
    return ResponseEntity.ok(TokenResponse.from(authService.refresh(request.refreshToken())));
  }

  @PostMapping("/logout")
  public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
    authService.logout(request.refreshToken());
    return ResponseEntity.noContent().build();
  }

  /** Semua penyebab login gagal dipetakan ke satu jawaban 401 yang sama. */
  @ExceptionHandler(AuthService.InvalidCredentialsException.class)
  public ResponseEntity<ProblemDetail> invalidCredentials() {
    return ResponseEntity.status(401)
        .body(problem(401, "Tidak terautentikasi", "Email atau password salah"));
  }

  private static ProblemDetail problem(int status, String title, String detail) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(status), detail);
    problem.setTitle(title);
    problem.setType(URI.create("about:blank"));
    return problem;
  }

  public record LoginRequest(
      @NotBlank
          @Pattern(regexp = "^[a-z0-9]([a-z0-9-]{1,62})[a-z0-9]$", message = "format kode sekolah")
          String schoolCode,
      @NotBlank @Email @Size(max = 320) String email,
      @NotBlank @Size(min = 8, max = 128) String password) {}

  public record RefreshRequest(@NotBlank String refreshToken) {}

  public record TokenResponse(
      String accessToken, String tokenType, String refreshToken, java.time.Instant expiresAt) {
    static TokenResponse from(AuthService.AuthResult result) {
      return new TokenResponse(
          result.accessToken().value(),
          "Bearer",
          result.refreshToken(),
          result.accessToken().expiresAt());
    }
  }
}
