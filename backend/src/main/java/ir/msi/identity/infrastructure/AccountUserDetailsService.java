package ir.msi.identity.infrastructure;

import ir.msi.identity.AccountPrincipal;
import ir.msi.identity.domain.UserAccount;
import java.util.List;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
class AccountUserDetailsService implements UserDetailsService {

    private final UserAccountRepository accounts;

    AccountUserDetailsService(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public UserDetails loadUserByUsername(String phone) {
        UserAccount account = accounts.findByPhone(phone)
                .filter(UserAccount::isActive)
                .orElseThrow(() -> new UsernameNotFoundException("unknown account"));
        String role = account.getStaffRole() == null ? "USER" : account.getStaffRole().name();
        return new AccountPrincipal(account.getId(), account.getPhone(), account.getPasswordHash(),
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }
}
