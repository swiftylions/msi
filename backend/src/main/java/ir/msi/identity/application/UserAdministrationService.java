package ir.msi.identity.application;

import ir.msi.identity.domain.StaffRole;
import ir.msi.identity.domain.AccountEvent;
import ir.msi.identity.domain.AccountStatus;
import ir.msi.identity.domain.AccountType;
import ir.msi.identity.domain.PhoneNumber;
import ir.msi.identity.domain.UserAccount;
import ir.msi.identity.domain.UserProfile;
import ir.msi.identity.infrastructure.AccountEventRepository;
import ir.msi.identity.infrastructure.UserAccountRepository;
import ir.msi.identity.infrastructure.UserProfileRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class UserAdministrationService {

    public record UserRow(UUID id, String username, String displayName, String phone, String accountType, String staffRole, String status,
            Instant createdAt) {
    }

    private final UserAccountRepository accounts;

    private final AccountEventRepository events;

    private final UserProfileRepository profiles;

    UserAdministrationService(UserAccountRepository accounts, AccountEventRepository events,
            UserProfileRepository profiles) {
        this.accounts = accounts;
        this.events = events;
        this.profiles = profiles;
    }

    @Transactional(readOnly = true)
    public List<UserRow> list() {
        List<UserAccount> all = accounts.findTop200ByOrderByCreatedAtDesc();
        Map<UUID, UserProfile> byId = profiles.findAllByAccountIdIn(all.stream().map(UserAccount::getId).toList())
                .stream().collect(Collectors.toMap(UserProfile::getAccountId, p -> p));
        return all.stream()
                .map(a -> new UserRow(a.getId(),
                        byId.containsKey(a.getId()) ? byId.get(a.getId()).getUsername() : null,
                        byId.containsKey(a.getId()) ? byId.get(a.getId()).getDisplayName() : null, a.getPhone(), a.getAccountType().name(),
                        a.getStaffRole() == null ? null : a.getStaffRole().name(), a.getStatus().name(), a.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean isActive(UUID accountId) {
        return accounts.existsByIdAndStatus(accountId, AccountStatus.ACTIVE);
    }

    /** Schools sell but do not buy in the MVP. */
    @Transactional(readOnly = true)
    public boolean canBuy(UUID accountId) {
        return accounts.findById(accountId)
                .filter(a -> a.isActive() && a.getAccountType() != AccountType.SCHOOL)
                .isPresent();
    }

    /** The active account with this phone number, however it was typed. */
    @Transactional(readOnly = true)
    public Optional<UUID> activeIdByPhone(String input) {
        return PhoneNumber.normalize(input)
                .flatMap(accounts::findByPhone)
                .filter(UserAccount::isActive)
                .map(UserAccount::getId);
    }

    @Transactional(readOnly = true)
    public Map<UUID, String> phones(Collection<UUID> accountIds) {
        return accounts.findAllById(accountIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, UserAccount::getPhone));
    }

    /** Accounts whose courses and profile must not show. */
    @Transactional(readOnly = true)
    public Set<UUID> suspendedIds() {
        return accounts.findInactiveIds();
    }

    public void suspend(UUID requesterId, boolean siteOwner, UUID targetId, String reason) {
        UserAccount target = manageable(requesterId, siteOwner, targetId);
        if (!target.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "already suspended");
        }
        target.suspend();
        events.save(new AccountEvent(targetId, requesterId, AccountStatus.SUSPENDED, reason));
    }

    public void reactivate(UUID requesterId, boolean siteOwner, UUID targetId) {
        UserAccount target = manageable(requesterId, siteOwner, targetId);
        if (target.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "not suspended");
        }
        target.reactivate();
        events.save(new AccountEvent(targetId, requesterId, AccountStatus.ACTIVE, null));
    }

    /** Owner only (SecurityConfig). OWNER is never granted or taken away here; null makes an ordinary user. */
    public void changeRole(UUID requesterId, UUID targetId, StaffRole role) {
        if (role == StaffRole.OWNER) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "owner role cannot be granted");
        }
        UserAccount target = manageable(requesterId, true, targetId);
        if (target.getStaffRole() == role) {
            return;
        }
        target.assignStaffRole(role);
        events.save(new AccountEvent(targetId, requesterId, "ROLE_" + (role == null ? "NONE" : role.name()), null));
    }

    private UserAccount manageable(UUID requesterId, boolean siteOwner, UUID targetId) {
        if (requesterId.equals(targetId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "cannot change current account");
        }
        UserAccount target = accounts.findById(targetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (target.getStaffRole() == StaffRole.OWNER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "owner accounts are protected");
        }
        if (!siteOwner && target.getStaffRole() != null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "admins cannot change staff accounts");
        }
        return target;
    }
}
