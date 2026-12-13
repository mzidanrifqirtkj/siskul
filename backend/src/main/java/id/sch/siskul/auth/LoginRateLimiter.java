package id.sch.siskul.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Pembatas percobaan login di memori.
 *
 * <p>Batas ketat dipasang pada kombinasi IP + kode sekolah + email agar satu akun tidak bisa
 * ditebak. Batas pada kode sekolah saja dibuat jauh lebih longgar karena sekolah berbagi IP (lab
 * komputer, wifi kantor): batas ketat di sana akan mengunci seluruh sekolah hanya karena satu
 * pengguna salah ketik.
 *
 * <p>ponytail: hitungan per instance dan hilang saat restart. Cukup untuk satu instance; ganti ke
 * Redis saat deploy lebih dari satu instance.
 */
@Component
public class LoginRateLimiter {

  private final long strictLimit;
  private final Duration strictWindow;
  private final long schoolLimit;
  private final Duration schoolWindow;
  private final LongSupplier epochSeconds;
  private final Map<String, Counter> counters = new ConcurrentHashMap<>();

  public LoginRateLimiter(
      @Value("${siskul.auth.rate-limit.per-account}") long strictLimit,
      @Value("${siskul.auth.rate-limit.per-account-window}") Duration strictWindow,
      @Value("${siskul.auth.rate-limit.per-school}") long schoolLimit,
      @Value("${siskul.auth.rate-limit.per-school-window}") Duration schoolWindow,
      Clock clock) {
    this.strictLimit = strictLimit;
    this.strictWindow = strictWindow;
    this.schoolLimit = schoolLimit;
    this.schoolWindow = schoolWindow;
    this.epochSeconds = () -> Instant.now(clock).getEpochSecond();
  }

  /**
   * @return true bila percobaan ini masih diizinkan.
   */
  public boolean tryAcquire(String ip, String schoolCode, String email) {
    long now = epochSeconds.getAsLong();
    boolean accountAllowed =
        hit("account:" + ip + '|' + schoolCode + '|' + email, strictLimit, strictWindow, now);
    // Kedua penghitung selalu dihitung agar batas sekolah tidak terlewati hanya
    // karena batas akun lebih dulu menolak.
    boolean schoolAllowed = hit("school:" + schoolCode, schoolLimit, schoolWindow, now);
    return accountAllowed && schoolAllowed;
  }

  private boolean hit(String key, long limit, Duration window, long now) {
    Counter counter =
        counters.compute(
            key,
            (ignored, current) -> {
              if (current == null || current.windowStart <= now - window.getSeconds()) {
                return new Counter(now, 1);
              }
              return new Counter(current.windowStart, current.count + 1);
            });
    return counter.count <= limit;
  }

  /** Hapus hitungan setelah login berhasil agar pengguna sah tidak terhambat. */
  public void reset(String ip, String schoolCode, String email) {
    counters.remove("account:" + ip + '|' + schoolCode + '|' + email);
  }

  private record Counter(long windowStart, long count) {}
}
