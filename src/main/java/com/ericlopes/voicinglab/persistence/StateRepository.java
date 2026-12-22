package com.ericlopes.voicinglab.persistence;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Objects;

/**
 * Atomic JSON repository for {@link AppState} with strict size validation and safe fallbacks.
 */
public final class StateRepository {

    public static final long MAX_STATE_BYTES = 1_048_576L;
    private static final int READ_BUFFER_SIZE = 8192;

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private final Path path;

    public StateRepository() {
        this(defaultStatePath());
    }

    private static Path defaultStatePath() {
        String home = System.getProperty("user.home");
        Path base = (home == null || home.isBlank()) ? Path.of(".") : Path.of(home);
        return base.resolve(".voicing-lab").resolve("state.json");
    }

    public StateRepository(Path path) {
        this.path = Objects.requireNonNull(path, "path must not be null").toAbsolutePath().normalize();
    }

    public Path getPath() {
        return path;
    }

    /**
     * Loads and sanitizes the persisted state, returning defaults if the file is missing,
     * oversized, unreadable, or malformed.
     */
    public AppState load() {
        AppState defaults = new AppState();
        defaults.sanitize();
        try {
            if (!Files.exists(path, LinkOption.NOFOLLOW_LINKS)
                    || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                return defaults;
            }
            long fileSize = Files.size(path);
            if (fileSize <= 0L || fileSize > MAX_STATE_BYTES) {
                return defaults;
            }
            byte[] bytes = readBounded(path, (int) MAX_STATE_BYTES);
            if (bytes == null || bytes.length == 0) {
                return defaults;
            }
            String json = new String(bytes, StandardCharsets.UTF_8);
            AppState loaded = GSON.fromJson(json, AppState.class);
            if (loaded == null) {
                return defaults;
            }
            loaded.sanitize();
            return loaded;
        } catch (JsonParseException | IllegalStateException | IOException | SecurityException ex) {
            return defaults;
        }
    }

    /**
     * Sanitizes a copy of {@code state} and persists it atomically as UTF-8 JSON.
     */
    public synchronized void save(AppState state) throws IOException {
        AppState copy = state == null ? new AppState() : state.copy();
        copy.sanitize();

        byte[] payload = GSON.toJson(copy).getBytes(StandardCharsets.UTF_8);
        if (payload.length > MAX_STATE_BYTES) {
            throw new IOException("Serialized state exceeds maximum allowed size of " + MAX_STATE_BYTES + " bytes");
        }

        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        } else {
            throw new IOException("State path has no parent directory: " + path);
        }

        Path tmpFile = Files.createTempFile(parent, "state-", ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(
                    tmpFile,
                    StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING)) {
                ByteBuffer buffer = ByteBuffer.wrap(payload);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.force(true);
            }
            moveAtomically(tmpFile, path);
        } catch (IOException | RuntimeException ex) {
            try {
                Files.deleteIfExists(tmpFile);
            } catch (IOException suppressed) {
                ex.addSuppressed(suppressed);
            }
            throw ex;
        }
    }

    private static void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static byte[] readBounded(Path file, int maxBytes) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(Math.min(maxBytes, READ_BUFFER_SIZE));
        byte[] buf = new byte[READ_BUFFER_SIZE];
        int total = 0;
        try (InputStream in = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            int read;
            while ((read = in.read(buf)) != -1) {
                if (read > maxBytes - total) {
                    return null;
                }
                out.write(buf, 0, read);
                total += read;
            }
        }
        return out.toByteArray();
    }
}
