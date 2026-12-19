package ir.msi.identity;

import java.util.Collection;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

/** The signed-in account, as other modules are allowed to see it. */
public class AccountPrincipal extends User {

    private static final long serialVersionUID = 1L;

    private final UUID accountId;

    public AccountPrincipal(UUID accountId, String phone, String passwordHash,
            Collection<? extends GrantedAuthority> authorities) {
        super(phone, passwordHash, authorities);
        this.accountId = accountId;
    }

    public UUID accountId() {
        return accountId;
    }
}
