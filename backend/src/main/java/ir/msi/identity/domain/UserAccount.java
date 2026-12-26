package ir.msi.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(schema = "identity", name = "user_account")
public class UserAccount {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable = false, unique = true, length = 16)
    private String phone;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 16)
    private AccountType accountType;

    @Enumerated(EnumType.STRING)
    @Column(name = "staff_role", length = 16)
    private StaffRole staffRole;

    @Column(name = "phone_verified_at")
    private Instant phoneVerifiedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AccountStatus status = AccountStatus.ACTIVE;

    protected UserAccount() {
    }

    /** Same, for a phone number that has just been confirmed by an SMS code. */
    public static UserAccount verifiedIndividual(String phone, String passwordHash) {
        UserAccount account = individual(phone, passwordHash);
        account.phoneVerifiedAt = account.createdAt;
        return account;
    }

    /** Public registration can only create an ordinary individual account. */
    public static UserAccount individual(String phone, String passwordHash) {
        UserAccount account = new UserAccount();
        account.phone = phone;
        account.passwordHash = passwordHash;
        account.accountType = AccountType.INDIVIDUAL;
        account.createdAt = Instant.now();
        return account;
    }

    public UUID getId() {
        return id;
    }

    public String getPhone() {
        return phone;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public StaffRole getStaffRole() {
        return staffRole;
    }

    public AccountType getAccountType() {
        return accountType;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    /** Only UserAdministrationService calls this; null makes an ordinary user. */
    public void assignStaffRole(StaffRole role) {
        this.staffRole = role;
    }

    public void suspend() {
        status = AccountStatus.SUSPENDED;
    }

    public void reactivate() {
        status = AccountStatus.ACTIVE;
    }
}
