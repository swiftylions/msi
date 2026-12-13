package ir.msi.identity.application;

import ir.msi.identity.domain.StaffRole;
import ir.msi.identity.domain.UserAccount;
import ir.msi.identity.infrastructure.UserAccountRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class UserAdministrationService {

    public record UserRow(UUID id, String phone, String accountType, String staffRole, Instant createdAt) {
    }

    private final UserAccountRepository accounts;

    UserAdministrationService(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    public List<UserRow> list() {
        return accounts.findTop200ByOrderByCreatedAtDesc().stream()
                .map(a -> new UserRow(a.getId(), a.getPhone(), a.getAccountType().name(),
                        a.getStaffRole() == null ? null : a.getStaffRole().name(), a.getCreatedAt()))
                .toList();
    }

    public void softDelete(UUID requesterId, StaffRole requesterRole, UUID targetId) {
        if (requesterId.equals(targetId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "cannot delete current account");
        }
        UserAccount target = accounts.findById(targetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (target.getStaffRole() == StaffRole.OWNER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "owner accounts are protected");
        }
        if (requesterRole == StaffRole.ADMIN && target.getStaffRole() != null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "admins cannot delete staff accounts");
        }
        target.softDelete();
    }
}
