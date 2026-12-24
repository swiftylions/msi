package ir.msi.marketplace.infrastructure;

import ir.msi.marketplace.domain.PlaylistItem;
import ir.msi.marketplace.domain.Playlist;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PlaylistItemRepository extends JpaRepository<PlaylistItem, UUID> {

    List<PlaylistItem> findByPlaylistIdOrderByPosition(UUID playlistId);

    void deleteAllByCourseId(UUID courseId);

    /** Rows of course id and how many playlists of this kind hold it. */
    @Query("""
            select i.courseId, count(i) from PlaylistItem i
            where i.courseId in :courseIds
              and i.playlistId in (select p.id from Playlist p where p.kind = :kind)
            group by i.courseId""")
    List<Object[]> countByKind(Collection<UUID> courseIds, Playlist.Kind kind);
}
