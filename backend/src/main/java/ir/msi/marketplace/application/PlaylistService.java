package ir.msi.marketplace.application;

import ir.msi.education.application.CourseService;
import ir.msi.education.domain.Course;
import ir.msi.identity.application.ProfileService;
import ir.msi.identity.domain.UserProfile;
import ir.msi.marketplace.application.CatalogService.PublicCourse;
import ir.msi.marketplace.domain.Playlist;
import ir.msi.marketplace.domain.Playlist.Kind;
import ir.msi.marketplace.domain.Playlist.Visibility;
import ir.msi.marketplace.domain.PlaylistItem;
import ir.msi.marketplace.infrastructure.PlaylistItemRepository;
import ir.msi.marketplace.infrastructure.PlaylistRepository;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Owner methods take the account from the session, so nobody reaches another's list through them. */
@Service
@Transactional
public class PlaylistService {

    public record BuiltIn(Kind kind, Visibility visibility) {
    }

    public record Summary(UUID id, String title, Visibility visibility, int courses) {
    }

    public record Mine(List<BuiltIn> builtIn, List<Summary> custom) {
    }

    /** @param id null for a built-in list */
    public record Detail(UUID id, Kind kind, String title, Visibility visibility, List<PublicCourse> courses) {
    }

    public record Owner(String username, String displayName) {
    }

    public record Shared(Detail playlist, Owner owner) {
    }

    public record Containing(boolean favorite, List<UUID> playlistIds) {
    }

    private final PlaylistRepository playlists;
    private final PlaylistItemRepository items;
    private final CatalogService catalog;
    private final CourseService courses;
    private final ProfileService profiles;
    private final PurchasedCoursesPort purchased;
    private final int maxPlaylists;
    private final int maxCourses;

    PlaylistService(PlaylistRepository playlists, PlaylistItemRepository items, CatalogService catalog,
            CourseService courses, ProfileService profiles, PurchasedCoursesPort purchased,
            @Value("${msi.playlists.max-per-user:50}") int maxPlaylists,
            @Value("${msi.playlists.max-courses:200}") int maxCourses) {
        this.playlists = playlists;
        this.items = items;
        this.catalog = catalog;
        this.courses = courses;
        this.profiles = profiles;
        this.purchased = purchased;
        this.maxPlaylists = maxPlaylists;
        this.maxCourses = maxCourses;
    }

    @Transactional(readOnly = true)
    public Mine mine(UUID accountId) {
        List<Playlist> stored = playlists.findByAccountIdOrderByCreatedAt(accountId);
        List<BuiltIn> builtIn = Stream.of(Kind.FAVORITES, Kind.PURCHASED, Kind.UPLOADED)
                .map(kind -> new BuiltIn(kind, stored.stream()
                        .filter(p -> p.getKind() == kind)
                        .map(Playlist::getVisibility)
                        .findFirst()
                        .orElse(kind.defaultVisibility())))
                .toList();
        List<Summary> custom = stored.stream()
                .filter(p -> p.getKind() == Kind.CUSTOM)
                .map(p -> new Summary(p.getId(), p.getTitle(), p.getVisibility(),
                        items.findByPlaylistIdOrderByPosition(p.getId()).size()))
                .toList();
        return new Mine(builtIn, custom);
    }

    public void showBuiltIn(UUID accountId, Kind kind, Visibility visibility) {
        if (kind == Kind.CUSTOM) {
            throw notFound();
        }
        builtIn(accountId, kind).show(visibility);
    }

    public UUID create(UUID accountId, String title, Visibility visibility) {
        if (playlists.countByAccountIdAndKind(accountId, Kind.CUSTOM) >= maxPlaylists) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "too many playlists");
        }
        return playlists.save(Playlist.custom(accountId, title, visibility)).getId();
    }

    public void update(UUID accountId, UUID playlistId, String title, Visibility visibility) {
        Playlist playlist = custom(accountId, playlistId);
        playlist.rename(title);
        playlist.show(visibility);
    }

    public void delete(UUID accountId, UUID playlistId) {
        playlists.delete(custom(accountId, playlistId));
    }

    @Transactional(readOnly = true)
    public Detail own(UUID accountId, UUID playlistId) {
        Playlist playlist = custom(accountId, playlistId);
        return detail(playlist);
    }

    @Transactional(readOnly = true)
    public Detail favorites(UUID accountId) {
        return playlists.findByAccountIdAndKind(accountId, Kind.FAVORITES)
                .map(this::detail)
                .orElseGet(() -> new Detail(null, Kind.FAVORITES, null, Visibility.PRIVATE, List.of()));
    }

    /** Just the ids, so a list of cards can show which hearts are filled with one request. */
    @Transactional(readOnly = true)
    public List<UUID> favoriteIds(UUID accountId) {
        return playlists.findByAccountIdAndKind(accountId, Kind.FAVORITES)
                .map(p -> items.findByPlaylistIdOrderByPosition(p.getId()).stream().map(PlaylistItem::getCourseId).toList())
                .orElse(List.of());
    }

    public void add(UUID accountId, UUID playlistId, UUID courseId) {
        add(custom(accountId, playlistId), courseId);
    }

    public void addFavorite(UUID accountId, UUID courseId) {
        add(builtIn(accountId, Kind.FAVORITES), courseId);
    }

    public void remove(UUID accountId, UUID playlistId, UUID courseId) {
        remove(custom(accountId, playlistId), courseId);
    }

    public void removeFavorite(UUID accountId, UUID courseId) {
        playlists.findByAccountIdAndKind(accountId, Kind.FAVORITES).ifPresent(p -> remove(p, courseId));
    }

    /** Puts the named courses first, in that order; courses not named keep their order after them. */
    public void reorder(UUID accountId, UUID playlistId, List<UUID> courseIds) {
        List<PlaylistItem> found = items.findByPlaylistIdOrderByPosition(custom(accountId, playlistId).getId());
        for (PlaylistItem item : found) {
            int at = courseIds.indexOf(item.getCourseId());
            item.moveTo(at >= 0 ? at : courseIds.size() + item.getPosition());
        }
    }

    @Transactional(readOnly = true)
    public Containing containing(UUID accountId, UUID courseId) {
        List<Playlist> with = playlists.findByAccountIdOrderByCreatedAt(accountId).stream()
                .filter(p -> items.findByPlaylistIdOrderByPosition(p.getId()).stream()
                        .anyMatch(i -> i.getCourseId().equals(courseId)))
                .toList();
        return new Containing(with.stream().anyMatch(p -> p.getKind() == Kind.FAVORITES),
                with.stream().filter(p -> p.getKind() == Kind.CUSTOM).map(Playlist::getId).toList());
    }

    /** A public list of an active account, as anyone sees it. */
    @Transactional(readOnly = true)
    public Shared shared(UUID playlistId) {
        Playlist playlist = playlists.findById(playlistId)
                .filter(p -> p.getKind() == Kind.CUSTOM && p.getVisibility() == Visibility.PUBLIC)
                .orElseThrow(PlaylistService::notFound);
        UserProfile owner = profiles.byAccountIds(List.of(playlist.getAccountId())).stream()
                .findFirst()
                .orElseThrow(PlaylistService::notFound);
        return new Shared(detail(playlist), new Owner(owner.getUsername(), owner.getDisplayName()));
    }

    /** What a profile page shows: the built-in lists left public, then the public custom ones. */
    @Transactional(readOnly = true)
    public List<Detail> onProfile(String username) {
        UUID accountId = profiles.byUsername(username).orElseThrow(PlaylistService::notFound).getAccountId();
        Mine mine = mine(accountId);
        Stream<Detail> builtIn = mine.builtIn().stream()
                .filter(b -> b.visibility() == Visibility.PUBLIC)
                .map(b -> new Detail(null, b.kind(), null, b.visibility(),
                        catalog.publicCourses(courseIds(accountId, b.kind()))))
                .filter(d -> !d.courses().isEmpty());
        Stream<Detail> custom = mine.custom().stream()
                .filter(s -> s.visibility() == Visibility.PUBLIC)
                .map(s -> own(accountId, s.id()));
        return Stream.concat(builtIn, custom).toList();
    }

    private List<UUID> courseIds(UUID accountId, Kind kind) {
        return switch (kind) {
            case PURCHASED -> purchased.courseIdsOf(accountId);
            case UPLOADED -> courses.ownedBy(accountId).stream().map(Course::getId).toList();
            case FAVORITES, CUSTOM -> playlists.findByAccountIdAndKind(accountId, kind)
                    .map(p -> itemCourseIds(p.getId()))
                    .orElse(List.of());
        };
    }

    private List<UUID> itemCourseIds(UUID playlistId) {
        return items.findByPlaylistIdOrderByPosition(playlistId).stream().map(PlaylistItem::getCourseId).toList();
    }

    /** Courses that are not public right now stay on the list but are not shown. */
    private Detail detail(Playlist playlist) {
        return new Detail(playlist.getKind() == Kind.CUSTOM ? playlist.getId() : null, playlist.getKind(),
                playlist.getTitle(), playlist.getVisibility(), catalog.publicCourses(itemCourseIds(playlist.getId())));
    }

    private void add(Playlist playlist, UUID courseId) {
        if (catalog.publicCourses(List.of(courseId)).isEmpty()) {
            throw notFound();
        }
        List<PlaylistItem> found = items.findByPlaylistIdOrderByPosition(playlist.getId());
        if (found.stream().anyMatch(i -> i.getCourseId().equals(courseId))) {
            return;
        }
        if (found.size() >= maxCourses) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "playlist is full");
        }
        items.save(new PlaylistItem(playlist.getId(), courseId,
                found.isEmpty() ? 0 : found.getLast().getPosition() + 1));
    }

    private void remove(Playlist playlist, UUID courseId) {
        items.findByPlaylistIdOrderByPosition(playlist.getId()).stream()
                .filter(i -> i.getCourseId().equals(courseId))
                .forEach(items::delete);
    }

    private Playlist builtIn(UUID accountId, Kind kind) {
        return playlists.findByAccountIdAndKind(accountId, kind)
                .orElseGet(() -> playlists.save(Playlist.builtIn(accountId, kind)));
    }

    private Playlist custom(UUID accountId, UUID playlistId) {
        return playlists.findById(playlistId)
                .filter(p -> p.getKind() == Kind.CUSTOM && p.getAccountId().equals(accountId))
                .orElseThrow(PlaylistService::notFound);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
