package nl.kmc.kmccore.database;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The one SQLite database of KMC, with the one thread that is allowed to touch it.
 *
 * <ul>
 *   <li><b>Writes</b> ({@link #write}) return immediately: they are queued and executed in the order in which they were asked for, each
 *       in its own transaction, so a write either happens completely or not at all.</li>
 *   <li><b>Reads</b> ({@link #read}) go through the same queue and therefore always see every write that was asked for before them. They
 *       wait for the answer, so they belong in startup and rare admin actions, not in something that runs every tick.</li>
 *   <li><b>Closing</b> ({@link #close}) first executes everything that is still queued.</li>
 * </ul>
 *
 * <p>The schema version is SQLite's own {@code user_version}. Before an existing database is migrated, a complete copy is written to
 * {@code backups/}; when that copy cannot be made, nothing is migrated and {@link #open} fails. No server needed, so it is unit-testable.
 */
public final class Database implements AutoCloseable {

    /** One step of the schema: brings a database from the previous version to {@link #version}. */
    public record Migration(int version, String description, Task task) { }

    @FunctionalInterface public interface Task { void run(Connection c) throws SQLException; }
    @FunctionalInterface public interface Query<T> { T run(Connection c) throws SQLException; }

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final int CLOSE_TIMEOUT_SECONDS = 30;

    private final File file;
    private final Logger log;
    private final AtomicLong failedWrites = new AtomicLong();
    private final ThreadPoolExecutor executor;
    private volatile Thread thread;
    private Connection connection;   // only touched by the database thread

    private Database(File file, Logger log) {
        this.file = file;
        this.log = log;
        this.executor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(), r -> {
            Thread t = new Thread(r, "kmc-database");
            t.setDaemon(true);   // close() waits for the queue; a server that crashed must still be able to exit
            thread = t;
            return t;
        });
    }

    /**
     * Opens the database and brings its schema up to date.
     *
     * @throws SQLException when it cannot be opened, backed up or migrated, or was written by a newer version of the plugin
     */
    public static Database open(File file, List<Migration> migrations, Logger log) throws SQLException {
        Database db = new Database(file, log);
        try {
            db.submit(c -> { db.connect(migrations); return null; }).join();
            return db;
        } catch (CompletionException e) {
            db.close();
            if (e.getCause() instanceof SQLException sql) throw sql;
            throw new SQLException("Could not open " + file.getName(), e.getCause());
        }
    }

    // ── Opening and migrating (database thread) ───────────────────────────────

    private void connect(List<Migration> migrations) throws SQLException {
        File dir = file.getAbsoluteFile().getParentFile();
        if (dir != null) dir.mkdirs();
        boolean existed = file.isFile() && file.length() > 0;
        connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA busy_timeout=5000");
            st.execute("PRAGMA journal_mode=WAL");
            st.execute("PRAGMA foreign_keys=ON");
            // With WAL this can never damage the file; only a power cut may cost the last fraction of a second.
            st.execute("PRAGMA synchronous=NORMAL");
        }
        migrate(migrations, existed);
    }

    private void migrate(List<Migration> migrations, boolean existed) throws SQLException {
        int current = userVersion(connection);
        int latest = migrations.isEmpty() ? 0 : migrations.getLast().version();
        if (current > latest)
            throw new SQLException(file.getName() + " has schema version " + current + ", but this KMCCore only knows version " + latest
                    + ": it was written by a newer build. Install that build, or put back a copy from the backups folder.");
        if (current == latest) return;
        if (existed) {
            File copy = backup("main", file.getName().replaceFirst("\\.db$", "") + "-v" + current);
            log.info("Database backup before the migration: " + copy.getPath());
        }
        for (Migration m : migrations) {
            if (m.version() <= current) continue;
            transaction(c -> {
                m.task().run(c);
                try (Statement st = c.createStatement()) { st.execute("PRAGMA user_version=" + m.version()); }   // part of the transaction
            });
            log.info("Database migrated to version " + m.version() + ": " + m.description());
        }
    }

    static int userVersion(Connection c) throws SQLException {
        try (Statement st = c.createStatement(); var rs = st.executeQuery("PRAGMA user_version")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    /** Writes a complete, consistent copy of a schema ("main" or an attached one) to {@code backups/<name>-<time>.db}. */
    private File backup(String schema, String name) throws SQLException {
        File dir = new File(file.getAbsoluteFile().getParentFile(), "backups");
        try { Files.createDirectories(dir.toPath()); }
        catch (IOException e) { throw new SQLException("Could not create " + dir + ", so nothing was migrated", e); }
        String base = name + "-" + LocalDateTime.now().format(STAMP);
        File target = new File(dir, base + ".db");
        for (int i = 2; target.exists(); i++) target = new File(dir, base + "-" + i + ".db");
        try (PreparedStatement ps = connection.prepareStatement("VACUUM " + schema + " INTO ?")) {
            ps.setString(1, target.getAbsolutePath());
            ps.execute();
        }
        return target;
    }

    /**
     * Copies data out of another SQLite file, once and in one transaction, after making a backup of that file. The task sees the other
     * file as schema {@code legacy}; the file itself is not changed.
     */
    public void importFrom(File other, Task task) throws SQLException {
        try {
            submit(c -> {
                try (PreparedStatement ps = c.prepareStatement("ATTACH DATABASE ? AS legacy")) {
                    ps.setString(1, other.getAbsolutePath());
                    ps.execute();
                }
                try {
                    File copy = backup("legacy", other.getName().replaceFirst("\\.db$", ""));
                    log.info("Backup of the old database: " + copy.getPath());
                    transaction(task);
                } finally {
                    try (Statement st = c.createStatement()) { st.execute("DETACH DATABASE legacy"); }
                }
                return null;
            }).join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof SQLException sql) throw sql;
            throw new SQLException("Import from " + other.getName() + " failed", e.getCause());
        }
    }

    // ── Reading and writing ───────────────────────────────────────────────────

    /**
     * Queues a write and returns at once. Everything the task needs must already be copied out of live objects: it runs later, on another
     * thread. A failed write is rolled back, logged and counted; the returned future then completes exceptionally.
     */
    public CompletableFuture<Void> write(String what, Task task) {
        return this.<Void>submit(c -> { transaction(task); return null; }).whenComplete((ok, error) -> {
            if (error == null) return;
            failedWrites.incrementAndGet();
            log.log(Level.WARNING, "Database: could not save " + what, unwrap(error));
        });
    }

    /** Reads after every write queued so far, and waits for the answer. {@code fallback} when it fails (which is logged). */
    public <T> T read(String what, Query<T> query, T fallback) {
        try {
            return submit(query).join();
        } catch (CompletionException | java.util.concurrent.CancellationException e) {
            log.log(Level.WARNING, "Database: could not read " + what, unwrap(e));
            return fallback;
        }
    }

    /** The same as {@link #read}, without waiting. */
    public <T> CompletableFuture<T> readAsync(Query<T> query) { return submit(query); }

    /** Waits until everything that is queued now has been written. */
    public void flush() { read("nothing (flush)", c -> null, null); }

    /** Writes that are waiting or running. */
    public int pending() { return executor.getQueue().size() + executor.getActiveCount(); }

    /** Writes that failed since the start. */
    public long failedWrites() { return failedWrites.get(); }

    private <T> CompletableFuture<T> submit(Query<T> query) {
        CompletableFuture<T> result = new CompletableFuture<>();
        Runnable job = () -> {
            try { result.complete(query.run(connection)); }
            catch (Throwable t) { result.completeExceptionally(t); }
        };
        if (Thread.currentThread() == thread) { job.run(); return result; }   // already there: waiting for ourselves would never end
        try { executor.execute(job); }
        catch (RejectedExecutionException e) { result.completeExceptionally(new SQLException("the database is closed")); }
        return result;
    }

    private void transaction(Task task) throws SQLException {
        connection.setAutoCommit(false);
        try {
            task.run(connection);
            connection.commit();
        } catch (Throwable t) {
            try { connection.rollback(); } catch (SQLException e) { t.addSuppressed(e); }
            throw t;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private static Throwable unwrap(Throwable t) {
        return t instanceof CompletionException && t.getCause() != null ? t.getCause() : t;
    }

    // ── Closing ───────────────────────────────────────────────────────────────

    /** Writes everything that is still queued and closes the file. */
    @Override
    public void close() {
        if (executor.isShutdown()) return;
        executor.execute(() -> {
            if (connection == null) return;
            try { connection.close(); }
            catch (SQLException e) { log.log(Level.WARNING, "Database: could not close " + file.getName(), e); }
        });
        executor.shutdown();
        try {
            if (!executor.awaitTermination(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                log.severe("Database: " + pending() + " write(s) were not finished after " + CLOSE_TIMEOUT_SECONDS + " seconds and may be lost.");
        } catch (InterruptedException e) {
            log.severe("Database: interrupted while saving; " + pending() + " write(s) may be lost.");
            Thread.currentThread().interrupt();
        }
    }
}
