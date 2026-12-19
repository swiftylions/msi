package ir.msi.education.application;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/** Just enough MP4 to read a video's length from its movie header (moov/mvhd). */
final class Mp4 {

    private Mp4() {
    }

    /** Whole seconds, at least 1; null when the file does not say. */
    static Integer durationSeconds(Path file) {
        try (var in = new RandomAccessFile(file.toFile(), "r")) {
            long end = seek(in, "moov", 0, in.length());
            if (end < 0 || seek(in, "mvhd", in.getFilePointer(), end) < 0) {
                return null;
            }
            boolean wide = in.readUnsignedByte() == 1;
            // Flags, then creation and modification times.
            in.skipBytes(3 + (wide ? 16 : 8));
            long timescale = Integer.toUnsignedLong(in.readInt());
            long duration = wide ? in.readLong() : Integer.toUnsignedLong(in.readInt());
            if (timescale == 0 || duration <= 0 || duration == 0xFFFF_FFFFL) {
                return null;
            }
            long seconds = Math.max(1, Math.round((double) duration / timescale));
            return seconds > Integer.MAX_VALUE ? null : (int) seconds;
        } catch (IOException e) {
            return null;
        }
    }

    /** Leaves the file at the box's content and returns where it ends, or -1 if there is no such box. */
    private static long seek(RandomAccessFile in, String type, long from, long to) throws IOException {
        byte[] name = new byte[4];
        for (long at = from; at + 8 <= to;) {
            in.seek(at);
            long size = Integer.toUnsignedLong(in.readInt());
            in.readFully(name);
            long header = 8;
            if (size == 1) {
                size = in.readLong();
                header = 16;
            } else if (size == 0) {
                size = to - at;
            }
            if (size < header || size > to - at) {
                return -1;
            }
            if (type.equals(new String(name, StandardCharsets.US_ASCII))) {
                return at + size;
            }
            at += size;
        }
        return -1;
    }
}
