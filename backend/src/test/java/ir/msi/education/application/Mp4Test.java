package ir.msi.education.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Mp4Test {

    @TempDir
    Path dir;

    @Test
    void readsTheLengthFromTheMovieHeader() throws IOException {
        // Version 0: flags, two times, 1000 units a second, 90.4 seconds.
        var mvhd = box("mvhd", ByteBuffer.allocate(20).putInt(0).putInt(0).putInt(0).putInt(1000).putInt(90_400).array());
        // The header may come after the media data, as in videos not prepared for streaming.
        assertThat(Mp4.durationSeconds(file(box("ftyp", new byte[8]), box("mdat", new byte[100]), box("moov", mvhd))))
                .isEqualTo(90);
    }

    @Test
    void saysNothingAboutAFileWithoutOne() throws IOException {
        assertThat(Mp4.durationSeconds(file(box("ftyp", new byte[8])))).isNull();
        assertThat(Mp4.durationSeconds(file(new byte[] { 127, 127, 127, 127, 'm', 'o', 'o', 'v' }))).isNull();
    }

    private static byte[] box(String type, byte[] content) {
        return ByteBuffer.allocate(8 + content.length).putInt(8 + content.length)
                .put(type.getBytes(StandardCharsets.US_ASCII)).put(content).array();
    }

    private Path file(byte[]... boxes) throws IOException {
        var bytes = new ByteArrayOutputStream();
        for (byte[] box : boxes) {
            bytes.write(box);
        }
        return Files.write(Files.createTempFile(dir, "v", ".mp4"), bytes.toByteArray());
    }
}
