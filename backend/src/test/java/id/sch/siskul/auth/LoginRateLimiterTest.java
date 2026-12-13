package id.sch.siskul.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginRateLimiterTest {

  private static final class MutableClock extends Clock {
    private Instant now = Instant.parse("2026-01-01T00:00:00Z");

    void advance(Duration duration) {
      now = now.plus(duration);
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }

  private static LoginRateLimiter limiter(MutableClock clock) {
    return new LoginRateLimiter(5, Duration.ofMinutes(15), 300, Duration.ofMinutes(15), clock);
  }

  @Test
  void akun_yang_sama_dibatasi_setelah_lima_kegagalan() {
    MutableClock clock = new MutableClock();
    LoginRateLimiter limiter = limiter(clock);

    for (int attempt = 0; attempt < 5; attempt++) {
      assertThat(limiter.tryAcquire("10.0.0.1", "sekolah", "guru@a.local")).isTrue();
    }
    assertThat(limiter.tryAcquire("10.0.0.1", "sekolah", "guru@a.local")).isFalse();
  }

  @Test
  void akun_lain_di_sekolah_yang_sama_tidak_ikut_terkunci() {
    MutableClock clock = new MutableClock();
    LoginRateLimiter limiter = limiter(clock);

    for (int attempt = 0; attempt < 6; attempt++) {
      limiter.tryAcquire("10.0.0.1", "sekolah", "guru@a.local");
    }

    assertThat(limiter.tryAcquire("10.0.0.1", "sekolah", "guru@b.local")).isTrue();
  }

  @Test
  void batas_sekolah_jauh_lebih_longgar_daripada_batas_akun() {
    MutableClock clock = new MutableClock();
    LoginRateLimiter limiter = limiter(clock);

    // 30 akun berbeda dari IP yang sama tidak boleh mengunci sekolah.
    for (int user = 0; user < 30; user++) {
      assertThat(limiter.tryAcquire("10.0.0.1", "sekolah", "guru" + user + "@a.local")).isTrue();
    }
  }

  @Test
  void reset_setelah_login_berhasil_membuka_kunci() {
    MutableClock clock = new MutableClock();
    LoginRateLimiter limiter = limiter(clock);

    for (int attempt = 0; attempt < 5; attempt++) {
      limiter.tryAcquire("10.0.0.1", "sekolah", "guru@a.local");
    }
    limiter.reset("10.0.0.1", "sekolah", "guru@a.local");

    assertThat(limiter.tryAcquire("10.0.0.1", "sekolah", "guru@a.local")).isTrue();
  }

  @Test
  void jendela_waktu_terbuka_lagi_setelah_lima_belas_menit() {
    MutableClock clock = new MutableClock();
    LoginRateLimiter limiter = limiter(clock);

    for (int attempt = 0; attempt < 5; attempt++) {
      limiter.tryAcquire("10.0.0.1", "sekolah", "guru@a.local");
    }
    assertThat(limiter.tryAcquire("10.0.0.1", "sekolah", "guru@a.local")).isFalse();

    clock.advance(Duration.ofMinutes(16));
    assertThat(limiter.tryAcquire("10.0.0.1", "sekolah", "guru@a.local")).isTrue();
  }
}
