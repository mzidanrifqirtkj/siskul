package id.sch.siskul;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import id.sch.siskul.auth.Role;
import id.sch.siskul.auth.User;
import id.sch.siskul.auth.UserRepository;
import id.sch.siskul.tenant.School;
import id.sch.siskul.tenant.SchoolContext;
import id.sch.siskul.tenant.SchoolRepository;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFlowTest {

  @Autowired private MockMvc mvc;
  @Autowired private ObjectMapper json;
  @Autowired private SchoolRepository schools;
  @Autowired private UserRepository users;
  @Autowired private PasswordEncoder passwordEncoder;

  private String schoolCode;
  private String email;
  private static final String PASSWORD = "rahasia-uji-123";

  @BeforeEach
  void siapkanSekolahDanGuru() {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    schoolCode = "uji-" + suffix;
    email = "guru01-" + suffix + "@uji.local";

    School school = schools.save(School.forBootstrap(UUID.randomUUID(), schoolCode, "Sekolah Uji"));
    SchoolContext.set(school.getId());
    try {
      users.save(
          new User(
              UUID.randomUUID(),
              school.getId(),
              email,
              passwordEncoder.encode(PASSWORD),
              "Guru Uji",
              Role.TEACHER));
    } finally {
      SchoolContext.unset();
    }
  }

  @AfterEach
  void bersihkanKonteks() {
    SchoolContext.unset();
  }

  @Test
  void login_berhasil_mengembalikan_access_dan_refresh_token() throws Exception {
    String body = loginBody(schoolCode, email, PASSWORD);

    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty())
        .andExpect(jsonPath("$.refreshToken").isNotEmpty())
        .andExpect(jsonPath("$.tokenType").value("Bearer"));
  }

  @Test
  void password_salah_ditolak_tanpa_membocorkan_penyebab() throws Exception {
    String body = loginBody(schoolCode, email, "password-salah");

    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.detail").value("Email atau password salah"));
  }

  @Test
  void sekolah_tidak_dikenal_ditolak_dengan_pesan_yang_sama() throws Exception {
    String body = loginBody("sekolah-tidak-ada", email, PASSWORD);

    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.detail").value("Email atau password salah"));
  }

  @Test
  void email_sekolah_lain_ditolak_di_sekolah_ini() throws Exception {
    // Sekolah kedua dengan email yang sama; login ke sekolah pertama harus gagal.
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    School lain =
        schools.save(School.forBootstrap(UUID.randomUUID(), "lain-" + suffix, "Sekolah Lain"));
    SchoolContext.set(lain.getId());
    try {
      users.save(
          new User(
              UUID.randomUUID(),
              lain.getId(),
              "lain01-" + suffix + "@uji.local",
              passwordEncoder.encode(PASSWORD),
              "Guru Lain",
              Role.TEACHER));
    } finally {
      SchoolContext.unset();
    }

    String body = loginBody(schoolCode, "lain01-" + suffix + "@uji.local", PASSWORD);

    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void refresh_merotasi_token_dan_token_lama_tidak_bisa_dipakai_lagi() throws Exception {
    String loginBody = loginBody(schoolCode, email, PASSWORD);
    JsonNode login =
        json.readTree(
            mvc.perform(
                    post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
    String refreshToken = login.get("refreshToken").asText();

    JsonNode refreshed =
        json.readTree(
            mvc.perform(
                    post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            json.writeValueAsString(
                                java.util.Map.of("refreshToken", refreshToken))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString());
    assertThat(refreshed.get("refreshToken").asText()).isNotEqualTo(refreshToken);

    // Token lama sudah dicabut oleh rotasi.
    mvc.perform(
            post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("refreshToken", refreshToken))))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void logout_mencabut_refresh_token() throws Exception {
    String loginBody = loginBody(schoolCode, email, PASSWORD);
    JsonNode login =
        json.readTree(
            mvc.perform(
                    post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andReturn()
                .getResponse()
                .getContentAsString());
    String refreshToken = login.get("refreshToken").asText();

    mvc.perform(
            post("/api/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("refreshToken", refreshToken))))
        .andExpect(status().isNoContent());

    mvc.perform(
            post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("refreshToken", refreshToken))))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void endpoint_terlindungi_menolak_request_tanpa_token() throws Exception {
    mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                "/api/students"))
        .andExpect(status().isUnauthorized());
  }

  private static String loginBody(String schoolCode, String email, String password) {
    return """
    {"schoolCode":"%s","email":"%s","password":"%s"}
    """
        .formatted(schoolCode, email, password);
  }
}
