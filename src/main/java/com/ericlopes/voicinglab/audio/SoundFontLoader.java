package com.ericlopes.voicinglab.audio;

import com.ericlopes.voicinglab.persistence.AppState;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiChannel;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Soundbank;
import javax.sound.midi.Synthesizer;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Optional validator and loader for external SF2 and DLS soundfonts using the JDK MIDI synthesizer.
 * Kept decoupled so {@link StudioSynthEngine} remains the default zero-latency audio engine.
 */
public final class SoundFontLoader implements AutoCloseable {

    public static final long MIN_FILE_BYTES = 12L;
    public static final long MAX_FILE_BYTES = 256L * 1024L * 1024L;

    private static final int HEADER_BYTES = 12;
    private static final int STREAM_BUFFER_BYTES = 65_536;
    private static final byte[] MAGIC_RIFF = "RIFF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] MAGIC_SFBK = "sfbk".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] MAGIC_DLS = "DLS ".getBytes(StandardCharsets.US_ASCII);

    private Synthesizer synthesizer;
    private MidiChannel primaryChannel;
    private Path loadedPath;

    /**
     * Validates a candidate soundfont path string and returns its canonical real path.
     *
     * @throws IllegalArgumentException if the path, extension, file type, size, or magic header is invalid
     */
    public static Path validatePath(String rawPath) {
        return validatePath(resolveAndCheckString(rawPath));
    }

    private static Path resolveAndCheckString(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            throw new IllegalArgumentException("SoundFont path must not be null or blank");
        }
        if (rawPath.length() > AppState.MAX_SOUNDFONT_PATH_LENGTH) {
            throw new IllegalArgumentException("SoundFont path exceeds maximum allowed length");
        }
        if (rawPath.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("SoundFont path contains illegal null character");
        }
        if (isUncPath(rawPath)) {
            throw new IllegalArgumentException("SoundFont UNC paths are not allowed");
        }
        String trimmed = rawPath.trim();
        if (trimmed.isEmpty() || isUncPath(trimmed)) {
            throw new IllegalArgumentException("SoundFont UNC paths are not allowed");
        }
        final Path parsed;
        try {
            parsed = Path.of(trimmed);
        } catch (InvalidPathException ex) {
            throw new IllegalArgumentException("SoundFont path is malformed", ex);
        }
        return resolveAndCheckMetadata(parsed);
    }

    /**
     * Validates a candidate soundfont path and returns its canonical real path.
     *
     * @throws IllegalArgumentException if the path, extension, file type, size, or magic header is invalid
     */
    public static Path validatePath(Path path) {
        Path realPath = resolveAndCheckMetadata(path);
        boolean isSf2 = isSf2File(realPath);
        try (InputStream in = Files.newInputStream(realPath, LinkOption.NOFOLLOW_LINKS)) {
            validateHeader(in, isSf2);
        } catch (IOException | SecurityException ex) {
            throw new IllegalArgumentException("Unable to read SoundFont header", ex);
        }
        return realPath;
    }

    /**
     * Validates and loads a soundfont file, preserving any previously loaded synthesizer if loading fails.
     */
    public synchronized void load(String rawPath) throws IOException {
        Path validPath = resolveAndCheckString(rawPath);
        loadValidated(validPath);
    }

    /**
     * Validates and loads a soundfont file, preserving any previously loaded synthesizer if loading fails.
     */
    public synchronized void load(Path path) throws IOException {
        Path validPath = resolveAndCheckMetadata(path);
        loadValidated(validPath);
    }

    private void loadValidated(Path validPath) throws IOException {
        boolean isSf2 = isSf2File(validPath);
        Synthesizer newSynth = null;
        try (BufferedInputStream bis = new BufferedInputStream(
                Files.newInputStream(validPath, LinkOption.NOFOLLOW_LINKS), STREAM_BUFFER_BYTES)) {
            long size = Files.size(validPath);
            if (size < MIN_FILE_BYTES || size > MAX_FILE_BYTES) {
                throw new IllegalArgumentException("SoundFont file size out of allowed range (12 bytes to 256 MB)");
            }
            bis.mark(16);
            validateHeader(bis, isSf2);
            bis.reset();

            Soundbank soundbank = MidiSystem.getSoundbank(bis);
            newSynth = MidiSystem.getSynthesizer();
            newSynth.open();
            boolean loaded = newSynth.loadAllInstruments(soundbank);
            if (!loaded) {
                throw new IOException("Synthesizer failed to load instruments from soundfont");
            }
            MidiChannel[] channels = newSynth.getChannels();
            MidiChannel firstChannel = (channels != null && channels.length > 0) ? channels[0] : null;

            // Only replace the previously working synthesizer once the new one is completely ready.
            unload();
            this.synthesizer = newSynth;
            this.primaryChannel = firstChannel;
            this.loadedPath = validPath;
            newSynth = null;
        } catch (OutOfMemoryError err) {
            throw new IOException("SoundFont excede a memória disponível.", err);
        } catch (InvalidMidiDataException | MidiUnavailableException | SecurityException ex) {
            throw new IOException("Failed to load SoundFont: " + ex.getMessage(), ex);
        } finally {
            if (newSynth != null) {
                try {
                    newSynth.close();
                } catch (RuntimeException ignored) {
                    // Ignore cleanup error after load failure.
                }
            }
        }
    }

    public synchronized void playNote(int midi, int velocity) {
        if (synthesizer == null || !synthesizer.isOpen() || primaryChannel == null) {
            return;
        }
        int clampedMidi = clamp(midi, 0, 127);
        int clampedVel = clamp(velocity, 0, 127);
        primaryChannel.noteOn(clampedMidi, clampedVel);
    }

    public synchronized void noteOff(int midi) {
        if (synthesizer == null || !synthesizer.isOpen() || primaryChannel == null) {
            return;
        }
        int clampedMidi = clamp(midi, 0, 127);
        primaryChannel.noteOff(clampedMidi);
    }

    public synchronized boolean isLoaded() {
        return synthesizer != null && synthesizer.isOpen();
    }

    public synchronized Path getLoadedPath() {
        return loadedPath;
    }

    public synchronized void unload() {
        if (synthesizer != null) {
            try {
                MidiChannel[] channels = synthesizer.getChannels();
                if (channels != null) {
                    for (MidiChannel channel : channels) {
                        if (channel != null) {
                            channel.allNotesOff();
                        }
                    }
                }
                synthesizer.close();
            } catch (RuntimeException ignored) {
                // Ignore shutdown failures.
            } finally {
                synthesizer = null;
                primaryChannel = null;
                loadedPath = null;
            }
        } else {
            primaryChannel = null;
            loadedPath = null;
        }
    }

    @Override
    public synchronized void close() {
        unload();
    }

    private static Path resolveAndCheckMetadata(Path path) {
        if (path == null) {
            throw new IllegalArgumentException("SoundFont path must not be null");
        }
        String rawText = path.toString();
        if (rawText.isBlank() || rawText.length() > AppState.MAX_SOUNDFONT_PATH_LENGTH
                || rawText.indexOf('\0') >= 0 || isUncPath(rawText)) {
            throw new IllegalArgumentException("SoundFont path is invalid");
        }

        final Path realPath;
        try {
            realPath = path.toAbsolutePath().normalize().toRealPath(LinkOption.NOFOLLOW_LINKS);
        } catch (IOException | SecurityException ex) {
            throw new IllegalArgumentException("SoundFont file does not exist or cannot be resolved", ex);
        }

        if (!Files.isRegularFile(realPath, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalArgumentException("SoundFont path is not a regular file");
        }
        if (!Files.isReadable(realPath)) {
            throw new IllegalArgumentException("SoundFont file is not readable");
        }

        Path fileName = realPath.getFileName();
        if (fileName == null) {
            throw new IllegalArgumentException("SoundFont path has no file name");
        }
        String lowerName = fileName.toString().toLowerCase(Locale.ROOT);
        if (!lowerName.endsWith(".sf2") && !lowerName.endsWith(".dls")) {
            throw new IllegalArgumentException("Unsupported soundfont extension; allowed: .sf2, .dls");
        }

        long size;
        try {
            size = Files.size(realPath);
        } catch (IOException | SecurityException ex) {
            throw new IllegalArgumentException("Unable to determine SoundFont file size", ex);
        }
        if (size < MIN_FILE_BYTES || size > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("SoundFont file size out of allowed range (12 bytes to 256 MB)");
        }
        return realPath;
    }

    private static boolean isSf2File(Path path) {
        Path fileName = path.getFileName();
        return fileName != null && fileName.toString().toLowerCase(Locale.ROOT).endsWith(".sf2");
    }

    private static boolean isUncPath(String text) {
        return text.startsWith("\\\\") || text.startsWith("//");
    }

    private static void validateHeader(InputStream in, boolean isSf2) throws IOException {
        byte[] header = new byte[HEADER_BYTES];
        int offset = 0;
        while (offset < HEADER_BYTES) {
            int read = in.read(header, offset, HEADER_BYTES - offset);
            if (read < 0) {
                throw new IllegalArgumentException("SoundFont file header is truncated");
            }
            offset += read;
        }
        if (!matches(header, 0, MAGIC_RIFF)) {
            throw new IllegalArgumentException("Invalid SoundFont header: missing RIFF signature");
        }
        boolean validForm = isSf2
                ? matches(header, 8, MAGIC_SFBK)
                : matches(header, 8, MAGIC_DLS);
        if (!validForm) {
            throw new IllegalArgumentException("Invalid SoundFont header signature for extension");
        }
    }

    private static boolean matches(byte[] data, int offset, byte[] magic) {
        if (offset + magic.length > data.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (data[offset + i] != magic[i]) {
                return false;
            }
        }
        return true;
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        return Math.min(value, max);
    }
}
