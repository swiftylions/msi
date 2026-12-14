package ir.msi.identity.application;

import ir.msi.identity.domain.AccountStatus;
import ir.msi.identity.domain.UserProfile;
import ir.msi.identity.infrastructure.UserAccountRepository;
import ir.msi.identity.infrastructure.UserProfileRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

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

    /** The account always comes from the session, never from the request. */
    public SaveResult save(String phone, String username, String displayName, String stageName, String bio) {
        UUID accountId = accountId(phone);
        UserProfile profile = profiles.findById(accountId).orElse(null);
        if (profile == null) {
            profile = new UserProfile(accountId, username, displayName, stageName, bio);
        } else if (!profile.getUsername().equals(username)) {
            return SaveResult.USERNAME_LOCKED;
        } else {
            profile.edit(displayName, stageName, bio);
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

    private UUID accountId(String phone) {
        return accounts.findByPhone(phone).orElseThrow().getId();
    }
}
