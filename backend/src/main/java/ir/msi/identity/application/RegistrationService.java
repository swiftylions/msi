package ir.msi.identity.application;

import ir.msi.identity.domain.UserAccount;
import ir.msi.identity.infrastructure.UserAccountRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class RegistrationService {

    private final UserAccountRepository accounts;
    private final PasswordEncoder passwords;

    RegistrationService(UserAccountRepository accounts, PasswordEncoder passwords) {
        this.accounts = accounts;
        this.passwords = passwords;
    }

    /** @return false if the phone is already registered. */
    public boolean register(String normalizedPhone, String password) {
        if (accounts.existsByPhoneIncludingDeleted(normalizedPhone)) {
            return false;
        }
        try {
            accounts.saveAndFlush(UserAccount.individual(normalizedPhone, passwords.encode(password)));
            return true;
        } catch (DataIntegrityViolationException e) {
            // Lost a race against another registration of the same phone.
            if (accounts.existsByPhoneIncludingDeleted(normalizedPhone)) {
                return false;
            }
            throw e;
        }
    }
}
