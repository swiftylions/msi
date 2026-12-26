package ir.msi.identity.domain;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/** The places a profile may link to. Each, except a personal website, must point at its own network. */
public enum LinkKind {
    SPOTIFY("spotify.com"),
    APPLE_MUSIC("music.apple.com"),
    YOUTUBE("youtube.com", "youtu.be"),
    SOUNDCLOUD("soundcloud.com"),
    INSTAGRAM("instagram.com"),
    TWITTER("twitter.com", "x.com"),
    TELEGRAM("t.me", "telegram.me"),
    BALE("ble.ir", "bale.ai"),
    RUBIKA("rubika.ir"),
    /** Any site. */
    WEBSITE();

    static final int MAX_LENGTH = 200;

    private final List<String> hosts;

    LinkKind(String... hosts) {
        this.hosts = List.of(hosts);
    }

    /**
     * The address to store: {@code https} only, no password in it, no spaces, and the right host. A missing scheme is
     * added.
     *
     * @return null for a blank value (the link is removed)
     * @throws IllegalArgumentException when the value is not an acceptable address for this kind
     */
    public String clean(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.strip();
        if (!text.contains("://")) {
            text = "https://" + text;
        }
        if (text.length() > MAX_LENGTH || text.chars().anyMatch(c -> Character.isWhitespace(c) || Character.isISOControl(c))) {
            throw new IllegalArgumentException("bad link");
        }
        URI uri;
        try {
            uri = new URI(text);
        } catch (java.net.URISyntaxException e) {
            throw new IllegalArgumentException("bad link", e);
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        boolean fits = hosts.isEmpty() ? host.contains(".")
                : hosts.stream().anyMatch(h -> host.equals(h) || host.endsWith("." + h));
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getUserInfo() != null || !fits) {
            throw new IllegalArgumentException("bad link");
        }
        return text;
    }
}
