package ir.msi.identity.infrastructure;

import jakarta.servlet.DispatcherType;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import java.util.List;

@Configuration
class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, CsrfTokenRepository csrfTokens,
            ActiveAccountFilter activeAccountFilter) throws Exception {
        return http
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/actuator/health", "/api/auth/register", "/api/auth/register/code", "/api/auth/login").permitAll()
                        // The bank posts the buyer back from another site, so no session cookie comes with it.
                        .requestMatchers(HttpMethod.POST, "/api/payments/saman/callback").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/profiles/*", "/api/profiles/*/playlists", "/api/profiles/*/avatar", "/api/profiles/*/header", "/api/profiles/*/courses", "/api/playlists/*", "/api/catalog", "/api/catalog/*", "/api/catalog/by/*/*", "/api/catalog/*/cover", "/api/catalog/*/ratings", "/api/catalog/*/collaborators", "/api/catalog/*/lessons/*/preview",
                                "/api/categories", "/api/site-mode").permitAll()
                        .requestMatchers(HttpMethod.DELETE, "/api/admin/suspensions/*", "/api/admin/courses/*").hasRole("OWNER")
                        .requestMatchers(HttpMethod.PUT, "/api/admin/pricing", "/api/admin/users/*/role").hasRole("OWNER")
                        .requestMatchers("/api/admin/finance/**", "/api/admin/sms-text", "/api/admin/sms-text/test", "/api/admin/video-settings/**", "/api/admin/video-settings").hasRole("OWNER")
                        .requestMatchers("/api/admin/categories/**", "/api/admin/category-groups/**").hasRole("OWNER")
                        .requestMatchers("/api/admin/**").hasAnyRole("ADMIN", "OWNER")
                        // The API description and Swagger UI are for staff only (and off with MSI_API_DOCS=false).
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**")
                        .hasAnyRole("ADMIN", "OWNER")
                        // Fail closed: everything not listed above needs a session.
                        .anyRequest().authenticated())
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokens)
                        .ignoringRequestMatchers("/api/payments/saman/callback"))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .addFilterBefore(activeAccountFilter, AuthorizationFilter.class)
                .build();
    }

    /** This filter runs inside Spring Security, not as a second servlet-container filter. */
    @Bean
    FilterRegistrationBean<ActiveAccountFilter> activeAccountFilterRegistration(ActiveAccountFilter filter) {
        FilterRegistrationBean<ActiveAccountFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        return CookieCsrfTokenRepository.withHttpOnlyFalse();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /** New session id and CSRF token at login (session fixation protection). */
    @Bean
    SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokens) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                new CsrfAuthenticationStrategy(csrfTokens)));
    }
}
