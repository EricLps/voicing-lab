package com.ericlopes.voicinglab.audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Low-latency, zero-allocation software synthesizer with pre-allocated voice pool,
 * lock-free MPSC event queue, clean musical timbres, and stereo Schroeder reverb.
 */
public final class StudioSynthEngine implements AudioEngine {

    /** Sample rate used when none is asked for; the delays tuned for it scale with any other rate. */
    public static final int SAMPLE_RATE = 44_100;
    public static final int MIN_SAMPLE_RATE = 22_050;
    public static final int MAX_SAMPLE_RATE = 192_000;
    public static final int CHANNELS = 2;
    public static final int BLOCK_FRAMES = 256;
    public static final int MIN_BLOCK_FRAMES = 32;
    public static final int MAX_BLOCK_FRAMES = 2_048;
    /** How many blocks the Java Sound line holds ahead of the speakers. */
    public static final int DEFAULT_LINE_BLOCKS = 8;
    public static final int MIN_LINE_BLOCKS = 2;
    public static final int MAX_LINE_BLOCKS = 16;
    public static final int MAX_VOICES = 48;
    /** Loudness of a note when nothing says how hard the key was hit. */
    public static final float DEFAULT_NOTE_VELOCITY = 0.72f;
    public static final int DEFAULT_REVERB_PERCENT = 20;
    public static final int MIN_REVERB_PERCENT = 0;
    public static final int MAX_REVERB_PERCENT = 70;

    private static final int QUEUE_CAPACITY = 256;
    private static final int QUEUE_MASK = QUEUE_CAPACITY - 1;
    private static final int BYTES_PER_FRAME = CHANNELS * 2;
    private static final long THREAD_JOIN_TIMEOUT_MS = 1_500L;

    private static final double TWO_PI = Math.PI * 2.0;
    private static final double PAD_DETUNE_UP = Math.pow(2.0, 4.0 / 1200.0);
    private static final double PAD_DETUNE_DOWN = Math.pow(2.0, -4.0 / 1200.0);
    private static final float DENORMAL_EPS = 1e-18f;
    private static final float IDLE_ENERGY_EPS = 1e-6f;
    private static final float MASTER_GAIN = 0.62f;

    private static final double[] MIDI_FREQ_LUT = new double[128];
    private static final float[] PAN_GAIN_L = new float[128];
    private static final float[] PAN_GAIN_R = new float[128];

    static {
        for (int midi = 0; midi < 128; midi++) {
            MIDI_FREQ_LUT[midi] = 440.0 * Math.pow(2.0, (midi - 69) / 12.0);
            float pan = clampFloat((midi - 60) / 48.0f, -0.40f, 0.40f);
            PAN_GAIN_L[midi] = (float) Math.sqrt(0.5f * (1.0f - pan));
            PAN_GAIN_R[midi] = (float) Math.sqrt(0.5f * (1.0f + pan));
        }
    }

    private static final int EVENT_NOTE = 1;
    private static final int EVENT_CLICK = 2;

    private static final int[] SUCCESS_CHIME_MIDIS = {72, 79, 83, 86};
    private static final float[] SUCCESS_CHIME_VELOCITIES = {0.46f, 0.44f, 0.42f, 0.48f};

    private static final int[] COMB_LENGTHS_L = {1557, 1617, 1491, 1422};
    private static final int[] COMB_LENGTHS_R = {1580, 1640, 1514, 1445};
    private static final int[] ALLPASS_LENGTHS_L = {556, 441};
    private static final int[] ALLPASS_LENGTHS_R = {579, 464};
    private static final float COMB_FEEDBACK = 0.79f;
    private static final float COMB_DAMP = 0.28f;
    private static final float ALLPASS_FEEDBACK = 0.50f;
    private static final float REVERB_WET_SCALE = 0.58f;

    private static final double ARPEGGIO_STEP_SEC = 0.028;
    private static final double CHIME_STEP_SEC = 0.055;

    private final int sampleRate;
    private final int blockFrames;
    private final int lineBufferBytes;
    private final double invSampleRate;
    private final double harmonicGuardHz;
    private final float maxSafeLowpassHz;
    private final int reverbIdleThresholdSamples;

    private final NoteEvent[] eventQueue;
    private final AtomicInteger writePos = new AtomicInteger(0);
    private int readPos = 0;

    private final SynthVoice[] voices;
    private final StereoReverb reverb;
    private final float[] mixL;
    private final float[] mixR;
    private final byte[] pcmBytes;

    private volatile Timbre timbre = Timbre.PIANO;
    private volatile int reverbPercent = DEFAULT_REVERB_PERCENT;
    private volatile boolean running;
    private volatile boolean closed;
    private volatile boolean hardwareAvailable;

    private Thread audioThread;
    private volatile SourceDataLine dataLine;
    private int reverbSilentSamples;
    private volatile int queuedFramesAtLastWrite;

    public StudioSynthEngine() {
        this(SAMPLE_RATE, BLOCK_FRAMES, DEFAULT_LINE_BLOCKS);
    }

    /**
     * @param sampleRate  frames per second the synthesizer renders and the line is opened with
     * @param blockFrames frames rendered per step; also the smallest time a new note can wait
     * @param lineBlocks  blocks the output line may hold ahead of the speakers (its latency)
     */
    public StudioSynthEngine(int sampleRate, int blockFrames, int lineBlocks) {
        if (sampleRate < MIN_SAMPLE_RATE || sampleRate > MAX_SAMPLE_RATE) {
            throw new IllegalArgumentException("Unsupported sample rate: " + sampleRate);
        }
        if (blockFrames < MIN_BLOCK_FRAMES || blockFrames > MAX_BLOCK_FRAMES) {
            throw new IllegalArgumentException("Unsupported block size: " + blockFrames);
        }
        if (lineBlocks < MIN_LINE_BLOCKS || lineBlocks > MAX_LINE_BLOCKS) {
            throw new IllegalArgumentException("Unsupported line size: " + lineBlocks);
        }
        this.sampleRate = sampleRate;
        this.blockFrames = blockFrames;
        this.lineBufferBytes = blockFrames * BYTES_PER_FRAME * lineBlocks;
        this.invSampleRate = 1.0 / sampleRate;
        this.harmonicGuardHz = sampleRate * 0.5 * 0.90;
        this.maxSafeLowpassHz = (float) (sampleRate * 0.42);
        this.reverbIdleThresholdSamples = sampleRate * 2;
        this.reverbSilentSamples = reverbIdleThresholdSamples;
        this.eventQueue = new NoteEvent[QUEUE_CAPACITY];
        for (int i = 0; i < QUEUE_CAPACITY; i++) {
            this.eventQueue[i] = new NoteEvent(i);
        }
        this.voices = new SynthVoice[MAX_VOICES];
        for (int i = 0; i < MAX_VOICES; i++) {
            this.voices[i] = new SynthVoice();
        }
        this.reverb = new StereoReverb(sampleRate);
        this.mixL = new float[blockFrames];
        this.mixR = new float[blockFrames];
        this.pcmBytes = new byte[blockFrames * BYTES_PER_FRAME];
    }

    /**
     * Loudness for a MIDI velocity from 1 to 127. Velocity 94, the strength the screen gives its
     * own notes, maps to {@link #DEFAULT_NOTE_VELOCITY}; harder keys get louder and brighter.
     */
    public static float gainForMidiVelocity(int midiVelocity) {
        int clamped = clampInt(midiVelocity, 1, 127);
        double gain = DEFAULT_NOTE_VELOCITY * Math.pow(clamped / 94.0, 0.8);
        return clampFloat((float) gain, 0.04f, 1.0f);
    }

    public int getSampleRate() {
        return sampleRate;
    }

    public int getBlockFrames() {
        return blockFrames;
    }

    /**
     * Rough time between a note being asked for and the end of the block that holds it, counting
     * what the line still has to play first. It is a software-side estimate measured from the
     * fullness of the line, not a loopback measurement, so the output device adds to it.
     */
    public double estimatedLatencyMillis() {
        int queued = queuedFramesAtLastWrite;
        if (queued <= 0) {
            queued = lineBufferBytes / BYTES_PER_FRAME - blockFrames;
        }
        return (queued + blockFrames) * 1000.0 / sampleRate;
    }

    @Override
    public synchronized void start() {
        if (closed || running) {
            return;
        }
        AudioFormat format = new AudioFormat(sampleRate, 16, CHANNELS, true, false);
        SourceDataLine openedLine = null;
        boolean started = false;
        try {
            openedLine = AudioSystem.getSourceDataLine(format);
            openedLine.open(format, lineBufferBytes);
            openedLine.start();

            dataLine = openedLine;
            hardwareAvailable = true;
            running = true;

            Thread thread = new Thread(this::audioLoop, "voicing-lab-audio");
            thread.setDaemon(true);
            thread.setPriority(Math.min(Thread.MAX_PRIORITY, Thread.NORM_PRIORITY + 2));
            audioThread = thread;
            thread.start();
            started = true;
        } catch (LineUnavailableException | SecurityException | IllegalArgumentException ex) {
            hardwareAvailable = false;
            running = false;
            audioThread = null;
            if (dataLine == openedLine) {
                dataLine = null;
            }
            return;
        } finally {
            if (!started && openedLine != null) {
                running = false;
                hardwareAvailable = false;
                audioThread = null;
                if (dataLine == openedLine) {
                    dataLine = null;
                }
                closeLineQuietly(openedLine);
            }
        }
    }

    @Override
    public void playNote(int midi, double durationSec) {
        playNote(midi, durationSec, DEFAULT_NOTE_VELOCITY);
    }

    @Override
    public void playNote(int midi, double durationSec, float velocity) {
        if (closed) {
            return;
        }
        enqueueNote(midi, durationSec, velocity, timbre, 0);
    }

    @Override
    public void playChord(int[] midis, double durationSec, boolean arpeggio) {
        if (closed || midis == null || midis.length == 0) {
            return;
        }
        Timbre currentTimbre = timbre;
        int noteCount = midis.length;
        float velocity = chordVelocity(noteCount);
        int stepSamples = arpeggio ? (int) (ARPEGGIO_STEP_SEC * sampleRate) : 0;

        int delayIndex = 0;
        for (int midi : midis) {
            if (midi >= 0 && midi <= 127) {
                enqueueNote(midi, durationSec, velocity, currentTimbre, delayIndex * stepSamples);
                delayIndex++;
            }
        }
    }

    @Override
    public void playClick(boolean downbeat) {
        if (closed) {
            return;
        }
        enqueueClick(downbeat);
    }

    @Override
    public void playSuccessChime() {
        if (closed) {
            return;
        }
        int stepSamples = (int) (CHIME_STEP_SEC * sampleRate);
        for (int i = 0; i < SUCCESS_CHIME_MIDIS.length; i++) {
            enqueueNote(
                    SUCCESS_CHIME_MIDIS[i],
                    0.75,
                    SUCCESS_CHIME_VELOCITIES[i],
                    Timbre.RHODES,
                    i * stepSamples
            );
        }
    }

    /**
     * Enqueues a note immediately with zero delay for deterministic synthesis and tests.
     */
    public void enqueueNoteImmediate(int midi, double durationSec, float velocity, Timbre noteTimbre) {
        if (closed) {
            return;
        }
        enqueueNote(midi, durationSec, velocity, noteTimbre == null ? timbre : noteTimbre, 0);
    }

    @Override
    public void setTimbre(Timbre timbre) {
        if (timbre != null) {
            this.timbre = timbre;
        }
    }

    @Override
    public Timbre getTimbre() {
        return timbre;
    }

    @Override
    public void setReverbPercent(int percent) {
        this.reverbPercent = clampInt(percent, MIN_REVERB_PERCENT, MAX_REVERB_PERCENT);
    }

    @Override
    public int getReverbPercent() {
        return reverbPercent;
    }

    @Override
    public boolean isHardwareAvailable() {
        return hardwareAvailable;
    }

    /**
     * Renders a stereo block of floating-point samples into the caller-provided buffers.
     * Performs zero heap allocations. Must be called by a single consumer thread (either
     * the internal audio thread or offline tests when {@link #start()} is not running).
     */
    public void renderBlock(float[] left, float[] right, int frames) {
        if (left == null || right == null) {
            throw new IllegalArgumentException("Output buffers must not be null");
        }
        if (frames < 0 || frames > left.length || frames > right.length) {
            throw new IllegalArgumentException("Invalid frame count: " + frames);
        }
        if (frames == 0) {
            return;
        }

        drainEvents();

        for (int i = 0; i < frames; i++) {
            left[i] = 0.0f;
            right[i] = 0.0f;
        }

        int activeVoiceCount = 0;
        for (int v = 0; v < MAX_VOICES; v++) {
            SynthVoice voice = voices[v];
            if (!voice.active) {
                continue;
            }
            activeVoiceCount++;
            int startFrame = 0;
            if (voice.delaySamples > 0) {
                if (voice.delaySamples >= frames) {
                    voice.delaySamples -= frames;
                    continue;
                }
                startFrame = voice.delaySamples;
                voice.delaySamples = 0;
            }
            for (int i = startFrame; i < frames; i++) {
                float sample = voice.nextSample();
                left[i] += sample * voice.gainL;
                right[i] += sample * voice.gainR;
                if (!voice.active) {
                    break;
                }
            }
        }

        if (activeVoiceCount == 0 && reverbSilentSamples >= reverbIdleThresholdSamples) {
            return;
        }

        float wet = (reverbPercent / 100.0f) * REVERB_WET_SCALE;
        boolean hasEnergy = activeVoiceCount > 0;
        for (int i = 0; i < frames; i++) {
            float dryL = sanitizeFinite(left[i]);
            float dryR = sanitizeFinite(right[i]);

            float outL;
            float outR;
            if (wet > 0.0f) {
                reverb.process(dryL, dryR);
                float rvL = reverb.outL;
                float rvR = reverb.outR;
                if (!hasEnergy && (Math.abs(rvL) > IDLE_ENERGY_EPS || Math.abs(rvR) > IDLE_ENERGY_EPS)) {
                    hasEnergy = true;
                }
                outL = dryL + rvL * wet;
                outR = dryR + rvR * wet;
            } else {
                outL = dryL;
                outR = dryR;
            }

            if (!hasEnergy && (Math.abs(dryL) > IDLE_ENERGY_EPS || Math.abs(dryR) > IDLE_ENERGY_EPS)) {
                hasEnergy = true;
            }

            left[i] = softLimit(outL * MASTER_GAIN);
            right[i] = softLimit(outR * MASTER_GAIN);
        }

        if (hasEnergy) {
            reverbSilentSamples = 0;
        } else if (reverbSilentSamples < reverbIdleThresholdSamples) {
            reverbSilentSamples = Math.min(reverbIdleThresholdSamples, reverbSilentSamples + frames);
        }
    }

    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        running = false;
        hardwareAvailable = false;

        SourceDataLine lineToClose = dataLine;
        dataLine = null;
        if (lineToClose != null) {
            try {
                lineToClose.stop();
                lineToClose.flush();
            } catch (RuntimeException ignored) {
                // Ignore line stop failure during shutdown.
            }
        }

        Thread threadToJoin = audioThread;
        audioThread = null;
        if (threadToJoin != null && threadToJoin != Thread.currentThread()) {
            threadToJoin.interrupt();
            try {
                threadToJoin.join(THREAD_JOIN_TIMEOUT_MS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }

        if (lineToClose != null) {
            closeLineQuietly(lineToClose);
        }
    }

    private void audioLoop() {
        SourceDataLine line = dataLine;
        int zeroWrites = 0;
        try {
            while (running) {
                line = dataLine;
                if (line == null || !line.isOpen()) {
                    break;
                }
                renderBlock(mixL, mixR, blockFrames);
                encodePcm16StereoLE(mixL, mixR, pcmBytes, blockFrames);
                try {
                    queuedFramesAtLastWrite = (line.getBufferSize() - line.available()) / BYTES_PER_FRAME;
                    int written = line.write(pcmBytes, 0, pcmBytes.length);
                    if (written < 0) {
                        break;
                    }
                    if (written == 0) {
                        if (!line.isOpen()) {
                            break;
                        }
                        zeroWrites++;
                        if (zeroWrites >= 4) {
                            Thread.onSpinWait();
                            Thread.yield();
                            zeroWrites = 0;
                        }
                    } else {
                        zeroWrites = 0;
                    }
                } catch (IllegalArgumentException | IllegalStateException ex) {
                    break;
                }
            }
        } finally {
            hardwareAvailable = false;
            running = false;
            if (line != null && line == dataLine) {
                dataLine = null;
                closeLineQuietly(line);
            }
        }
    }

    private static void encodePcm16StereoLE(float[] left, float[] right, byte[] out, int frames) {
        int byteIdx = 0;
        for (int i = 0; i < frames; i++) {
            int sL = floatToPcm16(left[i]);
            out[byteIdx++] = (byte) (sL & 0xFF);
            out[byteIdx++] = (byte) ((sL >>> 8) & 0xFF);

            int sR = floatToPcm16(right[i]);
            out[byteIdx++] = (byte) (sR & 0xFF);
            out[byteIdx++] = (byte) ((sR >>> 8) & 0xFF);
        }
    }

    private static int floatToPcm16(float sample) {
        float scaled = sample * 32767.0f;
        if (scaled >= 32767.0f) {
            return 32767;
        }
        if (scaled <= -32767.0f) {
            return -32767;
        }
        return scaled >= 0.0f ? (int) (scaled + 0.5f) : (int) (scaled - 0.5f);
    }

    private void enqueueNote(int midi, double durationSec, float velocity, Timbre noteTimbre, int delaySamples) {
        int clampedMidi = clampInt(midi, 12, 108);
        double clampedDur = clampDouble(durationSec, 0.03, 10.0);
        float clampedVel = clampFloat(velocity, 0.02f, 1.0f);
        int clampedDelay = Math.max(0, delaySamples);
        int durSamples = Math.max(1, (int) Math.round(clampedDur * sampleRate));

        NoteEvent slot = claimWriteSlot();
        if (slot == null) {
            return;
        }
        slot.type = EVENT_NOTE;
        slot.midi = clampedMidi;
        slot.durationSamples = durSamples;
        slot.velocity = clampedVel;
        slot.timbre = noteTimbre == null ? Timbre.PIANO : noteTimbre;
        slot.delaySamples = clampedDelay;
        slot.downbeat = false;
        slot.sequence.set(slot.claimedPos + 1);
    }

    private void enqueueClick(boolean downbeat) {
        NoteEvent slot = claimWriteSlot();
        if (slot == null) {
            return;
        }
        slot.type = EVENT_CLICK;
        slot.midi = 0;
        slot.durationSamples = downbeat ? (int) (0.045 * sampleRate) : (int) (0.036 * sampleRate);
        slot.velocity = downbeat ? 0.42f : 0.28f;
        slot.timbre = Timbre.PIANO;
        slot.delaySamples = 0;
        slot.downbeat = downbeat;
        slot.sequence.set(slot.claimedPos + 1);
    }

    private NoteEvent claimWriteSlot() {
        while (true) {
            int pos = writePos.get();
            NoteEvent slot = eventQueue[pos & QUEUE_MASK];
            int seq = slot.sequence.get();
            int diff = seq - pos;
            if (diff == 0) {
                if (writePos.compareAndSet(pos, pos + 1)) {
                    slot.claimedPos = pos;
                    return slot;
                }
            } else if (diff < 0) {
                // Queue is full; drop event rather than blocking or allocating.
                return null;
            }
            // Another producer claimed pos; retry.
        }
    }

    private void drainEvents() {
        while (true) {
            NoteEvent slot = eventQueue[readPos & QUEUE_MASK];
            int seq = slot.sequence.get();
            int diff = seq - (readPos + 1);
            if (diff != 0) {
                break;
            }
            SynthVoice voice = allocateVoice();
            if (slot.type == EVENT_CLICK) {
                voice.triggerClick(slot.downbeat, slot.velocity, slot.durationSamples);
            } else {
                voice.triggerNote(slot.midi, slot.durationSamples, slot.velocity, slot.timbre, slot.delaySamples);
            }
            slot.sequence.set(readPos + QUEUE_CAPACITY);
            readPos++;
        }
    }

    private SynthVoice allocateVoice() {
        // Single pass: return first inactive voice, or track quietest/oldest sounding voice to steal.
        int bestIndex = 0;
        float bestScore = Float.POSITIVE_INFINITY;
        boolean foundSounding = false;

        for (int i = 0; i < MAX_VOICES; i++) {
            SynthVoice candidate = voices[i];
            if (!candidate.active) {
                return candidate;
            }
            boolean sounding = candidate.delaySamples == 0;
            if (sounding && !foundSounding) {
                foundSounding = true;
                bestIndex = i;
                bestScore = candidate.stealScore();
            } else if (sounding == foundSounding) {
                float score = candidate.stealScore();
                if (score < bestScore) {
                    bestScore = score;
                    bestIndex = i;
                }
            }
        }
        return voices[bestIndex];
    }

    private static float chordVelocity(int noteCount) {
        if (noteCount <= 1) {
            return 0.72f;
        }
        float scaled = 0.72f / (float) Math.sqrt(noteCount * 0.62);
        return clampFloat(scaled, 0.34f, 0.66f);
    }

    private static float softLimit(float x) {
        float limited = fastTanh(x);
        if (limited > 1.0f) {
            return 1.0f;
        }
        if (limited < -1.0f) {
            return -1.0f;
        }
        return flushDenormal(limited);
    }

    private static float fastTanh(float x) {
        if (x <= -3.0f) {
            return -1.0f;
        }
        if (x >= 3.0f) {
            return 1.0f;
        }
        float x2 = x * x;
        return x * (27.0f + x2) / (27.0f + 9.0f * x2);
    }

    private static float sanitizeFinite(float x) {
        if (Float.isNaN(x) || Float.isInfinite(x)) {
            return 0.0f;
        }
        return flushDenormal(x);
    }

    private static float flushDenormal(float x) {
        return Math.abs(x) < DENORMAL_EPS ? 0.0f : x;
    }

    private float lowpassAlpha(float cutoffHz) {
        float clamped = clampFloat(cutoffHz, 60.0f, maxSafeLowpassHz);
        return 1.0f - (float) Math.exp(-TWO_PI * clamped * invSampleRate);
    }

    private static void closeLineQuietly(SourceDataLine line) {
        try {
            line.close();
        } catch (RuntimeException ignored) {
            // Ignore shutdown errors.
        }
    }

    private static int clampInt(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        return Math.min(value, max);
    }

    private static float clampFloat(float value, float min, float max) {
        if (value < min) {
            return min;
        }
        return Math.min(value, max);
    }

    private static double clampDouble(double value, double min, double max) {
        if (value < min) {
            return min;
        }
        return Math.min(value, max);
    }

    private static float triangle(double phase) {
        double p = phase - Math.floor(phase);
        if (p < 0.25) {
            return (float) (4.0 * p);
        }
        if (p < 0.75) {
            return (float) (2.0 - 4.0 * p);
        }
        return (float) (4.0 * p - 4.0);
    }

    private static final class NoteEvent {
        final AtomicInteger sequence;
        int claimedPos;
        int type;
        int midi;
        int durationSamples;
        float velocity;
        Timbre timbre = Timbre.PIANO;
        int delaySamples;
        boolean downbeat;

        NoteEvent(int initialSequence) {
            this.sequence = new AtomicInteger(initialSequence);
        }
    }

    private final class SynthVoice {
        boolean active;
        boolean isClick;
        Timbre timbre = Timbre.PIANO;

        int delaySamples;
        int elapsedSamples;
        int durationSamples;
        int ageSamples;

        double baseFreq;
        double phase;
        double phaseInc;
        double phaseUp;
        double phaseUpInc;
        double phaseDown;
        double phaseDownInc;

        float velocity;
        float gainL;
        float gainR;

        float attackInc;
        float env;
        float fastEnv;
        float fastDecayMul;
        float slowEnv;
        float slowDecayMul;
        float releaseMul;
        boolean releasing;

        float harm2Env;
        float harm2DecayMul;
        float harm3Env;
        float harm3DecayMul;
        float thumpEnv;
        float thumpDecayMul;
        float fmIndex;
        float fmDecayMul;

        float harm2Guard;
        float harm3Guard;

        float lpState;
        float lpAlpha;
        float lpAlphaTarget;
        float lpAlphaStep;

        float clickStartFreq;
        float clickEndFreq;
        float clickDecayMul;
        float clickEnv;

        void triggerNote(int midi, int durSamples, float vel, Timbre noteTimbre, int delay) {
            this.active = true;
            this.isClick = false;
            this.timbre = noteTimbre;
            this.delaySamples = delay;
            this.elapsedSamples = 0;
            this.durationSamples = durSamples;
            this.ageSamples = 0;
            this.releasing = false;

            int safeMidi = clampInt(midi, 0, 127);
            this.baseFreq = MIDI_FREQ_LUT[safeMidi];
            this.phase = 0.0;
            this.phaseInc = baseFreq * invSampleRate;
            this.phaseUp = 0.0;
            this.phaseUpInc = (baseFreq * PAD_DETUNE_UP) * invSampleRate;
            this.phaseDown = 0.0;
            this.phaseDownInc = (baseFreq * PAD_DETUNE_DOWN) * invSampleRate;

            this.velocity = vel;
            this.gainL = PAN_GAIN_L[safeMidi];
            this.gainR = PAN_GAIN_R[safeMidi];

            this.harm2Guard = (baseFreq * 2.0 < harmonicGuardHz) ? 1.0f : 0.0f;
            this.harm3Guard = (baseFreq * 3.0 < harmonicGuardHz) ? 1.0f : 0.0f;

            this.env = 0.0f;
            this.fastEnv = 1.0f;
            this.slowEnv = 1.0f;
            this.harm2Env = 1.0f;
            this.harm3Env = 1.0f;
            this.thumpEnv = 1.0f;
            this.lpState = 0.0f;
            this.fmIndex = 0.0f;
            this.fmDecayMul = 1.0f;

            float pitchDecayScale = clampFloat((float) (1.28 - (midi - 36) * 0.011), 0.48f, 1.35f);

            switch (noteTimbre) {
                case PIANO -> {
                    this.attackInc = 1.0f / (float) (0.0025 * sampleRate);
                    this.fastDecayMul = expCoeff(0.16 * pitchDecayScale);
                    this.slowDecayMul = expCoeff(2.15 * pitchDecayScale);
                    this.releaseMul = expCoeff(0.055);
                    this.harm2DecayMul = expCoeff(0.48 * pitchDecayScale);
                    this.harm3DecayMul = expCoeff(0.24 * pitchDecayScale);
                    this.thumpDecayMul = expCoeff(0.006);
                    float startCut = 2100.0f + 4100.0f * vel;
                    float endCut = 680.0f + 500.0f * pitchDecayScale;
                    this.lpAlpha = lowpassAlpha(startCut);
                    this.lpAlphaTarget = lowpassAlpha(endCut);
                    this.lpAlphaStep = 0.00018f;
                }
                case RHODES -> {
                    this.attackInc = 1.0f / (float) (0.004 * sampleRate);
                    this.fastDecayMul = expCoeff(0.28 * pitchDecayScale);
                    this.slowDecayMul = expCoeff(2.60 * pitchDecayScale);
                    this.releaseMul = expCoeff(0.065);
                    this.harm2DecayMul = expCoeff(0.85 * pitchDecayScale);
                    this.harm3DecayMul = expCoeff(0.20 * pitchDecayScale);
                    this.thumpDecayMul = expCoeff(0.005);
                    this.fmIndex = 0.52f * vel;
                    this.fmDecayMul = expCoeff(0.075);
                    this.lpAlpha = lowpassAlpha(3600.0f);
                    this.lpAlphaTarget = lowpassAlpha(2100.0f);
                    this.lpAlphaStep = 0.00009f;
                }
                case FELT -> {
                    this.attackInc = 1.0f / (float) (0.018 * sampleRate);
                    this.fastDecayMul = expCoeff(0.32 * pitchDecayScale);
                    this.slowDecayMul = expCoeff(2.10 * pitchDecayScale);
                    this.releaseMul = expCoeff(0.085);
                    this.harm2DecayMul = expCoeff(0.60 * pitchDecayScale);
                    this.harm3DecayMul = expCoeff(0.20 * pitchDecayScale);
                    this.thumpDecayMul = expCoeff(0.006);
                    this.lpAlpha = lowpassAlpha(1280.0f + 320.0f * vel);
                    this.lpAlphaTarget = lowpassAlpha(620.0f);
                    this.lpAlphaStep = 0.00012f;
                }
                case PAD -> {
                    this.attackInc = 1.0f / (float) (0.220 * sampleRate);
                    this.fastDecayMul = expCoeff(1.80);
                    this.slowDecayMul = expCoeff(4.20);
                    this.releaseMul = expCoeff(0.220);
                    this.harm2DecayMul = expCoeff(2.0);
                    this.harm3DecayMul = expCoeff(1.5);
                    this.thumpDecayMul = expCoeff(0.01);
                    this.lpAlpha = lowpassAlpha(440.0f);
                    this.lpAlphaTarget = lowpassAlpha(2200.0f);
                    this.lpAlphaStep = 0.000055f;
                }
            }
        }

        void triggerClick(boolean downbeat, float vel, int durSamples) {
            this.active = true;
            this.isClick = true;
            this.delaySamples = 0;
            this.elapsedSamples = 0;
            this.durationSamples = durSamples;
            this.ageSamples = 0;
            this.releasing = false;

            this.phase = 0.0;
            this.velocity = vel;
            this.gainL = 0.7071f;
            this.gainR = 0.7071f;

            this.clickStartFreq = downbeat ? 1320.0f : 960.0f;
            this.clickEndFreq = downbeat ? 880.0f : 660.0f;
            this.clickDecayMul = expCoeff(downbeat ? 0.012 : 0.009);
            this.clickEnv = 1.0f;
            this.env = 1.0f;
        }

        float stealScore() {
            float effective = releasing ? env * 0.25f : env;
            return effective - (ageSamples * 1.0e-7f);
        }

        float nextSample() {
            ageSamples++;
            if (isClick) {
                return nextClickSample();
            }

            elapsedSamples++;
            if (!releasing && elapsedSamples >= durationSamples) {
                releasing = true;
            }

            float raw;
            switch (timbre) {
                case PIANO -> raw = synthesizePiano();
                case RHODES -> raw = synthesizeRhodes();
                case FELT -> raw = synthesizeFelt();
                case PAD -> raw = synthesizePad();
                default -> raw = synthesizePiano();
            }

            // Dynamic 1-pole lowpass filter per voice.
            lpAlpha += (lpAlphaTarget - lpAlpha) * lpAlphaStep;
            lpState = flushDenormal(lpState + lpAlpha * (raw - lpState));

            float stageEnv;
            if (!releasing) {
                if (env < 1.0f) {
                    env += attackInc;
                    if (env > 1.0f) {
                        env = 1.0f;
                    }
                }
                fastEnv = flushDenormal(fastEnv * fastDecayMul);
                slowEnv = flushDenormal(slowEnv * slowDecayMul);
                stageEnv = (timbre == Timbre.PAD)
                        ? env * slowEnv
                        : env * (0.40f * fastEnv + 0.60f * slowEnv);
            } else {
                env = flushDenormal(env * releaseMul);
                fastEnv = flushDenormal(fastEnv * releaseMul);
                slowEnv = flushDenormal(slowEnv * releaseMul);
                stageEnv = (timbre == Timbre.PAD)
                        ? env * slowEnv
                        : env * (0.40f * fastEnv + 0.60f * slowEnv);
            }

            if ((releasing || slowEnv < 1.0e-4f) && stageEnv < 1.0e-4f) {
                active = false;
                return 0.0f;
            }

            return lpState * stageEnv * velocity;
        }

        private float synthesizePiano() {
            double p = advancePhase();
            float s1 = (float) Math.sin(TWO_PI * p);
            float tri = triangle(p);
            float h2Mix = 0.0f;
            if (harm2Guard != 0.0f && (harm2Env > 1e-4f || thumpEnv > 1e-4f)) {
                h2Mix = (float) Math.sin(TWO_PI * p * 2.0) * (0.19f * harm2Env + 0.10f * thumpEnv);
            }
            float s3 = 0.0f;
            if (harm3Guard != 0.0f && harm3Env > 1e-4f) {
                s3 = (float) Math.sin(TWO_PI * p * 3.0) * harm3Env;
            }

            harm2Env = flushDenormal(harm2Env * harm2DecayMul);
            harm3Env = flushDenormal(harm3Env * harm3DecayMul);
            thumpEnv = flushDenormal(thumpEnv * thumpDecayMul);

            return 0.64f * s1 + 0.16f * tri + h2Mix + 0.08f * s3;
        }

        private float synthesizeRhodes() {
            double p = advancePhase();
            float mod = 0.0f;
            if (harm3Guard != 0.0f && fmIndex > 1e-4f) {
                mod = (float) Math.sin(TWO_PI * p * 3.0) * fmIndex;
            }
            float carrier = (float) Math.sin(TWO_PI * p + mod);
            float s2 = 0.0f;
            if (harm2Guard != 0.0f && harm2Env > 1e-4f) {
                s2 = (float) Math.sin(TWO_PI * p * 2.0) * harm2Env;
            }

            fmIndex = flushDenormal(fmIndex * fmDecayMul);
            harm2Env = flushDenormal(harm2Env * harm2DecayMul);

            return 0.78f * carrier + 0.11f * s2;
        }

        private float synthesizeFelt() {
            double p = advancePhase();
            float s1 = (float) Math.sin(TWO_PI * p);
            float s2 = 0.0f;
            if (harm2Guard != 0.0f && harm2Env > 1e-4f) {
                s2 = (float) Math.sin(TWO_PI * p * 2.0) * harm2Env;
            }

            harm2Env = flushDenormal(harm2Env * harm2DecayMul);
            return 0.80f * s1 + 0.08f * s2;
        }

        private float synthesizePad() {
            double p = advancePhase();
            phaseUp += phaseUpInc;
            if (phaseUp >= 1.0) {
                phaseUp -= 1.0;
            }
            phaseDown += phaseDownInc;
            if (phaseDown >= 1.0) {
                phaseDown -= 1.0;
            }

            float center = triangle(p);
            float up = (float) Math.sin(TWO_PI * phaseUp);
            float down = (float) Math.sin(TWO_PI * phaseDown);
            return 0.34f * center + 0.33f * up + 0.33f * down;
        }

        private float nextClickSample() {
            elapsedSamples++;
            float progress = Math.min(1.0f, elapsedSamples / (float) (0.012 * sampleRate));
            float freq = clickStartFreq + (clickEndFreq - clickStartFreq) * progress;
            phase += freq * invSampleRate;
            if (phase >= 1.0) {
                phase -= 1.0;
            }
            float sample = (float) Math.sin(TWO_PI * phase) * clickEnv * velocity;
            clickEnv = flushDenormal(clickEnv * clickDecayMul);
            env = clickEnv;
            if (elapsedSamples >= durationSamples || clickEnv < 1.0e-4f) {
                active = false;
            }
            return sample;
        }

        private double advancePhase() {
            double current = phase;
            phase += phaseInc;
            if (phase >= 1.0) {
                phase -= 1.0;
            }
            return current;
        }

        private float expCoeff(double tauSeconds) {
            return (float) Math.exp(-1.0 / (tauSeconds * sampleRate));
        }
    }

    private static final class StereoReverb {
        private final CombFilter[] combsL;
        private final CombFilter[] combsR;
        private final AllpassFilter[] allpassL;
        private final AllpassFilter[] allpassR;

        float outL;
        float outR;

        StereoReverb(int sampleRate) {
            this.combsL = new CombFilter[COMB_LENGTHS_L.length];
            this.combsR = new CombFilter[COMB_LENGTHS_R.length];
            for (int i = 0; i < COMB_LENGTHS_L.length; i++) {
                combsL[i] = new CombFilter(scaledLength(COMB_LENGTHS_L[i], sampleRate), COMB_FEEDBACK, COMB_DAMP);
                combsR[i] = new CombFilter(scaledLength(COMB_LENGTHS_R[i], sampleRate), COMB_FEEDBACK, COMB_DAMP);
            }
            this.allpassL = new AllpassFilter[ALLPASS_LENGTHS_L.length];
            this.allpassR = new AllpassFilter[ALLPASS_LENGTHS_R.length];
            for (int i = 0; i < ALLPASS_LENGTHS_L.length; i++) {
                allpassL[i] = new AllpassFilter(scaledLength(ALLPASS_LENGTHS_L[i], sampleRate), ALLPASS_FEEDBACK);
                allpassR[i] = new AllpassFilter(scaledLength(ALLPASS_LENGTHS_R[i], sampleRate), ALLPASS_FEEDBACK);
            }
        }

        /** The delay lengths were tuned at 44.1 kHz; keep their duration in seconds at any rate. */
        private static int scaledLength(int lengthAt44k, int sampleRate) {
            if (sampleRate == SAMPLE_RATE) {
                return lengthAt44k;
            }
            return Math.max(1, (int) Math.round(lengthAt44k * (double) sampleRate / SAMPLE_RATE));
        }

        void process(float inL, float inR) {
            float mono = (inL + inR) * 0.25f;
            float sumL = 0.0f;
            float sumR = 0.0f;

            for (int i = 0; i < combsL.length; i++) {
                sumL += combsL[i].process(mono);
                sumR += combsR[i].process(mono);
            }
            for (int i = 0; i < allpassL.length; i++) {
                sumL = allpassL[i].process(sumL);
                sumR = allpassR[i].process(sumR);
            }

            this.outL = flushDenormal(sumL);
            this.outR = flushDenormal(sumR);
        }
    }

    private static final class CombFilter {
        private final float[] buffer;
        private final float feedback;
        private final float damp;
        private final float oneMinusDamp;
        private int index;
        private float filterStore;

        CombFilter(int size, float feedback, float damp) {
            this.buffer = new float[size];
            this.feedback = feedback;
            this.damp = damp;
            this.oneMinusDamp = 1.0f - damp;
        }

        float process(float input) {
            float output = buffer[index];
            filterStore = flushDenormal(output * oneMinusDamp + filterStore * damp);
            buffer[index] = flushDenormal(input + filterStore * feedback);
            index++;
            if (index >= buffer.length) {
                index = 0;
            }
            return output;
        }
    }

    private static final class AllpassFilter {
        private final float[] buffer;
        private final float feedback;
        private int index;

        AllpassFilter(int size, float feedback) {
            this.buffer = new float[size];
            this.feedback = feedback;
        }

        float process(float input) {
            float buffered = buffer[index];
            float vn = flushDenormal(input + buffered * feedback);
            buffer[index] = vn;
            float output = flushDenormal(buffered - vn * feedback);
            index++;
            if (index >= buffer.length) {
                index = 0;
            }
            return output;
        }
    }
}
