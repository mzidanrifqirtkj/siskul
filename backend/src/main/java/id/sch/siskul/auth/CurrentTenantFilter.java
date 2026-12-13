package id.sch.siskul.auth;

import id.sch.siskul.tenant.SchoolContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Mengisi {@link SchoolContext} dari klaim {@code sid} pada token yang sudah diverifikasi Spring
 * Security.
 *
 * <p>Bukan bean: kelas ini dipasang manual di dalam SecurityFilterChain, tepat setelah {@code
 * BearerTokenAuthenticationFilter}. Filter servlet biasa akan berjalan sebelum autentikasi,
 * sehingga principal belum tersedia dan klaim belum bisa dipercaya.
 */
public class CurrentTenantFilter extends OncePerRequestFilter {

  static final String SCHOOL_CLAIM = "sid";

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    try {
      var authentication = SecurityContextHolder.getContext().getAuthentication();
      if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
        String claim = jwt.getClaimAsString(SCHOOL_CLAIM);
        try {
          SchoolContext.set(UUID.fromString(claim));
        } catch (RuntimeException invalidClaim) {
          // Token bertanda tangan sah tetapi klaim sekolahnya rusak: tolak, bukan
          // diteruskan sebagai request tanpa tenant.
          response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
          return;
        }
      }
      chain.doFilter(request, response);
    } finally {
      SchoolContext.unset();
    }
  }
}
