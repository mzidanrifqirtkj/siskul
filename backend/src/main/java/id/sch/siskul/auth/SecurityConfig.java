package id.sch.siskul.auth;

import id.sch.siskul.tenant.SchoolContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Konfigurasi keamanan HTTP.
 *
 * <p>Semua route kecuali login/refresh wajib token. Tenant diambil dari klaim JWT oleh {@link
 * CurrentTenantFilter}, yang dipasang tepat setelah verifikasi bearer token; filter di luar rantai
 * itu berjalan sebelum autentikasi dan tidak bisa dipercaya.
 */
@Configuration
public class SecurityConfig {

  @Bean
  PasswordEncoder passwordEncoder() {
    // BCrypt: parameter biaya default Spring Security, cukup untuk login per
    // sekolah dan tidak memerlukan dependency hashing tambahan.
    return new BCryptPasswordEncoder();
  }

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http.csrf(csrf -> csrf.disable())
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth ->
            auth.requestMatchers(
                    "/api/auth/login",
                    "/api/auth/refresh",
                    "/api/auth/logout",
                    "/v3/api-docs/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html")
                .permitAll()
                .anyRequest()
                .authenticated())
        .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> {}))
        .addFilterAfter(new CurrentTenantFilter(), BearerTokenAuthenticationFilter.class);
    return http.build();
  }

  /**
   * Membersihkan tenant thread-local pada setiap request baru. Tanpa ini, thread pool Tomcat dapat
   * mewariskan tenant dari request sebelumnya bila filter sebelumnya gagal di tengah jalan.
   */
  @Bean
  org.springframework.web.filter.OncePerRequestFilter tenantCleanupFilter() {
    return new org.springframework.web.filter.OncePerRequestFilter() {
      @Override
      protected void doFilterInternal(
          jakarta.servlet.http.HttpServletRequest request,
          jakarta.servlet.http.HttpServletResponse response,
          jakarta.servlet.FilterChain filterChain)
          throws java.io.IOException, jakarta.servlet.ServletException {
        SchoolContext.unset();
        filterChain.doFilter(request, response);
      }
    };
  }
}
