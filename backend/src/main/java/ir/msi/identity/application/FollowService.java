package ir.msi.identity.application;

import ir.msi.identity.domain.UserProfile;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Who follows whom. A follower hears about the followed person's new courses. */
@Service
@Transactional
public class FollowService {

    private final JdbcClient jdbc;
    private final ProfileService profiles;

    FollowService(JdbcClient jdbc, ProfileService profiles) {
        this.jdbc = jdbc;
        this.profiles = profiles;
    }

    /** Following twice is the same as once. */
    public void follow(UUID follower, String username) {
        UUID target = target(username);
        if (target.equals(follower)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "cannot follow yourself");
        }
        jdbc.sql("INSERT INTO identity.profile_follow (follower_account_id, followed_account_id) VALUES (?, ?) "
                + "ON CONFLICT DO NOTHING").params(follower, target).update();
    }

    public void unfollow(UUID follower, String username) {
        jdbc.sql("DELETE FROM identity.profile_follow WHERE follower_account_id = ? AND followed_account_id = ?")
                .params(follower, target(username)).update();
    }

    @Transactional(readOnly = true)
    public boolean isFollowing(UUID follower, UUID followed) {
        return jdbc.sql("SELECT count(*) FROM identity.profile_follow WHERE follower_account_id = ? AND followed_account_id = ?")
                .params(follower, followed).query(Long.class).single() > 0;
    }

    @Transactional(readOnly = true)
    public long followers(UUID followed) {
        return jdbc.sql("SELECT count(*) FROM identity.profile_follow WHERE followed_account_id = ?")
                .params(followed).query(Long.class).single();
    }

    /** Active accounts only. */
    @Transactional(readOnly = true)
    public List<UUID> followerIds(UUID followed) {
        return jdbc.sql("SELECT f.follower_account_id FROM identity.profile_follow f "
                + "JOIN identity.user_account a ON a.id = f.follower_account_id "
                + "WHERE f.followed_account_id = ? AND a.status = 'ACTIVE'").params(followed).query(UUID.class).list();
    }

    private UUID target(String username) {
        return profiles.byUsername(username).map(UserProfile::getAccountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
