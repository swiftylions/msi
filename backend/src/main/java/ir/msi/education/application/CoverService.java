package ir.msi.education.application;

import ir.msi.education.domain.Course;
import ir.msi.education.infrastructure.CourseRepository;
import java.awt.Color;
import java.awt.image.BufferedImage;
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
import javax.imageio.stream.ImageOutputStream;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Course cover images: JPEG or PNG in, exactly 16:9, stored as JPEG without metadata. */
@Service
public class CoverService {

    static final long MAX_BYTES = 3 * 1024 * 1024;
    static final int MIN_WIDTH = 1280;
    static final int MIN_HEIGHT = 720;
    /** Caps the memory decoding can take, whatever the file size says. */
    static final int MAX_SIDE = 4096;

    private final CourseRepository courses;
    private final FileStorage storage;
    private final TransactionTemplate transaction;

    CoverService(CourseRepository courses, FileStorage storage, TransactionTemplate transaction) {
        this.courses = courses;
        this.storage = storage;
        this.transaction = transaction;
    }

    public void upload(Editor editor, UUID courseId, InputStream body) throws IOException {
        // Refuse before accepting the bytes.
        UUID ownerId = transaction.execute(status -> {
            Course course = (editor.staff() ? courses.findByIdAndDeletedAtIsNull(courseId)
                    : courses.findByIdAndOwnerAccountIdAndDeletedAtIsNull(courseId, editor.accountId()))
                    .orElseThrow(CoverService::notFound);
            if (!editor.staff()) {
                editable(course);
            }
            return course.getOwnerAccountId();
        });
        Path received = storage.receive(body, MAX_BYTES);
        String key = "users/%s/courses/%s/covers/%s.jpg".formatted(ownerId, courseId, UUID.randomUUID());
        try {
            writeJpeg(read(received), received);
            storage.store(received, key);
            String oldKey = transaction.execute(status -> {
                Course course = (editor.staff() ? courses.findForChangeByIdAndDeletedAtIsNull(courseId)
                        : courses.findForChangeByIdAndOwnerAccountIdAndDeletedAtIsNull(courseId, editor.accountId()))
                        .orElseThrow(CoverService::notFound);
                if (!editor.staff()) {
                    editable(course);
                }
                String previous = course.getCoverKey();
                course.attachCover(key);
                return previous;
            });
            if (oldKey != null) {
                storage.delete(oldKey);
            }
        } catch (IOException | RuntimeException e) {
            storage.delete(key);
            throw e;
        } finally {
            storage.discard(received);
        }
    }

    /** Public once published; before that for the owner, and for reviewers once submitted. */
    public Resource load(UUID courseId, boolean published, UUID accountId, boolean reviewer) {
        Course course = courses.findByIdAndDeletedAtIsNull(courseId).orElseThrow(CoverService::notFound);
        boolean allowed = published || course.getOwnerAccountId().equals(accountId)
                || (reviewer && !course.isEditable());
        if (!allowed || course.getCoverKey() == null) {
            throw notFound();
        }
        return storage.load(course.getCoverKey());
    }

    /** Looks at the content, not the name or the declared type, and at the size before decoding. */
    private static BufferedImage read(Path file) {
        try (ImageInputStream in = ImageIO.createImageInputStream(file.toFile())) {
            var readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw unsupported();
            }
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!format.equalsIgnoreCase("jpeg") && !format.equalsIgnoreCase("png")) {
                    throw unsupported();
                }
                reader.setInput(in);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < MIN_WIDTH || height < MIN_HEIGHT || width > MAX_SIDE || height > MAX_SIDE
                        || width * 9 != height * 16) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "wrong image size");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw unsupported();
        }
    }

    private static void writeJpeg(BufferedImage source, Path target) throws IOException {
        var flat = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        var graphics = flat.createGraphics();
        graphics.drawImage(source, 0, 0, Color.WHITE, null);
        graphics.dispose();

        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        Files.delete(target);
        try (ImageOutputStream out = ImageIO.createImageOutputStream(target.toFile())) {
            ImageWriteParam quality = writer.getDefaultWriteParam();
            quality.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            quality.setCompressionQuality(0.9f);
            writer.setOutput(out);
            writer.write(null, new IIOImage(flat, null, null), quality);
        } finally {
            writer.dispose();
        }
    }

    private static void editable(Course course) {
        if (!course.isEditable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "course is locked");
        }
    }

    private static ResponseStatusException unsupported() {
        return new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
