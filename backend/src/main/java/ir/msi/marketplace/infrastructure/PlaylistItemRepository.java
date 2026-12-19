package ir.msi.marketplace.infrastructure;

import ir.msi.marketplace.domain.PlaylistItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlaylistItemRepository extends JpaRepository<PlaylistItem, UUID> {

    List<PlaylistItem> findByPlaylistIdOrderByPosition(UUID playlistId);

    void deleteAllByCourseId(UUID courseId);
}
