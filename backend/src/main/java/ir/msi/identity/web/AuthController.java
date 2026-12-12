package ir.msi.identity.web;

import ir.msi.identity.application.LoginThrottle;
import ir.msi.identity.application.RegistrationService;
import ir.msi.identity.domain.PhoneNumber;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    record RegisterRequest(@NotBlank String phone, @NotBlank @Size(min = 8, max = 72) String password) {
    }

    record LoginRequest(@NotBlank String phone, @NotBlank @Size(max = 72) String password) {
    }

    record Me(String phone, String role) {
    }

    private final RegistrationService registration;
    private final LoginThrottle throttle;
    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy sessions;
    private final SecurityContextRepository contexts;

    AuthController(RegistrationService registration, LoginThrottle throttle,
            AuthenticationManager authenticationManager, SessionAuthenticationStrategy sessions,
            SecurityContextRepository contexts) {
        this.registration = registration;
        this.throttle = throttle;
        this.authenticationManager = authenticationManager;
        this.sessions = sessions;
        this.contexts = contexts;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    void register(@Valid @RequestBody RegisterRequest body) {
        String phone = normalize(body.phone());
        requireBcryptSize(body.password());
        if (!registration.register(phone, body.password())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    @PostMapping("/login")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        String phone = normalize(body.phone());
        requireBcryptSize(body.password());
        String key = phone + "|" + request.getRemoteAddr();
        if (!throttle.tryAcquire(key)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(phone, body.password()));
        } catch (AuthenticationException e) {
            // Same answer for unknown phone and wrong password.
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        throttle.reset(key);
        sessions.onAuthentication(authentication, request, response);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
    }

    @GetMapping("/me")
    Me me(Authentication authentication) {
        String role = authentication.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> a.substring("ROLE_".length()))
                .findFirst()
                .orElseThrow();
        return new Me(authentication.getName(), role);
    }

    private static String normalize(String phone) {
        return PhoneNumber.normalize(phone)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid phone"));
    }

    /** BCrypt reads at most 72 bytes; Persian characters take more than one. */
    private static void requireBcryptSize(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "password too long");
        }
    }
}
