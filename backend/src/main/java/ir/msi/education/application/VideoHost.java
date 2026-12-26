package ir.msi.education.application;

import java.nio.file.Path;
import java.util.UUID;

/** A video host outside our server (ArvanCloud). A video it holds has a key that starts with {@link #PREFIX}. */
public interface VideoHost {

    String PREFIX = "arvan:";

    /** False when videos are kept on our own disk. */
    boolean enabled();

    /** Sends the file to the teacher's channel and returns the key to store with the lesson. */
    String put(UUID ownerId, String title, Path file, long size, String fileName);

    /** The caller has already checked that the viewer may watch. */
    Playback open(String key);

    /** A failure is logged, not thrown. */
    void delete(String key);

    /** Gives every channel the name of its owner (msi-username); returns how many were renamed. Throws if any failed. */
    int syncChannelTitles();

    /** Applies the site-wide IP lock to every channel; throws when any channel could not be changed. */
    void applyIpLock(boolean on);
}
