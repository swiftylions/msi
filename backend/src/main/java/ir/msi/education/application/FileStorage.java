package ir.msi.education.application;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import org.springframework.core.io.Resource;

/** Where course files live. Keys are built from ids only, never from user input. */
public interface FileStorage {

    /** Copies an upload to a temporary file, failing once it passes maxBytes. */
    Path receive(InputStream source, long maxBytes) throws IOException;

    void store(Path received, String key) throws IOException;

    Resource load(String key);

    /** Removes a stored or temporary file; a failure is logged, not thrown. */
    void delete(String key);

    void discard(Path received);
}
