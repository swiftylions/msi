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

    @Test
    void onlyAPlainVideoContainerPasses() throws IOException {
        byte[] ftyp = box("ftyp", "isom\0\0\0\0isom".getBytes(StandardCharsets.ISO_8859_1));
        assertThat(Mp4.isPlainVideoContainer(file(ftyp, box("mdat", new byte[50])))).isTrue();
        // Bytes hidden after the last box, an unknown brand, no ftyp, a box longer than the file, an empty file.
        var tail = new byte[ftyp.length + 8 + 3];
        System.arraycopy(ftyp, 0, tail, 0, ftyp.length);
        System.arraycopy(box("mdat", new byte[0]), 0, tail, ftyp.length, 8);
        assertThat(Mp4.isPlainVideoContainer(file(tail))).isFalse();
        assertThat(Mp4.isPlainVideoContainer(file(box("ftyp", "evil\0\0\0\0evil".getBytes(StandardCharsets.ISO_8859_1)))))
                .isFalse();
        assertThat(Mp4.isPlainVideoContainer(file(box("mdat", new byte[50])))).isFalse();
        assertThat(Mp4.isPlainVideoContainer(file(new byte[] { 0, 0, 1, 0, 'f', 't', 'y', 'p' }))).isFalse();
        assertThat(Mp4.isPlainVideoContainer(file())).isFalse();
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
