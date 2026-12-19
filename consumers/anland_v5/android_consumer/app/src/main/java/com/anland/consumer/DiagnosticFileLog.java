package com.anland.consumer;

import android.content.Context;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Best-effort asynchronous diagnostic logger for the consumer app.
 *
 * <p>All file I/O (directory creation, writes, rotation, flush, reads) runs on one
 * background daemon thread. Callers, including UI and render paths, only enqueue
 * work; failures are swallowed so diagnostics can never break the main flow.
 */
public final class DiagnosticFileLog {
    private static final String DIR_NAME = "diagnostics";
    private static final String FILE_NAME = "anland-diagnostic.log";
    private static final int MAX_FILES = 16;
    private static final long MAX_FILE_BYTES = 4L * 1024L * 1024L;
    private static final int MAX_QUEUED_TASKS = 65536;
    private static final int FILE_BUFFER_BYTES = 64 * 1024;
    private static final int EXPORT_BUFFER_BYTES = 8192;
    private static final long ROTATION_RETRY_BACKOFF_MS = 60_000L;
    private static final String[] ROTATED_SUFFIXES = buildRotatedSuffixes();

    private static final Object INIT_LOCK = new Object();
    private static volatile Writer sWriter;

    private DiagnosticFileLog() {
    }

    private static String[] buildRotatedSuffixes() {
        String[] suffixes = new String[MAX_FILES];
        for (int i = 0; i < MAX_FILES - 1; i++)
            suffixes[i] = "." + (MAX_FILES - 1 - i);
        suffixes[MAX_FILES - 1] = "";
        return suffixes;
    }

    /** Initializes the logger. Safe to call repeatedly and from any Activity. */
    public static void init(Context context) {
        if (context == null || sWriter != null)
            return;
        synchronized (INIT_LOCK) {
            if (sWriter != null)
                return;
            try {
                Context app = context.getApplicationContext();
                if (app == null)
                    app = context;
                File dir = new File(app.getFilesDir(), DIR_NAME);
                File base = new File(dir, FILE_NAME);
                sWriter = new Writer(base);
            } catch (Throwable ignored) {
                // Diagnostics must never interfere with app startup.
            }
        }
    }

    /**
     * Enqueues one diagnostic line. Never performs file I/O on the caller thread.
     */
    public static void log(int level, String tag, String msg) {
        final Writer writer = sWriter;
        if (writer == null || msg == null)
            return;
        try {
            writer.enqueue(System.currentTimeMillis(), level,
                    tag == null ? "" : tag, msg);
        } catch (Throwable ignored) {
            // Logging failures are intentionally swallowed.
        }
    }

    /**
     * Native JNI bridge for AnlandDiag events. Enqueues onto the same writer
     * without performing file I/O on the calling thread.
     */
    static void logNative(int level, String msg) {
        log(level, "AnlandDiag", msg);
    }

    /**
     * Streams all retained rotating log files, oldest-to-newest, into {@code output}.
     * Queued writes are flushed and the files are copied on the writer thread.
     * Intended to be called from a background export thread. Returns false when
     * unavailable, the logs are empty, or copying fails; does not close {@code output}.
     */
    public static boolean writeSnapshotForExport(OutputStream output) {
        final Writer writer = sWriter;
        if (writer == null || output == null)
            return false;
        Future<Boolean> future = null;
        try {
            future = writer.exec.submit(
                    () -> writer.writeSnapshotOnWriterThread(output));
            return Boolean.TRUE.equals(future.get());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Throwable ignored) {
            if (future != null)
                future.cancel(false);
            return false;
        }
    }

    /** Asynchronously flushes pending writes and the open output stream. */
    public static void flush() {
        final Writer writer = sWriter;
        if (writer == null)
            return;
        try {
            writer.exec.execute(writer::flushOnWriterThread);
        } catch (Throwable ignored) {
            // Best effort only.
        }
    }

    private static final class Writer {
        final File baseFile;
        final ExecutorService exec;
        final SimpleDateFormat timeFormat =
                new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US);
        final AtomicLong droppedCount = new AtomicLong();
        final AtomicLong rotationFailureCount = new AtomicLong();
        private OutputStream out;
        private long currentSize;
        private long rotationBlockedUntilMs;

        Writer(File baseFile) {
            this.baseFile = baseFile;
            this.exec = new ThreadPoolExecutor(
                    1, 1, 0L, TimeUnit.MILLISECONDS,
                    new ArrayBlockingQueue<Runnable>(MAX_QUEUED_TASKS),
                    runnable -> {
                        Thread thread = new Thread(runnable, "AnlandDiagFile");
                        thread.setDaemon(true);
                        return thread;
                    },
                    new ThreadPoolExecutor.AbortPolicy());
        }

        void enqueue(long timestampMs, int level, String tag, String msg) {
            try {
                exec.execute(() -> appendOnWriterThread(timestampMs, level, tag, msg));
            } catch (RejectedExecutionException e) {
                droppedCount.incrementAndGet();
            } catch (Throwable ignored) {
                droppedCount.incrementAndGet();
            }
        }

        private void appendOnWriterThread(long timestampMs, int level,
                                          String tag, String msg) {
            try {
                String line = timeFormat.format(new Date(timestampMs))
                        + " " + levelChar(level) + "/" + tag + ": " + msg + "\n";
                byte[] bytes = line.getBytes(StandardCharsets.UTF_8);
                if (bytes.length > MAX_FILE_BYTES) {
                    droppedCount.incrementAndGet();
                    return;
                }
                ensureOpenOnWriterThread();
                if (out == null) {
                    droppedCount.incrementAndGet();
                    return;
                }
                if (currentSize > 0 && currentSize + bytes.length > MAX_FILE_BYTES) {
                    long nowMs = System.currentTimeMillis();
                    if (nowMs < rotationBlockedUntilMs) {
                        droppedCount.incrementAndGet();
                        return;
                    }
                    closeStreamOnWriterThread();
                    if (!rotateOnWriterThread()) {
                        rotationBlockedUntilMs = nowMs + ROTATION_RETRY_BACKOFF_MS;
                        rotationFailureCount.incrementAndGet();
                        droppedCount.incrementAndGet();
                        return;
                    }
                    rotationBlockedUntilMs = 0L;
                    ensureOpenOnWriterThread();
                    if (out == null || currentSize + bytes.length > MAX_FILE_BYTES) {
                        closeStreamOnWriterThread();
                        droppedCount.incrementAndGet();
                        return;
                    }
                }
                out.write(bytes);
                currentSize += bytes.length;
            } catch (Throwable ignored) {
                droppedCount.incrementAndGet();
                closeStreamOnWriterThread();
            }
        }

        private String levelChar(int level) {
            switch (level) {
                case android.util.Log.VERBOSE: return "V";
                case android.util.Log.DEBUG: return "D";
                case android.util.Log.INFO: return "I";
                case android.util.Log.WARN: return "W";
                case android.util.Log.ERROR: return "E";
                case android.util.Log.ASSERT: return "A";
                default: return "I";
            }
        }

        private void ensureOpenOnWriterThread() throws Exception {
            if (out != null)
                return;
            File dir = baseFile.getParentFile();
            if (dir != null && !dir.exists())
                dir.mkdirs();
            currentSize = baseFile.isFile() ? baseFile.length() : 0L;
            out = new BufferedOutputStream(
                    new FileOutputStream(baseFile, true), FILE_BUFFER_BYTES);
        }

        private boolean rotateOnWriterThread() {
            if (baseFile == null)
                return false;
            final String path = baseFile.getPath();
            final File[][] moves = new File[ROTATED_SUFFIXES.length][2];
            int moveCount = 0;
            File backup = null;
            try {
                File oldest = new File(path + ROTATED_SUFFIXES[0]);
                if (oldest.exists()) {
                    backup = new File(path + ROTATED_SUFFIXES[0]
                            + ".rotating-" + System.nanoTime());
                    if (backup.exists() || !oldest.renameTo(backup))
                        return false;
                    moves[moveCount][0] = oldest;
                    moves[moveCount][1] = backup;
                    moveCount++;
                }
                for (int i = 1; i < ROTATED_SUFFIXES.length - 1; i++) {
                    File from = new File(path + ROTATED_SUFFIXES[i]);
                    File to = new File(path + ROTATED_SUFFIXES[i - 1]);
                    if (!from.exists())
                        continue;
                    if (!from.renameTo(to)) {
                        rollbackMoves(moves, moveCount);
                        return false;
                    }
                    moves[moveCount][0] = from;
                    moves[moveCount][1] = to;
                    moveCount++;
                }
                File first = new File(path + ROTATED_SUFFIXES[
                        ROTATED_SUFFIXES.length - 2]);
                if (baseFile.exists()) {
                    if (!baseFile.renameTo(first)) {
                        rollbackMoves(moves, moveCount);
                        return false;
                    }
                    moves[moveCount][0] = baseFile;
                    moves[moveCount][1] = first;
                    moveCount++;
                }
                if (baseFile.exists()) {
                    rollbackMoves(moves, moveCount);
                    return false;
                }
                if (backup != null && !backup.delete()) {
                    rollbackMoves(moves, moveCount);
                    return false;
                }
                currentSize = 0L;
                return true;
            } catch (Throwable ignored) {
                rollbackMoves(moves, moveCount);
                return false;
            }
        }

        private void rollbackMoves(File[][] moves, int count) {
            for (int i = count - 1; i >= 0; i--) {
                File from = moves[i][0];
                File to = moves[i][1];
                try {
                    if (to.exists() && !from.exists())
                        to.renameTo(from);
                } catch (Throwable ignored) {
                    // Best effort rollback; never delete existing diagnostics.
                }
            }
        }

        private void flushOnWriterThread() {
            try {
                if (out != null)
                    out.flush();
            } catch (Throwable ignored) {
                closeStreamOnWriterThread();
            }
        }

        private void closeStreamOnWriterThread() {
            OutputStream stream = out;
            out = null;
            currentSize = 0L;
            if (stream == null)
                return;
            try {
                stream.flush();
            } catch (Throwable ignored) {
                // Ignore flush errors while closing.
            }
            try {
                stream.close();
            } catch (Throwable ignored) {
                // Ignore close errors.
            }
        }

        private boolean writeSnapshotOnWriterThread(OutputStream output) {
            try {
                if (out != null)
                    out.flush();
                List<File> recoveredBackups = findRecoveredBackupsOnWriterThread();
                String header = "# Anland diagnostic export"
                        + " snapshot=write-queue-barrier"
                        + " (all logger writes queued before this snapshot"
                        + " have completed)"
                        + " dropped=" + droppedCount.get()
                        + " (DiagnosticFileLog logger drops only:"
                        + " enqueue/write/rotation failures;"
                        + " excludes native drops/throttle suppression,"
                        + " which is only reported by native stop line sup=)"
                        + " rotationFailures=" + rotationFailureCount.get()
                        + " recoveredBackups=" + recoveredBackups.size()
                        + " (crash-leftover .rotating backups copied first"
                        + " in lastModified order; not counted in regular"
                        + " rotation retention limit)"
                        + " retention=" + MAX_FILES + " files x " + MAX_FILE_BYTES + " bytes"
                        + " (total<=" + (MAX_FILES * MAX_FILE_BYTES)
                        + " bytes, regular rotated files only, does not cover"
                        + " recoveredBackups; see rotationFailures)\n";
                output.write(header.getBytes(StandardCharsets.UTF_8));
                byte[] buffer = new byte[EXPORT_BUFFER_BYTES];
                long copied = 0L;
                // Recovered crash leftovers first, oldest lastModified to newest.
                for (File backup : recoveredBackups) {
                    copied += copyFileToOutput(backup, output, buffer);
                }
                // Oldest to newest, so the exported file reads chronologically.
                for (String suffix : ROTATED_SUFFIXES) {
                    File file = suffix.isEmpty()
                            ? baseFile : new File(baseFile.getPath() + suffix);
                    copied += copyFileToOutput(file, output, buffer);
                }
                if (copied == 0L)
                    return false;
                output.flush();
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }

        private List<File> findRecoveredBackupsOnWriterThread() {
            List<File> backups = new ArrayList<>();
            File dir = baseFile.getParentFile();
            File[] files = dir == null ? null : dir.listFiles();
            if (files == null)
                return backups;
            String prefix = baseFile.getName() + ".";
            for (File file : files) {
                if (file == null || !file.isFile())
                    continue;
                String name = file.getName();
                if (name.startsWith(prefix) && name.contains(".rotating-"))
                    backups.add(file);
            }
            Collections.sort(backups, new Comparator<File>() {
                @Override
                public int compare(File a, File b) {
                    int byTime = Long.compare(a.lastModified(), b.lastModified());
                    if (byTime != 0)
                        return byTime;
                    return a.getName().compareTo(b.getName());
                }
            });
            return backups;
        }

        private long copyFileToOutput(File file, OutputStream output,
                                      byte[] buffer) throws Exception {
            if (!file.isFile())
                return 0L;
            long copied = 0L;
            try (InputStream in = new FileInputStream(file)) {
                int read;
                while ((read = in.read(buffer)) != -1) {
                    if (read == 0)
                        continue;
                    output.write(buffer, 0, read);
                    copied += read;
                }
            }
            return copied;
        }
    }
}
