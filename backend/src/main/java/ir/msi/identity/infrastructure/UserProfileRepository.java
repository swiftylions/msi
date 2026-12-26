package ir.msi.identity.infrastructure;

import ir.msi.identity.domain.UserProfile;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {

    Optional<UserProfile> findByUsername(String username);

    List<UserProfile> findAllByAccountIdIn(Collection<UUID> accountIds);
}
