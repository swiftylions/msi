package ir.msi.identity.infrastructure;

import ir.msi.identity.AccountPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
class ActiveAccountFilter extends OncePerRequestFilter {

    private final UserAccountRepository accounts;

    ActiveAccountFilter(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    /** Active, and the role in the session is still the stored one: a changed role ends the session. */
    private boolean stillValid(AccountPrincipal principal) {
        return accounts.findById(principal.accountId()).filter(a -> a.isActive()).map(a -> {
            String role = "ROLE_" + (a.getStaffRole() == null ? "USER" : a.getStaffRole().name());
            return principal.getAuthorities().stream().anyMatch(g -> g.getAuthority().equals(role));
        }).orElse(false);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof AccountPrincipal principal
                && !stillValid(principal)) {
            SecurityContextHolder.clearContext();
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        chain.doFilter(request, response);
    }
}
