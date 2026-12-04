package astranum.story;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Spoken dialogue for the story scenes. For every line, in order of preference:
 *   1. a prerecorded clip at resources/voices/eli/&lt;name&gt;.wav or resources/voices/nova/&lt;name&gt;.wav;
 *   2. the operating system's speech engine (Windows, macOS or Linux), rendered once and cached,
 *      with NOVA's voice run through a robotic filter;
 *   3. nothing: the text still types out and the mouth moves with it.
 * Only one clip plays at a time. Starting a line stops the previous one, and SKIP stops it at once.
 */
public final class VoiceService {

    public enum Voice { ELI, NOVA }

    /** Loudness values per second, used to move the mouth and sound wave in time with the speech. */
    static final int ENVELOPE_FPS = 30;

    /** Speech ready to play, with its loudness envelope. */
    public static final class Speech {
        final byte[] wav;
        final float[] envelope;
        final long durationMs;

        Speech(byte[] wav, float[] envelope, long durationMs) {
            this.wav = wav;
            this.envelope = envelope;
            this.durationMs = durationMs;
        }

        public long durationMs() { return durationMs; }
    }

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "astranum-voice");
        t.setDaemon(true);
        return t;
    });
    private static final Map<String, Future<Speech>> CACHE = new ConcurrentHashMap<>();

    private static volatile boolean enabled = true;
    private static boolean warnedNoEngine;
    private static Clip clip;
    private static Speech current;

    private VoiceService() { }

    /** Follows the SOUND ON/OFF setting. Turning it off stops any voice that is playing. */
    public static void setEnabled(boolean on) {
        enabled = on;
        if (!on) stop();
    }

    public static boolean isEnabled() { return enabled; }

    /** Starts preparing a line's speech in the background. The future's value may be null (no voice). */
    public static Future<Speech> request(Voice voice, String text) {
        return CACHE.computeIfAbsent(voice + "|" + text, k -> WORKER.submit(() -> synthesize(voice, text)));
    }

    /** The name a recording must have: the first 16 hex characters of the SHA-256 of the line's text. */
    public static String assetName(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) sb.append(String.format("%02x", digest[i]));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Speech synthesize(Voice voice, String text) {
        try {
            byte[] source = recorded(voice, text);
            boolean robot = false;
            if (source == null) {
                source = NativeSpeech.render(voice, text);
                robot = voice == Voice.NOVA;
            }
            if (source == null) {
                if (!warnedNoEngine) {
                    warnedNoEngine = true;
                    System.err.println("No speech engine found. Dialogue will show as text only.");
                }
                return null;
            }
            return decode(source, robot);
        } catch (Exception e) {
            System.err.println("Voice unavailable for \"" + text + "\": " + e.getMessage());
            return null;
        }
    }

    private static byte[] recorded(Voice voice, String text) throws IOException {
        String path = "/voices/" + voice.name().toLowerCase(Locale.ROOT) + "/" + assetName(text) + ".wav";
        try (InputStream in = VoiceService.class.getResourceAsStream(path)) {
            return in == null ? null : in.readAllBytes();
        }
    }

    /** Converts any supported audio to 16-bit mono, optionally applies the robot filter, and measures loudness. */
    static Speech decode(byte[] source, boolean robot) throws Exception {
        float rate;
        byte[] pcm;
        try (AudioInputStream in = AudioSystem.getAudioInputStream(new ByteArrayInputStream(source))) {
            rate = in.getFormat().getSampleRate();
            AudioFormat mono16 = new AudioFormat(rate, 16, 1, true, false);
            try (AudioInputStream mono = AudioSystem.getAudioInputStream(mono16, in)) {
                pcm = mono.readAllBytes();
            }
        }

        int n = pcm.length / 2;
        float[] s = new float[n];
        float peak = 0.0001f;
        for (int i = 0; i < n; i++) {
            short v = (short) ((pcm[2 * i] & 0xff) | (pcm[2 * i + 1] << 8));
            s[i] = v / 32768f;
            peak = Math.max(peak, Math.abs(s[i]));
        }
        float gain = 0.9f / peak;
        for (int i = 0; i < n; i++) s[i] *= gain;
        if (robot) ringModulate(s, rate);

        int hop = Math.max(1, Math.round(rate / ENVELOPE_FPS));
        int frames = (n + hop - 1) / hop;
        float[] env = new float[frames];
        float max = 0.0001f;
        for (int f = 0; f < frames; f++) {
            int start = f * hop;
            int end = Math.min(n, start + hop);
            double sum = 0;
            for (int i = start; i < end; i++) sum += s[i] * s[i];
            env[f] = (float) Math.sqrt(sum / Math.max(1, end - start));
            max = Math.max(max, env[f]);
        }
        for (int f = 0; f < frames; f++) env[f] = Math.min(1f, env[f] / max);

        byte[] out = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            int v = Math.round(s[i] * 32767f);
            out[2 * i] = (byte) v;
            out[2 * i + 1] = (byte) (v >> 8);
        }
        AudioFormat format = new AudioFormat(rate, 16, 1, true, false);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (AudioInputStream ais = new AudioInputStream(new ByteArrayInputStream(out), format, n)) {
            AudioSystem.write(ais, AudioFileFormat.Type.WAVE, bos);
        }
        long ms = Math.round(n * 1000.0 / rate);
        return new Speech(bos.toByteArray(), env, ms);
    }

    /** NOVA's friendly filter: a little warmth and a soft echo, so the voice sounds clear and welcoming rather than metallic. */
    private static void ringModulate(float[] s, float rate) {
        int delay = Math.round(rate * 0.09f);
        float[] out = s.clone();
        for (int i = delay; i < s.length; i++) out[i] += 0.16f * s[i - delay];
        float prev = 0f;
        for (int i = 0; i < s.length; i++) {
            s[i] = 0.7f * out[i] + 0.3f * prev;
            prev = out[i];
        }
        float peak = 0.0001f;
        for (float v : s) peak = Math.max(peak, Math.abs(v));
        float k = 0.9f / peak;
        for (int i = 0; i < s.length; i++) s[i] *= k;
    }

    /** Plays a prepared line, stopping whatever was playing before. Does nothing when sound is off. */
    public static synchronized void play(Speech speech) {
        stop();
        if (speech == null || !enabled) return;
        try {
            Clip c = AudioSystem.getClip();
            c.open(AudioSystem.getAudioInputStream(new ByteArrayInputStream(speech.wav)));
            c.start();
            clip = c;
            current = speech;
        } catch (Exception e) {
            System.err.println("Voice playback failed: " + e.getMessage());
        }
    }

    /** Stops the voice immediately. */
    public static synchronized void stop() {
        if (clip != null) {
            clip.stop();
            clip.close();
        }
        clip = null;
        current = null;
    }

    public static synchronized boolean isPlaying() {
        return clip != null && clip.isRunning();
    }

    /** Loudness of the voice at this moment, 0 to 1. Zero when nothing is playing. */
    public static synchronized float level() {
        if (clip == null || current == null || !clip.isRunning()) return 0f;
        long index = clip.getMicrosecondPosition() * ENVELOPE_FPS / 1_000_000L;
        float[] env = current.envelope;
        return index >= 0 && index < env.length ? env[(int) index] : 0f;
    }
}
