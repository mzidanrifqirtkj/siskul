package id.sch.siskul.tenant;

import java.util.UUID;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.stereotype.Component;

/**
 * Sumber tenant untuk Hibernate. Filter ini yang membuat setiap query bertenant otomatis dibatasi
 * ke sekolah aktif, sehingga tidak ada query yang bisa lupa memfilter {@code school_id}.
 *
 * <p>Fail-closed: bila konteks tenant belum diatur, resolver mengembalikan nilai sentinel yang
 * tidak cocok dengan sekolah mana pun, bukan nilai null. Dengan begitu query tetap terfilter dan
 * tidak pernah menjadi query lintas sekolah.
 */
@Component
public class CurrentTenantResolver implements CurrentTenantIdentifierResolver<UUID> {

  static final UUID NO_TENANT = new UUID(0L, 0L);

  @Override
  public UUID resolveCurrentTenantIdentifier() {
    return SchoolContext.get() == null ? NO_TENANT : SchoolContext.get();
  }

  @Override
  public boolean validateExistingCurrentSessions() {
    return true;
  }

  @Override
  public boolean isRoot(UUID tenantId) {
    return false;
  }
}
