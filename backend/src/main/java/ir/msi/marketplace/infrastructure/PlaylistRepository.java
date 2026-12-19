package ir.msi.marketplace.infrastructure;

import ir.msi.marketplace.domain.Playlist;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlaylistRepository extends JpaRepository<Playlist, UUID> {

    List<Playlist> findByAccountIdOrderByCreatedAt(UUID accountId);

    Optional<Playlist> findByAccountIdAndKind(UUID accountId, Playlist.Kind kind);

    long countByAccountIdAndKind(UUID accountId, Playlist.Kind kind);
}
