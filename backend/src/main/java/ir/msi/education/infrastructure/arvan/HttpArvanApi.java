package ir.msi.education.infrastructure.arvan;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** The real ArvanCloud video API. Every call here was tried against the live API (see the notes file). */
@Component
@ConditionalOnExpression("'${msi.video.storage}' == 'arvan' and !'${msi.arvan.api-key:}'.isBlank()")
public class HttpArvanApi implements ArvanApi {

    private final RestClient json;
    private final HttpClient tus;
    private final String baseUrl;
    private final String authorization;
    private final SecureRandom random = new SecureRandom();

    public HttpArvanApi(@Value("${msi.arvan.base-url}") String baseUrl, @Value("${msi.arvan.api-key}") String apiKey) {
        String key = apiKey.strip().replaceFirst("(?i)^apikey\\s+", "");
        if (key.isBlank()) {
            throw new IllegalStateException("ARVAN_API_KEY is required when MSI_VIDEO_STORAGE=arvan");
        }
        this.baseUrl = baseUrl;
        this.authorization = "Apikey " + key;
        this.tus = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(30));
        this.json = RestClient.builder().requestFactory(factory)
                .defaultHeader("Authorization", authorization).build();
    }

    @Override
    public String createChannel(String title, boolean ipLock) {
        var body = new LinkedHashMap<String, Object>();
        body.put("title", title);
        body.put("description", "MSI");
        body.put("secure_link_enabled", true);
        body.put("secure_link_key", HexFormat.of().formatHex(randomBytes(16)));
        body.put("secure_link_with_ip", ipLock);
        return text(data(call(() -> json.post().uri(baseUrl + "/channels")
                .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(Map.class))), "id");
    }

    @Override
    public void setIpLock(String channelId, boolean on) {
        // The change needs the channel's own title and key again, so read them back first.
        Map<?, ?> channel = data(call(() -> json.get().uri(baseUrl + "/channels/{id}", channelId)
                .retrieve().body(Map.class)));
        var body = new LinkedHashMap<String, Object>();
        body.put("title", text(channel, "title"));
        body.put("secure_link_enabled", true);
        body.put("secure_link_key", text(channel, "secure_link_key"));
        body.put("secure_link_with_ip", on);
        call(() -> json.patch().uri(baseUrl + "/channels/{id}", channelId)
                .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().toBodilessEntity());
    }

    @Override
    public void renameChannel(String channelId, String title) {
        Map<?, ?> channel = data(call(() -> json.get().uri(baseUrl + "/channels/{id}", channelId)
                .retrieve().body(Map.class)));
        var body = new LinkedHashMap<String, Object>();
        body.put("title", title);
        body.put("secure_link_enabled", true);
        body.put("secure_link_key", text(channel, "secure_link_key"));
        body.put("secure_link_with_ip", Boolean.TRUE.equals(channel.get("secure_link_with_ip")));
        call(() -> json.patch().uri(baseUrl + "/channels/{id}", channelId)
                .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().toBodilessEntity());
    }

    @Override
    public String upload(String channelId, Path file, String fileName, String title) {
        try {
            String fileId = tusUpload(channelId, file, fileName);
            var body = new LinkedHashMap<String, Object>();
            body.put("title", title);
            body.put("description", "");
            body.put("convert_mode", "auto");
            body.put("file_id", fileId);
            return text(data(call(() -> json.post().uri(baseUrl + "/channels/{id}/videos", channelId)
                    .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(Map.class))), "id");
        } catch (IOException e) {
            throw new ArvanException("upload failed", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ArvanException("upload interrupted", e);
        }
    }

    @Override
    public Links links(String videoId, Instant expires, String viewerIp) {
        long expiry = expires.getEpochSecond();
        Map<?, ?> video = data(call(() -> viewerIp == null
                ? json.get().uri(baseUrl + "/videos/{id}?secure_expire_time={t}", videoId, expiry)
                        .retrieve().body(Map.class)
                : json.get().uri(baseUrl + "/videos/{id}?secure_expire_time={t}&secure_ip={ip}", videoId, expiry,
                        viewerIp).retrieve().body(Map.class)));
        String hls = video.get("hls_playlist") instanceof String s && !s.isBlank() ? s : null;
        if (video.get("mp4_videos") instanceof List<?> list) {
            return new Links(list.stream().filter(String.class::isInstance).map(String.class::cast).toList(), hls);
        }
        return new Links(List.of(), hls);
    }

    @Override
    public void deleteVideo(String videoId) {
        call(() -> json.delete().uri(baseUrl + "/videos/{id}", videoId).retrieve().toBodilessEntity());
    }

    /** One POST to start, one PATCH with the whole file. The key stays on this server. */
    private String tusUpload(String channelId, Path file, String fileName) throws IOException, InterruptedException {
        var b64 = Base64.getEncoder();
        HttpResponse<String> created = tus.send(HttpRequest.newBuilder(URI.create(baseUrl + "/channels/" + channelId + "/files"))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", authorization)
                .header("Tus-Resumable", "1.0.0")
                .header("Upload-Length", Long.toString(Files.size(file)))
                .header("Upload-Metadata", "filename " + b64.encodeToString(fileName.getBytes(StandardCharsets.UTF_8))
                        + ",filetype " + b64.encodeToString("video/mp4".getBytes(StandardCharsets.UTF_8)))
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        String location = created.headers().firstValue("Location").orElse("");
        if (created.statusCode() != 201 || location.isBlank()) {
            throw new ArvanException("upload not accepted: HTTP " + created.statusCode());
        }
        HttpResponse<String> sent = tus.send(HttpRequest.newBuilder(URI.create(baseUrl).resolve(location))
                .timeout(Duration.ofHours(3))
                .header("Authorization", authorization)
                .header("Tus-Resumable", "1.0.0")
                .header("Upload-Offset", "0")
                .header("Content-Type", "application/offset+octet-stream")
                .method("PATCH", HttpRequest.BodyPublishers.ofFile(file)).build(), HttpResponse.BodyHandlers.ofString());
        if (sent.statusCode() != 204) {
            throw new ArvanException("file not accepted: HTTP " + sent.statusCode());
        }
        String trimmed = location.replaceAll("/+$", "");
        return trimmed.substring(trimmed.lastIndexOf('/') + 1);
    }

    private byte[] randomBytes(int n) {
        byte[] bytes = new byte[n];
        random.nextBytes(bytes);
        return bytes;
    }

    private static <T> T call(java.util.function.Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientException e) {
            throw new ArvanException("ArvanCloud call failed", e);
        }
    }

    /** Arvan wraps every answer as {"data": {...}, "message": "..."}. */
    private static Map<?, ?> data(Map<?, ?> answer) {
        if (answer != null && answer.get("data") instanceof Map<?, ?> data) {
            return data;
        }
        throw new ArvanException("unreadable answer");
    }

    private static String text(Map<?, ?> map, String key) {
        if (map.get(key) instanceof String value && !value.isBlank()) {
            return value;
        }
        throw new ArvanException("answer has no " + key);
    }
}
