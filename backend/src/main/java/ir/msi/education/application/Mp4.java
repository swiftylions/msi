package ir.msi.education.application;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/** Just enough MP4 to read a video's length from its movie header (moov/mvhd). */
final class Mp4 {

    private Mp4() {
    }

    private static final java.util.Set<String> BRANDS = java.util.Set.of("isom", "iso2", "iso4", "iso5", "iso6",
            "mp41", "mp42", "avc1", "m4v ", "mmp4", "qt  ", "dash", "msdh", "3gp4", "3gp5", "3gp6");

    /**
     * True for a plain MP4 or MOV: a known brand in ftyp, and boxes that follow one another to the very end of
     * the file. Anything else (a renamed archive, a script, a file with bytes appended) is not a video.
     */
    static boolean isPlainVideoContainer(Path file) {
        try (var in = new RandomAccessFile(file.toFile(), "r")) {
            long length = in.length();
            byte[] name = new byte[4];
            long at = 0;
            boolean first = true;
            while (at < length) {
                if (at + 8 > length) {
                    return false;
                }
                in.seek(at);
                long size = Integer.toUnsignedLong(in.readInt());
                in.readFully(name);
                long header = 8;
                if (size == 1) {
                    size = in.readLong();
                    header = 16;
                } else if (size == 0) {
                    size = length - at;
                }
                if (size < header || size > length - at) {
                    return false;
                }
                for (byte b : name) {
                    if (b < 0x20 || b > 0x7e) {
                        return false;
                    }
                }
                if (first) {
                    if (!"ftyp".equals(new String(name, StandardCharsets.US_ASCII)) || size < 16) {
                        return false;
                    }
                    byte[] brand = new byte[4];
                    in.readFully(brand);
                    if (!BRANDS.contains(new String(brand, StandardCharsets.US_ASCII))) {
                        return false;
                    }
                    first = false;
                }
                at += size;
            }
            return !first;
        } catch (IOException e) {
            return false;
        }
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
