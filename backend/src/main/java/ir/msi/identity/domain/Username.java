package ir.msi.identity.domain;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** Public handle, used in msi.ir/[username]. */
public final class Username {

    private static final Pattern FORMAT = Pattern.compile("[a-z][a-z0-9_]{2,29}");

    /** Names that are, or are likely to become, site paths or look official. */
    private static final Set<String> RESERVED = Set.of(
            "about", "account", "accountant", "actuator", "admin", "api", "assets", "auth", "cart",
            "checkout", "courses", "favorites", "help", "learn", "login", "playlists", "logout", "msi", "owner", "payment", "privacy",
            "profile", "register", "school", "search", "settings", "src", "static", "support", "terms");

    private Username() {
    }

    public static Optional<String> normalize(String input) {
        if (input == null) {
            return Optional.empty();
        }
        String value = input.strip().toLowerCase(Locale.ROOT);
        return FORMAT.matcher(value).matches() && !RESERVED.contains(value)
                ? Optional.of(value)
                : Optional.empty();
    }
}
