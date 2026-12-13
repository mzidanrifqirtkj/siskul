package id.sch.siskul;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TimeConfig {

  /**
   * Semua waktu bisnis memakai zona sekolah. Clock sebagai bean agar test bisa mengunci waktu tanpa
   * memalsukan sistem.
   */
  @Bean
  Clock clock() {
    return Clock.system(ZoneId.of("Asia/Jakarta"));
  }
}
