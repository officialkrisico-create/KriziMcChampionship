package nl.kmc.kmccore.util;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Writes small data files without holding up the server. The caller hands over the finished text; when a file is saved again before
 * the previous version was written, only the newest version is written. A file is replaced in one go, so a crash in the middle of
 * saving leaves the old version instead of half a file.
 */
public final class AsyncFiles implements AutoCloseable {

    private final Logger log;
    private final Map<File, String> waiting = new LinkedHashMap<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "kmc-files");
        t.setDaemon(true);
        return t;
    });

    public AsyncFiles(Logger log) { this.log = log; }

    public void save(File file, String text) {
        boolean first;
        synchronized (waiting) { first = waiting.put(file, text) == null; }
        if (!first) return;   // the job that is already queued takes the newest text
        try { executor.execute(() -> writeWaiting(file)); }
        catch (RejectedExecutionException e) { writeWaiting(file); }   // the plugin is stopping: write it now
    }

    private void writeWaiting(File file) {
        String text;
        synchronized (waiting) { text = waiting.remove(file); }
        if (text == null) return;
        try { replace(file.toPath(), text); }
        catch (IOException e) { log.warning("Could not save " + file.getName() + ": " + e); }
    }

    /** Replaces a text file in one go. */
    public static void replace(Path file, String text) throws IOException {
        Path target = file.toAbsolutePath();
        Files.createDirectories(target.getParent());
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(temp, text, StandardCharsets.UTF_8);
        try { Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
        catch (AtomicMoveNotSupportedException e) { Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING); }
    }

    /** Writes everything that is still waiting. */
    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(15, TimeUnit.SECONDS)) log.severe("Not every data file was saved in time.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
