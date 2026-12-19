package com.anland.consumer;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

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
    private static final int MAX_FILES = 4;
    private static final long MAX_FILE_BYTES = 2L * 1024L * 1024L;
    private static final int MAX_QUEUED_TASKS = 4096;
    private static final int EXPORT_BUFFER_BYTES = 8192;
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
        private OutputStream out;
        private long currentSize;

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
            exec.execute(() -> appendOnWriterThread(timestampMs, level, tag, msg));
        }

        private void appendOnWriterThread(long timestampMs, int level,
                                          String tag, String msg) {
            try {
                String line = timeFormat.format(new Date(timestampMs))
                        + " " + levelChar(level) + "/" + tag + ": " + msg + "\n";
                byte[] bytes = line.getBytes(StandardCharsets.UTF_8);
                if (bytes.length > MAX_FILE_BYTES)
                    return;
                ensureOpenOnWriterThread();
                if (out == null)
                    return;
                if (currentSize > 0 && currentSize + bytes.length > MAX_FILE_BYTES) {
                    closeStreamOnWriterThread();
                    if (!rotateOnWriterThread() && !truncateBaseOnWriterThread()) {
                        closeStreamOnWriterThread();
                        return;
                    }
                    ensureOpenOnWriterThread();
                    if (out == null || currentSize + bytes.length > MAX_FILE_BYTES) {
                        closeStreamOnWriterThread();
                        return;
                    }
                }
                out.write(bytes);
                out.flush();
                currentSize += bytes.length;
            } catch (Throwable ignored) {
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
            out = new FileOutputStream(baseFile, true);
        }

        private boolean rotateOnWriterThread() {
            if (baseFile == null)
                return false;
            try {
                File oldest = new File(baseFile.getPath() + ROTATED_SUFFIXES[0]);
                if (oldest.exists() && !oldest.delete())
                    return false;
                for (int i = 1; i < ROTATED_SUFFIXES.length - 1; i++) {
                    File from = new File(baseFile.getPath() + ROTATED_SUFFIXES[i]);
                    File to = new File(baseFile.getPath() + ROTATED_SUFFIXES[i - 1]);
                    if (from.exists() && !from.renameTo(to))
                        return false;
                }
                File first = new File(baseFile.getPath() + ROTATED_SUFFIXES[
                        ROTATED_SUFFIXES.length - 2]);
                if (baseFile.exists() && !baseFile.renameTo(first) && !baseFile.delete())
                    return false;
                currentSize = 0L;
                return !baseFile.exists();
            } catch (Throwable ignored) {
                return false;
            }
        }

        private boolean truncateBaseOnWriterThread() {
            FileOutputStream stream = null;
            try {
                File dir = baseFile.getParentFile();
                if (dir != null && !dir.exists())
                    dir.mkdirs();
                stream = new FileOutputStream(baseFile, false);
                currentSize = 0L;
                return true;
            } catch (Throwable ignored) {
                return false;
            } finally {
                if (stream != null) {
                    try {
                        stream.close();
                    } catch (Throwable ignored) {
                        // Ignore close errors after truncation.
                    }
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
                byte[] buffer = new byte[EXPORT_BUFFER_BYTES];
                long copied = 0L;
                // Oldest to newest, so the exported file reads chronologically.
                for (String suffix : ROTATED_SUFFIXES) {
                    File file = suffix.isEmpty()
                            ? baseFile : new File(baseFile.getPath() + suffix);
                    if (!file.isFile())
                        continue;
                    try (InputStream in = new FileInputStream(file)) {
                        int read;
                        while ((read = in.read(buffer)) != -1) {
                            if (read == 0)
                                continue;
                            output.write(buffer, 0, read);
                            copied += read;
                        }
                    }
                }
                if (copied == 0L)
                    return false;
                output.flush();
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }
    }
}
