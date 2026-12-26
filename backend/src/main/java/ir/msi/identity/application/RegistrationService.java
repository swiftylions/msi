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
    public boolean exists(String normalizedPhone) {
        return accounts.existsByPhone(normalizedPhone);
    }

    public boolean register(String normalizedPhone, String password) {
        return register(normalizedPhone, password, false);
    }

    /** @param verified the phone number was confirmed by an SMS code */
    public boolean register(String normalizedPhone, String password, boolean verified) {
        if (accounts.existsByPhone(normalizedPhone)) {
            return false;
        }
        try {
            String hash = passwords.encode(password);
            accounts.saveAndFlush(verified ? UserAccount.verifiedIndividual(normalizedPhone, hash)
                    : UserAccount.individual(normalizedPhone, hash));
            return true;
        } catch (DataIntegrityViolationException e) {
            // Lost a race against another registration of the same phone.
            if (accounts.existsByPhone(normalizedPhone)) {
                return false;
            }
            throw e;
        }
    }
}
