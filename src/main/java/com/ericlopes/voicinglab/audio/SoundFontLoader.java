package com.ericlopes.voicinglab.audio;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MidiChannel;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Soundbank;
import javax.sound.midi.Synthesizer;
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
    public static final long MAX_FILE_BYTES = 512L * 1024L * 1024L;

    private static final int HEADER_BYTES = 12;
    private static final byte[] MAGIC_RIFF = "RIFF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] MAGIC_SFBK = "sfbk".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] MAGIC_DLS = "DLS ".getBytes(StandardCharsets.US_ASCII);

    private Synthesizer synthesizer;
    private Path loadedPath;

    /**
     * Validates a candidate soundfont path string and returns its canonical real path.
     *
     * @throws IllegalArgumentException if the path, extension, file type, size, or magic header is invalid
     */
    public static Path validatePath(String rawPath) {
        if (rawPath == null || rawPath.isBlank()) {
            throw new IllegalArgumentException("SoundFont path must not be null or blank");
        }
        if (rawPath.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("SoundFont path contains illegal null character");
        }
        final Path parsed;
        try {
            parsed = Path.of(rawPath.trim());
        } catch (InvalidPathException ex) {
            throw new IllegalArgumentException("SoundFont path is malformed", ex);
        }
        return validatePath(parsed);
    }

    /**
     * Validates a candidate soundfont path and returns its canonical real path.
     *
     * @throws IllegalArgumentException if the path, extension, file type, size, or magic header is invalid
     */
    public static Path validatePath(Path path) {
        if (path == null) {
            throw new IllegalArgumentException("SoundFont path must not be null");
        }
        String rawText = path.toString();
        if (rawText.isBlank() || rawText.indexOf('\0') >= 0) {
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
        boolean isSf2 = lowerName.endsWith(".sf2");
        boolean isDls = lowerName.endsWith(".dls");
        if (!isSf2 && !isDls) {
            throw new IllegalArgumentException("Unsupported soundfont extension; allowed: .sf2, .dls");
        }

        long size;
        try {
            size = Files.size(realPath);
        } catch (IOException | SecurityException ex) {
            throw new IllegalArgumentException("Unable to determine SoundFont file size", ex);
        }
        if (size < MIN_FILE_BYTES || size > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("SoundFont file size out of allowed range (12 bytes to 512 MB)");
        }

        byte[] header = new byte[HEADER_BYTES];
        try (InputStream in = Files.newInputStream(realPath, LinkOption.NOFOLLOW_LINKS)) {
            int offset = 0;
            while (offset < HEADER_BYTES) {
                int read = in.read(header, offset, HEADER_BYTES - offset);
                if (read < 0) {
                    throw new IllegalArgumentException("SoundFont file header is truncated");
                }
                offset += read;
            }
        } catch (IOException | SecurityException ex) {
            throw new IllegalArgumentException("Unable to read SoundFont header", ex);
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
        return realPath;
    }

    /**
     * Validates and loads a soundfont file, closing any previously opened synthesizer first.
     */
    public synchronized void load(String rawPath) throws IOException {
        Path validPath = validatePath(rawPath);
        loadValidated(validPath);
    }

    /**
     * Validates and loads a soundfont file, closing any previously opened synthesizer first.
     */
    public synchronized void load(Path path) throws IOException {
        Path validPath = validatePath(path);
        loadValidated(validPath);
    }

    private void loadValidated(Path validPath) throws IOException {
        unload();

        Synthesizer newSynth = null;
        try {
            Soundbank soundbank = MidiSystem.getSoundbank(validPath.toFile());
            newSynth = MidiSystem.getSynthesizer();
            newSynth.open();
            boolean loaded = newSynth.loadAllInstruments(soundbank);
            if (!loaded) {
                throw new IOException("Synthesizer failed to load instruments from soundfont");
            }
            this.synthesizer = newSynth;
            this.loadedPath = validPath;
            newSynth = null;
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
        if (synthesizer == null || !synthesizer.isOpen()) {
            return;
        }
        int clampedMidi = clamp(midi, 0, 127);
        int clampedVel = clamp(velocity, 0, 127);
        MidiChannel[] channels = synthesizer.getChannels();
        if (channels != null && channels.length > 0 && channels[0] != null) {
            channels[0].noteOn(clampedMidi, clampedVel);
        }
    }

    public synchronized void noteOff(int midi) {
        if (synthesizer == null || !synthesizer.isOpen()) {
            return;
        }
        int clampedMidi = clamp(midi, 0, 127);
        MidiChannel[] channels = synthesizer.getChannels();
        if (channels != null && channels.length > 0 && channels[0] != null) {
            channels[0].noteOff(clampedMidi);
        }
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
                loadedPath = null;
            }
        } else {
            loadedPath = null;
        }
    }

    @Override
    public synchronized void close() {
        unload();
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
