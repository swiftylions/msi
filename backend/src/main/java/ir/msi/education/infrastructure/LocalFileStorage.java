package ir.msi.education.infrastructure;

import ir.msi.education.application.FileStorage;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Files on the server's own disk, until they move to ArvanCloud. */
@Component
class LocalFileStorage implements FileStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalFileStorage.class);

    private final Path root;

    LocalFileStorage(@Value("${msi.storage.dir}") Path dir) {
        this.root = dir.toAbsolutePath().normalize();
    }

    @Override
    public Path receive(InputStream source, long maxBytes) throws IOException {
        Path temp = Files.createTempFile(Files.createDirectories(root.resolve("tmp")), "upload-", ".part");
        boolean complete = false;
        try (OutputStream out = Files.newOutputStream(temp)) {
            byte[] buffer = new byte[64 * 1024];
            long total = 0;
            for (int read = source.read(buffer); read != -1; read = source.read(buffer)) {
                total += read;
                if (total > maxBytes) {
                    throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE);
                }
                out.write(buffer, 0, read);
            }
            complete = true;
            return temp;
        } finally {
            if (!complete) {
                discard(temp);
            }
        }
    }

    @Override
    public void store(Path received, String key) throws IOException {
        Path target = resolve(key);
        Files.createDirectories(target.getParent());
        Files.move(received, target, StandardCopyOption.ATOMIC_MOVE);
    }

    @Override
    public Resource load(String key) {
        Path file = resolve(key);
        if (!Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return new FileSystemResource(file);
    }

    @Override
    public void delete(String key) {
        discard(resolve(key));
    }

    @Override
    public void discard(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("could not delete {}", file, e);
        }
    }

    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("key escapes the storage root");
        }
        return path;
    }
}
