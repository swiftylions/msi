package ir.msi.marketplace.infrastructure;

import ir.msi.marketplace.domain.PriceSetting;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceSettingRepository extends JpaRepository<PriceSetting, UUID> {

    /** Version 7 ids grow with time, which settles two rows of the same instant. */
    Optional<PriceSetting> findFirstByOrderByChangedAtDescIdDesc();
}
