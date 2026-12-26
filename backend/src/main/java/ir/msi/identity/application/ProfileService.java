package ir.msi.identity.application;

import ir.msi.identity.domain.AccountStatus;
import ir.msi.identity.domain.LinkKind;
import ir.msi.identity.domain.UserProfile;
import ir.msi.identity.infrastructure.UserAccountRepository;
import ir.msi.identity.infrastructure.UserProfileRepository;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {

    public enum SaveResult {
        SAVED,
        USERNAME_TAKEN,
        USERNAME_LOCKED
    }

    private final UserAccountRepository accounts;
    private final UserProfileRepository profiles;

    ProfileService(UserAccountRepository accounts, UserProfileRepository profiles) {
        this.accounts = accounts;
        this.profiles = profiles;
    }

    public Optional<UserProfile> ownProfile(String phone) {
        return profiles.findById(accountId(phone));
    }

    public Optional<UserProfile> byUsername(String username) {
        return profiles.findByUsername(username).filter(profile -> accounts.existsByIdAndStatus(profile.getAccountId(), AccountStatus.ACTIVE));
    }

    public List<UserProfile> byAccountIds(Collection<UUID> accountIds) {
        Set<UUID> hidden = accounts.findInactiveIds();
        return profiles.findAllById(accountIds).stream()
                .filter(profile -> !hidden.contains(profile.getAccountId()))
                .toList();
    }

    /**
     * The optional parts of a profile, already trimmed. A null part is left as it was.
     *
     * @param birthYear Persian year
     * @param links address by kind; a blank address removes that link
     */
    public record Details(String activity, Short birthYear, Boolean showAge, Map<LinkKind, String> links) {
    }

    /** @throws IllegalArgumentException when a link is not an acceptable address for its kind */
    public static Map<LinkKind, String> cleanLinks(Map<LinkKind, String> raw) {
        Map<LinkKind, String> clean = new EnumMap<>(LinkKind.class);
        raw.forEach((kind, value) -> {
            String address = kind.clean(value);
            if (address != null) {
                clean.put(kind, address);
            }
        });
        return clean;
    }

    /** The account always comes from the session, never from the request. */
    public SaveResult save(String phone, String username, String displayName, String stageName, String bio,
            Details details) {
        UUID accountId = accountId(phone);
        UserProfile profile = profiles.findById(accountId).orElse(null);
        if (profile == null) {
            profile = new UserProfile(accountId, username, displayName, stageName, bio);
        } else if (!profile.getUsername().equals(username)) {
            return SaveResult.USERNAME_LOCKED;
        } else {
            profile.edit(displayName, stageName, bio);
        }
        if (details != null) {
            profile.editDetails(details.activity() == null ? profile.getActivity() : details.activity(),
                    details.birthYear() == null && details.showAge() == null ? profile.getBirthYear() : details.birthYear(),
                    details.showAge() == null ? profile.isShowAge() : details.showAge(),
                    details.links() == null ? profile.getLinks() : details.links());
        }
        try {
            profiles.saveAndFlush(profile);
            return SaveResult.SAVED;
        } catch (DataIntegrityViolationException e) {
            if (profiles.findByUsername(username).isPresent()) {
                return SaveResult.USERNAME_TAKEN;
            }
            throw e;
        }
    }

    /** Puts a new picture on the profile. @return the file it replaces, to delete */
    @Transactional
    public String attachImage(UUID accountId, boolean avatar, String key) {
        UserProfile profile = profiles.findById(accountId).orElseThrow();
        return avatar ? profile.attachAvatar(key) : profile.attachHeader(key);
    }

    public Optional<UserProfile> byAccountId(UUID accountId) {
        return profiles.findById(accountId);
    }

    /** Staff: empties what a person shows publicly. @return the picture files, to delete */
    @Transactional
    public List<String> clearContent(UserProfile profile) {
        List<String> files = new java.util.ArrayList<>();
        String avatar = profile.attachAvatar(null);
        String header = profile.attachHeader(null);
        if (avatar != null) {
            files.add(avatar);
        }
        if (header != null) {
            files.add(header);
        }
        profile.edit(profile.getDisplayName(), "", "");
        profile.editDetails("", null, false, Map.of());
        profiles.save(profile);
        return files;
    }

    private UUID accountId(String phone) {
        return accounts.findByPhone(phone).orElseThrow().getId();
    }
}
