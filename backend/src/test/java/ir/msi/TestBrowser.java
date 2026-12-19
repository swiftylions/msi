package ir.msi;

import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/** A cookie jar plus CSRF handling, the way the frontend talks to the server. */
public class TestBrowser {

    private final CookieManager cookies = new CookieManager();
    private final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();
    private final int port;

    public TestBrowser(int port) {
        this.port = port;
    }

    public URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    public HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(path)).build(), HttpResponse.BodyHandlers.ofString());
    }

    public HttpResponse<String> post(String path, String json) throws Exception {
        return write("POST", path, json);
    }

    public HttpResponse<String> put(String path, String json) throws Exception {
        return write("PUT", path, json);
    }

    public HttpResponse<String> delete(String path) throws Exception {
        return write("DELETE", path, "");
    }

    public HttpResponse<String> delete(String path, String json) throws Exception {
        return write("DELETE", path, json);
    }

    /** Uploads raw bytes as a video. */
    public HttpResponse<String> putVideo(String path, byte[] bytes) throws Exception {
        return putFile(path, "video/mp4", bytes);
    }

    public HttpResponse<String> putFile(String path, String contentType, byte[] bytes) throws Exception {
        if (csrfToken() == null) {
            get("/api/auth/me");
        }
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", contentType)
                .header("X-XSRF-TOKEN", csrfToken())
                .PUT(HttpRequest.BodyPublishers.ofByteArray(bytes))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    /** A form posted from another site, the way the bank sends a buyer back: no session, no CSRF token. */
    public HttpResponse<String> postFromBank(String path, String form) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    /** Submitting a course also needs the publisher's name. */
    public void ensureProfile() throws Exception {
        if (get("/api/profile").statusCode() == 404) {
            put("/api/profile", "{\"username\":\"t%d\",\"displayName\":\"Teacher\",\"bio\":\"\"}"
                    .formatted(java.util.concurrent.ThreadLocalRandom.current().nextLong(1_000_000_000_000L)));
        }
    }

    /** Adds the smallest accepted cover, which a course needs to be submitted. */
    public void addCover(String courseId) throws Exception {
        ensureProfile();
        putFile("/api/courses/" + courseId + "/cover", "image/png", png(1280, 720));
    }

    public static byte[] png(int width, int height) throws java.io.IOException {
        var out = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(width, height,
                java.awt.image.BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }

    public HttpResponse<byte[]> download(String path, String range) throws Exception {
        var request = HttpRequest.newBuilder(uri(path));
        if (range != null) {
            request.header("Range", range);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    /** Adds one lesson with a minimal MP4, the least a course needs to be submitted. */
    public String addLesson(String courseId) throws Exception {
        var created = post("/api/courses/" + courseId + "/lessons", "{\"title\":\"Intro\"}");
        String id = created.body().split("\"")[3];
        putVideo("/api/courses/" + courseId + "/lessons/" + id + "/video", tinyMp4());
        return id;
    }

    public static byte[] tinyMp4() {
        return "\0\0\0\u0018ftypisom\0\0\0\0isommp42".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
    }

    private HttpResponse<String> write(String method, String path, String json) throws Exception {
        if (csrfToken() == null) {
            get("/api/auth/me");
        }
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .header("X-XSRF-TOKEN", csrfToken())
                .method(method, HttpRequest.BodyPublishers.ofString(json))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String csrfToken() {
        return cookies.getCookieStore().getCookies().stream()
                .filter(c -> c.getName().equals("XSRF-TOKEN") && !c.getValue().isEmpty())
                .map(HttpCookie::getValue)
                .findFirst()
                .orElse(null);
    }
}
