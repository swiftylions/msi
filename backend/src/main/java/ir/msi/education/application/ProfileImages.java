package ir.msi.education.application;

import ir.msi.identity.application.ProfileService;
import ir.msi.identity.domain.UserProfile;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Profile pictures. JPEG or PNG in; out comes a cropped, shrunk JPEG without metadata, under 600 KB. The file name is
 * built from ids only. A picture taken on a phone is not turned by its orientation tag (known limitation).
 */
@Service
public class ProfileImages {

    public enum Kind {
        /** Square. */
        AVATAR(512, 512, 128),
        /** Wide banner, 4 to 1. */
        HEADER(1600, 400, 800);

        final int width;
        final int height;
        final int minWidth;

        Kind(int width, int height, int minWidth) {
            this.width = width;
            this.height = height;
            this.minWidth = minWidth;
        }
    }

    static final long MAX_BYTES = 5L * 1024 * 1024;
    static final int TARGET_BYTES = 600 * 1024;
    /** Caps the memory decoding can take, whatever the file size says. */
    static final int MAX_SIDE = 6000;
    private static final float[] QUALITIES = {0.88f, 0.8f, 0.7f, 0.6f, 0.5f, 0.4f};

    private final ProfileService profiles;
    private final FileStorage storage;

    ProfileImages(ProfileService profiles, FileStorage storage) {
        this.profiles = profiles;
        this.storage = storage;
    }

    /** Replaces the person's picture. They need a profile first (it carries the username). */
    public void upload(String phone, Kind kind, InputStream body) throws IOException {
        UserProfile profile = profiles.ownProfile(phone)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "set a username first"));
        Path received = storage.receive(body, MAX_BYTES);
        String key = "users/%s/profile/%s/%s.jpg".formatted(profile.getAccountId(), kind.name().toLowerCase(), UUID.randomUUID());
        try {
            byte[] jpeg = shrink(read(received, kind), kind);
            Files.write(received, jpeg);
            storage.store(received, key);
            String old = profiles.attachImage(profile.getAccountId(), kind == Kind.AVATAR, key);
            if (old != null) {
                storage.delete(old);
            }
        } catch (IOException | RuntimeException e) {
            storage.delete(key);
            throw e;
        } finally {
            storage.discard(received);
        }
    }

    public void remove(String phone, Kind kind) {
        UserProfile profile = profiles.ownProfile(phone).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String old = profiles.attachImage(profile.getAccountId(), kind == Kind.AVATAR, null);
        if (old != null) {
            storage.delete(old);
        }
    }

    /** Public, for an active account. */
    public Resource load(String username, Kind kind) {
        UserProfile profile = profiles.byUsername(username).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String key = kind == Kind.AVATAR ? profile.getAvatarKey() : profile.getHeaderKey();
        if (key == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return storage.load(key);
    }

    /** Staff: empties a profile (pictures, text, links) and deletes the files. */
    public void clear(String username) {
        UserProfile profile = profiles.byUsername(username).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        profiles.clearContent(profile).forEach(storage::delete);
    }

    /** Looks at the content, not the name or the declared type, and at the size before decoding. */
    private static BufferedImage read(Path file, Kind kind) {
        try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!format.equalsIgnoreCase("jpeg") && !format.equalsIgnoreCase("png")) {
                    throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
                }
                reader.setInput(in);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < kind.minWidth || width > MAX_SIDE || height > MAX_SIDE
                        || (long) height * kind.width < (long) kind.height * kind.minWidth
                        || (long) height * kind.width > (long) width * kind.height * 4) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "wrong image size");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        }
    }

    /** Crops the middle to the shape, shrinks to the size, and lowers quality until it is small enough. */
    static byte[] shrink(BufferedImage source, Kind kind) throws IOException {
        int cropWidth = Math.min(source.getWidth(), (int) ((long) source.getHeight() * kind.width / kind.height));
        int cropHeight = (int) ((long) cropWidth * kind.height / kind.width);
        BufferedImage crop = source.getSubimage((source.getWidth() - cropWidth) / 2,
                (source.getHeight() - cropHeight) / 2, cropWidth, cropHeight);
        int width = Math.min(kind.width, cropWidth);
        for (int attempt = 0; attempt < 6; attempt++) {
            int height = Math.max(1, (int) ((long) width * kind.height / kind.width));
            BufferedImage flat = scale(crop, width, height);
            for (float quality : QUALITIES) {
                byte[] bytes = jpeg(flat, quality);
                if (bytes.length <= TARGET_BYTES) {
                    return bytes;
                }
            }
            width = Math.max(16, width * 4 / 5);
        }
        throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "image too detailed");
    }

    private static BufferedImage scale(BufferedImage source, int width, int height) {
        var flat = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var graphics = flat.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        graphics.drawImage(source, 0, 0, width, height, java.awt.Color.WHITE, null);
        graphics.dispose();
        return flat;
    }

    private static byte[] jpeg(BufferedImage image, float quality) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        var bytes = new ByteArrayOutputStream();
        try (var out = ImageIO.createImageOutputStream(bytes)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
            writer.setOutput(out);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }
}
