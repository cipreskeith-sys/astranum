import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import javax.swing.Timer;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.prefs.Preferences;

/**
 * All ASTRANUM audio: music for every screen and planet, guardian fights, sound effects, the engine hum,
 * and the saved sound settings. Everything is synthesised in code, so no audio files are needed.
 *
 * Music is built from layers that loop together:
 *   base - pads, bass and an arpeggio, always audible
 *   lift - drums or bells, a melody, and extra energy when the game gets busy
 * Layers crossfade when the music changes, so screens and levels blend smoothly.
 */
public final class SoundFX {
    private SoundFX() { }

    public enum Effect {
        CLICK, SELECT, COLLECT, CRYSTAL, FRAGMENT, UNLOCK, POWERUP, LAUNCH_ROAR, IGNITE, SWOOSH,
        LASER, ENEMY_SHOT, POP, HIT, BOSS_INTRO, LEVEL_UP, ALARM, TICK, REVIVE, WRONG, GAME_OVER, BOOM, CRASH
    }

    // Short names the game screens use, e.g. SoundFX.play(SoundFX.collect).
    public static final Effect click = Effect.CLICK, select = Effect.SELECT, collect = Effect.COLLECT,
            crystal = Effect.CRYSTAL, fragment = Effect.FRAGMENT, unlock = Effect.UNLOCK,
            powerup = Effect.POWERUP, launchRoar = Effect.LAUNCH_ROAR, ignite = Effect.IGNITE,
            swoosh = Effect.SWOOSH, laser = Effect.LASER, enemyShot = Effect.ENEMY_SHOT, pop = Effect.POP,
            hit = Effect.HIT, bossIntro = Effect.BOSS_INTRO, levelUp = Effect.LEVEL_UP, alarm = Effect.ALARM,
            tick = Effect.TICK, revive = Effect.REVIVE, wrong = Effect.WRONG, gameOver = Effect.GAME_OVER,
            boom = Effect.BOOM, crash = Effect.CRASH;

    static final float RATE = 22050f;
    private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);
    private static final double EFFECT_SECONDS = 2.0;

    private static final float BASE_GAIN = 0.55f, LIFT_GAIN = 0.6f, ENGINE_GAIN = 0.3f, EFFECT_GAIN = 0.75f;
    private static final float DUCK_LEVEL = 0.35f;
    private static final int MAX_EFFECTS = 8;
    private static final long SAME_EFFECT_GAP_MS = 45;

    // ---------------------------------------------------------------- settings (saved)
    static boolean enabled = true;
    private static int musicLevel = 7, sfxLevel = 8;          // 0 to 10
    private static final Preferences PREFS = Preferences.userNodeForPackage(SoundFX.class);

    // ---------------------------------------------------------------- scales
    private static final int[] MAJOR = {0, 2, 4, 5, 7, 9, 11};
    private static final int[] DORIAN = {0, 2, 3, 5, 7, 9, 10};
    private static final int[] LYDIAN = {0, 2, 4, 6, 7, 9, 11};
    private static final int[] MIXOLYDIAN = {0, 2, 4, 5, 7, 9, 10};

    /**
     * One track's musical identity. Edit these numbers to change how a track feels.
     * rhythm: 0 eighth notes, 1 sixteenths, 2 quarter notes.   style: 0 normal, 1 boss brass, 2 victory fanfare.
     */
    private static final class Theme {
        final int root, bpm, rhythm, style, bars;
        final int[] scale, chords;
        final boolean drums, once;
        final double pad;

        Theme(int root, int[] scale, int bpm, int[] chords, int rhythm, boolean drums,
              double pad, int style, boolean once, int bars) {
            this.root = root; this.scale = scale; this.bpm = bpm; this.chords = chords;
            this.rhythm = rhythm; this.drums = drums; this.pad = pad;
            this.style = style; this.once = once; this.bars = bars;
        }
    }

    private static final Theme MENU_T = new Theme(62, LYDIAN, 104, new int[]{0, 4, 5, 3}, 1, false, 0.9, 3, false, 16);
    private static final Theme GARAGE_T = new Theme(57, DORIAN, 88, new int[]{0, 3, 4, 0}, 2, false, 0.8, 0, false, 8);
    private static final Theme COOP_T = new Theme(62, MAJOR, 126, new int[]{0, 4, 5, 3}, 0, true, 0.8, 0, false, 8);
    private static final Theme VICTORY_T = new Theme(60, MAJOR, 120, new int[]{0, 3, 4, 0}, 0, true, 0.9, 2, true, 8);
    private static final Theme CELEBRATE_T = new Theme(64, MAJOR, 140, new int[]{0, 3, 4, 0}, 1, false, 0.6, 0, true, 4);
    private static final Theme GAMEOVER_T = new Theme(60, MAJOR, 84, new int[]{0, 5, 3, 0}, 2, false, 0.8, 0, true, 4);

    /** Index 0 = Mercury ... 7 = Neptune. Bright and energetic, with a few relaxed worlds. */
    private static final Theme[] PLANETS = {
        new Theme(64, MAJOR,      134, new int[]{0, 5, 3, 4}, 0, true,  0.7, 0, false, 8), // Mercury: quick and bright
        new Theme(57, LYDIAN,      96, new int[]{0, 4, 1, 0}, 2, false, 1.0, 0, false, 8), // Venus: relaxed, airy
        new Theme(60, MAJOR,      116, new int[]{0, 4, 5, 3}, 0, true,  0.9, 0, false, 8), // Earth: warm and hopeful
        new Theme(57, MIXOLYDIAN, 124, new int[]{0, 3, 4, 0}, 0, true,  0.6, 0, false, 8), // Mars: driving adventure
        new Theme(53, MAJOR,      108, new int[]{0, 3, 4, 0}, 2, true,  1.0, 0, false, 8), // Jupiter: big and brassy
        new Theme(55, LYDIAN,      84, new int[]{0, 4, 3, 4}, 2, false, 1.0, 0, false, 8), // Saturn: slow and ringing
        new Theme(58, DORIAN,     120, new int[]{0, 4, 5, 3}, 1, true,  0.7, 0, false, 8), // Uranus: playful
        new Theme(62, LYDIAN,     100, new int[]{0, 3, 4, 0}, 2, false, 0.9, 0, false, 8), // Neptune: dreamy
    };

    private static final int[] MOTIF = {0, 2, 4, 2, 5, 4, 2, 1};

    // ---------------------------------------------------------------- runtime state
    private static final class Track {
        final byte[] base, lift;
        final boolean once;
        Track(byte[] base, byte[] lift, boolean once) { this.base = base; this.lift = lift; this.once = once; }
    }

    private static final class Layer {
        enum Kind { BASE, LIFT, ENGINE }
        final Kind kind;
        final Clip clip;
        float gain, target;
        boolean outgoing;
        Layer(Kind kind, Clip clip) { this.kind = kind; this.clip = clip; }
    }

    private static final Map<Effect, byte[]> EFFECTS = new ConcurrentHashMap<>();
    private static final Map<String, Track> TRACKS = new ConcurrentHashMap<>();
    private static final Map<Effect, Long> LAST = new EnumMap<>(Effect.class);
    private static final AtomicInteger ACTIVE_FX = new AtomicInteger();
    private static final List<Layer> LAYERS = new ArrayList<>();
    private static final ExecutorService PLAYER = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "astranum-sfx");
        t.setDaemon(true);
        return t;
    });

    private static volatile byte[] engineBytes;
    private static Timer ticker;
    private static String currentKey;          // "menu", "planet:3", "boss:3", ...
    private static int planet = 1;
    private static boolean coop;
    private static float pulseInput, pulseNow = 0.5f;
    private static float thrustInput, thrustNow;
    private static float duckInput = 1f, duckNow = 1f;

    // ================================================================ lifecycle

    /** Call once at startup. Loads saved settings and renders all sounds in the background. */
    public static void init() {
        loadSettings();
        if (ticker == null) {
            ticker = new Timer(40, e -> tick());
            ticker.start();
        }
        Thread warm = new Thread(SoundFX::warmUp, "astranum-sfx-warmup");
        warm.setDaemon(true);
        warm.start();
    }

    private static void warmUp() {
        try {
            for (Effect e : Effect.values()) effectBytes(e);
            engine();
            for (String k : new String[]{"menu", "garage", "coop", "victory", "celebrate", "gameover"})
                TRACKS.computeIfAbsent(k, SoundFX::buildTrack);
            for (int i = 1; i <= PLANETS.length; i++) {
                TRACKS.computeIfAbsent("planet:" + i, SoundFX::buildTrack);
                TRACKS.computeIfAbsent("boss:" + i, SoundFX::buildTrack);
            }
        } catch (Throwable ignored) { }
    }

    // ================================================================ settings

    private static void loadSettings() {
        enabled = PREFS.getBoolean("sound_on", true);
        musicLevel = clampLevel(PREFS.getInt("sound_music", 7));
        sfxLevel = clampLevel(PREFS.getInt("sound_sfx", 8));
    }

    private static void saveSettings() {
        try {
            PREFS.putBoolean("sound_on", enabled);
            PREFS.putInt("sound_music", musicLevel);
            PREFS.putInt("sound_sfx", sfxLevel);
            PREFS.flush();
        } catch (Exception ignored) { }
    }

    public static synchronized boolean isEnabled() { return enabled; }
    public static synchronized int getMusicLevel() { return musicLevel; }
    public static synchronized int getSfxLevel() { return sfxLevel; }

    public static synchronized void setMusicLevel(int v) {
        musicLevel = clampLevel(v);
        saveSettings();
    }

    public static synchronized void setSfxLevel(int v) {
        sfxLevel = clampLevel(v);
        saveSettings();
    }

    /** Follows the SOUND ON/OFF setting. Turning it back on resumes the current music. */
    public static synchronized void setEnabled(boolean on) {
        enabled = on;
        saveSettings();
        if (!on) {
            closeAll();
        } else if (currentKey != null) {
            String k = currentKey;
            currentKey = null;
            switchTo(k);
        }
    }

    // ================================================================ effects

    /** Plays a sound effect. Does nothing when sound is off, and skips repeats that come too fast. */
    public static void play(Effect e) {
        if (!enabled || e == null) return;
        long now = System.currentTimeMillis();
        synchronized (LAST) {
            Long last = LAST.get(e);
            if (last != null && now - last < SAME_EFFECT_GAP_MS) return;
            LAST.put(e, now);
        }
        if (ACTIVE_FX.get() >= MAX_EFFECTS) return;
        byte[] pcm = effectBytes(e);
        float gain = lin(sfxLevel) * EFFECT_GAIN;
        ACTIVE_FX.incrementAndGet();
        PLAYER.submit(() -> {
            try {
                Clip c = openClip(pcm);
                setGain(c, gain);
                c.addLineListener(ev -> {
                    if (ev.getType() == LineEvent.Type.STOP) {
                        c.close();
                        ACTIVE_FX.decrementAndGet();
                    }
                });
                c.start();
            } catch (Throwable t) {
                ACTIVE_FX.decrementAndGet();
            }
        });
    }

    private static byte[] effectBytes(Effect e) {
        return EFFECTS.computeIfAbsent(e, k -> {
            float[] s = trimmed(addRoom(renderEffect(k)));
            normalize(new float[][]{s}, 0.8f);
            return toPcm(s);
        });
    }

    private static float[] renderEffect(Effect e) {
        float[] s = new float[(int) (EFFECT_SECONDS * RATE)];
        switch (e) {
            case CLICK:
                sweep(s, 0, 0.05, 1400, 1200, 0.25);
                break;
            case SELECT:
                pluck(s, 0.00, 0.14, 660, 0.45, 0.4);
                pluck(s, 0.08, 0.20, 990, 0.45, 0.4);
                bell(s, 0.08, 0.30, 1980, 0.08);
                break;
            case COLLECT:
                bell(s, 0.00, 0.35, 1319, 0.22);
                bell(s, 0.05, 0.35, 1568, 0.20);
                bell(s, 0.10, 0.40, 2093, 0.18);
                bell(s, 0.15, 0.50, 2637, 0.12);
                break;
            case CRYSTAL:
                bell(s, 0.00, 0.90, 1760, 0.24);
                bell(s, 0.04, 0.90, 2349, 0.18);
                bell(s, 0.09, 1.00, 3136, 0.12);
                break;
            case FRAGMENT:
                sweep(s, 0, 0.35, 600, 2400, 0.12);
                pluck(s, 0.10, 0.20, 1046, 0.40, 0.6);
                pluck(s, 0.18, 0.20, 1318, 0.40, 0.6);
                pluck(s, 0.26, 0.20, 1568, 0.40, 0.6);
                pluck(s, 0.34, 0.30, 2093, 0.40, 0.6);
                bell(s, 0.44, 1.40, 1046, 0.18);
                bell(s, 0.44, 1.40, 1568, 0.14);
                bell(s, 0.44, 1.40, 2093, 0.12);
                break;
            case UNLOCK:
                sweep(s, 0, 0.50, 300, 1800, 0.18);
                pluck(s, 0.45, 0.20, 523, 0.45, 0.6);
                pluck(s, 0.53, 0.20, 659, 0.45, 0.6);
                pluck(s, 0.61, 0.20, 784, 0.45, 0.6);
                pluck(s, 0.69, 0.30, 1047, 0.45, 0.6);
                bell(s, 0.80, 1.40, 1319, 0.20);
                bell(s, 0.80, 1.40, 1047, 0.14);
                break;
            case POWERUP:
                pluck(s, 0.00, 0.12, 523, 0.45, 0.6);
                pluck(s, 0.07, 0.12, 659, 0.45, 0.6);
                pluck(s, 0.14, 0.12, 784, 0.45, 0.6);
                pluck(s, 0.21, 0.35, 1047, 0.45, 0.6);
                bell(s, 0.21, 0.80, 1568, 0.14);
                break;
            case LAUNCH_ROAR:
                riser(s, 0, 1.20, 0.30);
                noiseBurst(s, 1.15, 0.50, 0.35, 0.25);
                pluck(s, 1.20, 0.40, 523, 0.40, 0.6);
                pluck(s, 1.24, 0.40, 659, 0.40, 0.6);
                pluck(s, 1.28, 0.40, 784, 0.40, 0.6);
                bell(s, 1.28, 1.20, 1047, 0.20);
                break;
            case IGNITE:
                sweep(s, 0, 0.50, 170, 340, 0.25);
                noiseBurst(s, 0, 0.50, 0.35, 0.18);
                break;
            case SWOOSH:
                sweep(s, 0, 1.20, 90, 800, 0.18);
                noiseBurst(s, 0, 1.20, 0.20, 0.10);
                break;
            case LASER:
                sweep(s, 0, 0.14, 1400, 250, 0.26);
                noiseBurst(s, 0, 0.02, 0.15, 0.5);
                break;
            case ENEMY_SHOT:
                sweep(s, 0, 0.20, 620, 260, 0.14);
                break;
            case POP:
                sweep(s, 0, 0.12, 900, 180, 0.32);
                noiseBurst(s, 0, 0.02, 0.25, 0.6);
                break;
            case HIT:
                sweep(s, 0, 0.10, 260, 120, 0.30);
                noiseBurst(s, 0, 0.04, 0.20, 0.4);
                break;
            case BOSS_INTRO:
                kick(s, 0.00, 0.60);
                brass(s, 0.00, 0.22, 262, 0.14);
                brass(s, 0.25, 0.22, 392, 0.14);
                brass(s, 0.50, 0.22, 523, 0.14);
                kick(s, 0.50, 0.60);
                brass(s, 0.80, 1.20, 262, 0.13);
                brass(s, 0.80, 1.20, 330, 0.11);
                brass(s, 0.80, 1.20, 392, 0.11);
                bell(s, 0.80, 1.20, 1046, 0.12);
                break;
            case LEVEL_UP:
                pluck(s, 0.00, 0.12, 523, 0.45, 0.6);
                pluck(s, 0.09, 0.12, 659, 0.45, 0.6);
                pluck(s, 0.18, 0.12, 784, 0.45, 0.6);
                pluck(s, 0.27, 0.20, 1047, 0.45, 0.6);
                bell(s, 0.36, 1.20, 1319, 0.22);
                bell(s, 0.36, 1.20, 1047, 0.16);
                break;
            case ALARM:                       // soft attention chime, not a siren
                bell(s, 0.00, 0.35, 1046, 0.20);
                bell(s, 0.20, 0.35, 1318, 0.18);
                break;
            case TICK:
                sweep(s, 0, 0.05, 1000, 1000, 0.18);
                break;
            case REVIVE:
                sweep(s, 0.00, 0.45, 300, 1200, 0.22);
                pluck(s, 0.40, 0.20, 659, 0.42, 0.6);
                pluck(s, 0.48, 0.20, 988, 0.42, 0.6);
                bell(s, 0.56, 1.00, 1319, 0.22);
                break;
            case WRONG:                       // gentle "try again" bonk
                sweep(s, 0.00, 0.22, 330, 220, 0.20);
                sweep(s, 0.20, 0.20, 260, 180, 0.16);
                break;
            case GAME_OVER:                   // encouraging, not sad
                pluck(s, 0.00, 0.40, 392, 0.40, 0.5);
                pluck(s, 0.22, 0.40, 523, 0.40, 0.5);
                pluck(s, 0.44, 0.40, 659, 0.40, 0.5);
                bell(s, 0.70, 1.40, 523, 0.14);
                bell(s, 0.70, 1.40, 659, 0.12);
                bell(s, 0.70, 1.40, 784, 0.10);
                break;
            case BOOM:
                sweep(s, 0, 0.50, 180, 50, 0.40);
                noiseBurst(s, 0, 0.35, 0.35, 0.25);
                break;
            case CRASH:                       // soft "bloop" when a life is lost
                sweep(s, 0, 0.28, 620, 280, 0.22);
                pluck(s, 0.10, 0.25, 392, 0.12, 0.3);
                break;
            default:
                break;
        }
        return s;
    }

    // ================================================================ music: public API

    /** "menu", "garage", "coop", "victory", "celebrate", "gameover", or "game" for the current planet. */
    public static synchronized void playMusic(String name) {
        switch (name) {
            case "menu":      switchTo("menu"); break;
            case "garage":    switchTo("garage"); break;
            case "coop":      switchTo("coop"); break;
            case "victory":   switchTo("victory"); break;
            case "celebrate": switchTo("celebrate"); break;
            case "gameover":  switchTo("gameover"); break;
            default:          switchTo(coop ? "coop" : planetKey(planet)); break;
        }
    }

    /** Switches to the guardian fight theme for the current planet. */
    public static synchronized void playBoss() {
        switchTo("boss:" + planet);
    }

    /** Sets which planet "game" music plays. Levels are 1 to 8. */
    public static synchronized void setPlanet(int level) {
        planet = Math.max(1, Math.min(PLANETS.length, level));
    }

    /** True when the current level is a two-player level (co-op or versus). */
    public static synchronized void setCoop(boolean on) {
        coop = on;
    }

    /** 0 = cruising, 1 = most energetic (low hearts or a guardian fight). */
    public static synchronized void setIntensity(float v) {
        pulseInput = clamp01(v);
    }

    /** How hard the rocket is thrusting, 0 to 1. Drives the engine hum. */
    public static synchronized void setThrust(float v) {
        thrustInput = clamp01(v);
    }

    /** Lowers the music under spoken dialogue, and brings it back afterwards. */
    public static synchronized void duck(boolean on) {
        duckInput = on ? DUCK_LEVEL : 1f;
    }

    public static synchronized void stopMusic() {
        currentKey = null;
        fadeOutMusic();
    }

    // ================================================================ music: switching and mixing

    private static void switchTo(String key) {
        if (key.equals(currentKey) && hasLiveMusic()) return;   // already playing: no second copy
        currentKey = key;
        fadeOutMusic();
        if (!enabled) return;
        Track t = TRACKS.computeIfAbsent(key, SoundFX::buildTrack);
        addLayer(Layer.Kind.BASE, t.base, t.once);
        addLayer(Layer.Kind.LIFT, t.lift, t.once);
        ensureEngine();
    }

    private static boolean hasLiveMusic() {
        for (Layer l : LAYERS) if (l.kind != Layer.Kind.ENGINE && !l.outgoing) return true;
        return false;
    }

    private static void fadeOutMusic() {
        for (Layer l : LAYERS) if (l.kind != Layer.Kind.ENGINE) l.outgoing = true;
    }

    private static void addLayer(Layer.Kind kind, byte[] pcm, boolean once) {
        try {
            Clip c = openClip(pcm);
            setGain(c, 0f);                    // start silent, then fade in
            if (!once) c.loop(Clip.LOOP_CONTINUOUSLY);
            c.start();
            LAYERS.add(new Layer(kind, c));
        } catch (Exception ignored) { }
    }

    private static void ensureEngine() {
        for (Layer l : LAYERS) if (l.kind == Layer.Kind.ENGINE) return;
        try {
            Clip c = openClip(engine());
            setGain(c, 0f);
            c.loop(Clip.LOOP_CONTINUOUSLY);
            c.start();
            LAYERS.add(new Layer(Layer.Kind.ENGINE, c));
        } catch (Exception ignored) { }
    }

    private static void closeAll() {
        for (Layer l : LAYERS) closeLayer(l);
        LAYERS.clear();
    }

    private static void closeLayer(Layer l) {
        try {
            l.clip.stop();
            l.clip.close();
        } catch (Exception ignored) { }
    }

    /** Runs about 25 times a second. Eases every layer toward its target so nothing cuts or clicks. */
    private static synchronized void tick() {
        if (!enabled || LAYERS.isEmpty()) return;
        float mus = lin(musicLevel), sfx = lin(sfxLevel);
        duckNow += (duckInput - duckNow) * 0.15f;
        pulseNow += (pulseInput - pulseNow) * 0.12f;
        thrustNow += (thrustInput - thrustNow) * 0.3f;
        boolean levelMode = isLevelKey(currentKey);

        for (Layer l : LAYERS) {
            switch (l.kind) {
                case BASE:
                    l.target = l.outgoing ? 0f : mus * duckNow * BASE_GAIN;
                    break;
                case LIFT:
                    l.target = l.outgoing ? 0f : mus * duckNow * (0.5f + 0.5f * pulseNow) * LIFT_GAIN;
                    break;
                default:
                    l.target = levelMode ? sfx * thrustNow * ENGINE_GAIN : 0f;
                    break;
            }
            l.gain += (l.target - l.gain) * 0.12f;
            setGain(l.clip, l.gain);
        }
        LAYERS.removeIf(l -> {
            if (l.outgoing && l.gain < 0.002f) {
                closeLayer(l);
                return true;
            }
            return false;
        });
    }

    private static boolean isLevelKey(String k) {
        return k != null && (k.startsWith("planet") || k.startsWith("boss") || "coop".equals(k));
    }

    // ================================================================ track construction

    private static String planetKey(int n) { return "planet:" + n; }

    private static Track buildTrack(String key) {
        Theme t = themeFor(key);
        float[][] layers = compose(t);
        return new Track(toPcm(layers[0]), toPcm(layers[1]), t.once);
    }

    private static Theme themeFor(String key) {
        switch (key) {
            case "menu":      return MENU_T;
            case "garage":    return GARAGE_T;
            case "coop":      return COOP_T;
            case "victory":   return VICTORY_T;
            case "celebrate": return CELEBRATE_T;
            case "gameover":  return GAMEOVER_T;
            default: break;
        }
        int n = Integer.parseInt(key.substring(key.indexOf(':') + 1));
        Theme p = PLANETS[n - 1];
        return key.startsWith("boss") ? bossOf(p) : p;
    }

    /** The guardian fight for a planet: same colours, faster, with brass stabs and drums. */
    private static Theme bossOf(Theme p) {
        return new Theme(p.root, p.scale, Math.max(138, p.bpm + 24), new int[]{0, 5, 3, 4}, 1, true, 0.5, 1, false, 8);
    }

    private static float[][] compose(Theme t) {
        double beat = 60.0 / t.bpm, bar = 4 * beat;
        int n = (int) (t.bars * bar * RATE);
        float[] base = new float[n], lift = new float[n];

        for (int b = 0; b < t.bars; b++) {
            double t0 = b * bar;
            int d = t.chords[b % t.chords.length];
            int[] triad = {note(t, d), note(t, d + 2), note(t, d + 4)};
            if (t.style == 3) { cosmicBar(base, lift, t, d, b, t0, bar, beat); continue; }

            for (int m : triad) pad(base, t0, bar * 1.02, freq(m), 0.10 * t.pad);
            bass(base, t0, beat * 1.9, freq(triad[0] - 12), 0.45);
            bass(base, t0 + 2 * beat, beat * 1.9, freq(triad[0] - 12), 0.38);
            arpeggio(base, t, triad, t0, bar);

            if (t.drums) {
                drums(lift, t0, beat);
            } else {
                for (int k = 0; k < 2; k++)
                    bell(lift, t0 + k * 2 * beat, 2 * beat, freq(triad[k == 0 ? 0 : 2] + 12), 0.09);
            }
            if (t.style == 1) bossStabs(lift, triad, t0, beat);
            if (t.style == 2) fanfare(lift, triad, t0, bar);
            melody(lift, t, d, b, t0, bar);
        }
        if (!t.once) {
            wrapReverb(base);
            wrapReverb(lift);
        }
        normalize(new float[][]{base, lift}, 0.8f);
        return new float[][]{base, lift};
    }

    /** The main menu soundtrack: shimmering pads, a soft bass pulse, a cosmic melody, sparkles and a light beat. */
    private static void cosmicBar(float[] base, float[] lift, Theme t, int d, int b,
                                  double t0, double bar, double beat) {
        int[] triad = {note(t, d), note(t, d + 2), note(t, d + 4)};

        // Shimmering pads: each chord note is doubled slightly out of tune for an airy, wide sound.
        for (int m : triad) {
            pad(base, t0, bar * 1.02, freq(m), 0.07);
            pad(base, t0, bar * 1.02, freq(m) * 1.006, 0.05);
        }
        // A faint space wash between chords.
        noiseBurst(base, t0, bar, 0.02, 0.015);

        // Gentle bass pulse on beats 1 and 3.
        bass(base, t0, beat * 1.9, freq(triad[0] - 12), 0.30);
        bass(base, t0 + 2 * beat, beat * 1.9, freq(triad[0] - 12), 0.26);

        // Soft arpeggio, played in the base layer.
        int[] order = {0, 1, 2, 1, 0, 2, 1, 2};
        for (int s = 0; s < 8; s++) {
            pluck(base, t0 + s * beat / 2, beat * 0.9, freq(triad[order[s]] + 12), 0.06, 0.3);
        }

        // Cosmic melody: a phrase that shifts every bar, with a rest on odd bars so it can breathe.
        int[] shape = {0, 2, 4, 2, 5, 4, 2, 1};
        for (int s = 0; s < 4; s++) {
            if (b % 2 == 1 && s == 3) continue;
            int deg = d + shape[(2 * s + b) % shape.length] + 7;
            pluck(lift, t0 + s * beat, beat * 1.6, freq(note(t, deg)), 0.10, 0.8);
        }

        // Sparkles that catch the light on the off-beats.
        bell(lift, t0 + 1.5 * beat, beat * 2, freq(triad[2] + 24), 0.05);
        bell(lift, t0 + 3.5 * beat, beat * 1.5, freq(triad[1] + 24), 0.04);

        // Light, friendly beat that stays under the melody.
        kick(lift, t0, 0.22);
        kick(lift, t0 + 2 * beat, 0.22);
        snare(lift, t0 + beat, 0.09);
        snare(lift, t0 + 3 * beat, 0.09);
        for (int k = 0; k < 8; k++) hat(lift, t0 + k * beat / 2, 0.025);
    }

    private static void arpeggio(float[] dst, Theme t, int[] triad, double t0, double bar) {
        int steps = t.rhythm == 0 ? 8 : t.rhythm == 1 ? 16 : 4;
        double step = bar / steps;
        int[] order = {0, 1, 2, 1};
        for (int s = 0; s < steps; s++) {
            int m = triad[order[s % order.length]] + 12;
            pluck(dst, t0 + s * step, step * 1.8, freq(m), 0.12, 0.45);
        }
    }

    private static void melody(float[] dst, Theme t, int d, int b, double t0, double bar) {
        double step = bar / 8;
        for (int s = 0; s < 8; s++) {
            if (t.rhythm == 2 && s % 2 == 1) continue;          // slow tracks play quarter notes
            int deg = d + MOTIF[(s + 3 * b) % MOTIF.length] + 7;  // one octave up
            pluck(dst, t0 + s * step, step * 1.5, freq(note(t, deg)), 0.10, 0.8);
        }
    }

    private static void drums(float[] dst, double t0, double beat) {
        for (int k = 0; k < 4; k++) {
            double tk = t0 + k * beat;
            if (k % 2 == 0) kick(dst, tk, 0.55);
            else snare(dst, tk, 0.28);
            hat(dst, tk, 0.10);
            hat(dst, tk + beat / 2, 0.06);
        }
    }

    private static void bossStabs(float[] dst, int[] triad, double t0, double beat) {
        kick(dst, t0, 0.60);
        kick(dst, t0 + 2 * beat, 0.60);
        brass(dst, t0, beat * 0.45, freq(triad[0] + 12), 0.14);
        brass(dst, t0 + 1.5 * beat, beat * 0.45, freq(triad[1] + 12), 0.12);
        brass(dst, t0 + 3 * beat, beat * 0.90, freq(triad[2] + 12), 0.12);
    }

    private static void fanfare(float[] dst, int[] triad, double t0, double bar) {
        for (int m : triad) brass(dst, t0, bar * 0.5, freq(m + 12), 0.08);
        bell(dst, t0 + bar * 0.5, bar * 0.5, freq(triad[0] + 24), 0.06);
    }

    /** The engine: a steady low hum with a gentle pulse and a soft rumble, looped exactly. */
    private static byte[] engine() {
        if (engineBytes == null) engineBytes = toPcm(renderEngine());
        return engineBytes;
    }

    private static float[] renderEngine() {
        int n = (int) RATE;                      // exactly one second, so every tone fits the loop
        float[] raw = new float[n];
        for (int i = 0; i < n; i++) raw[i] = (float) noise(i + 9000);
        float[] s = new float[n];
        double st = 0;
        for (int pass = 0; pass < 2; pass++) {   // two passes so the filter state wraps around the loop
            for (int i = 0; i < n; i++) {
                st += 0.06 * (raw[i] - st);
                if (pass == 1) s[i] = (float) st;
            }
        }
        for (int i = 0; i < n; i++) {
            double pulse = 0.85 + 0.15 * Math.sin(2 * Math.PI * 8 * i / (double) n);
            double hum = 0.45 * Math.sin(2 * Math.PI * 110 * i / (double) n)
                       + 0.25 * Math.sin(2 * Math.PI * 165 * i / (double) n)
                       + 0.12 * Math.sin(2 * Math.PI * 220 * i / (double) n);
            s[i] = (float) (pulse * (hum * 0.6 + s[i] * 2.2));
        }
        normalize(new float[][]{s}, 0.7f);
        return s;
    }

    // ================================================================ synth voices
    // Each voice adds into dst starting at t0 seconds. Writes past the end are ignored.

    private static void pad(float[] dst, double t0, double dur, double f, double vol) {
        int start = (int) (t0 * RATE), n = (int) (dur * RATE);
        double w = 2 * Math.PI * f / RATE;
        for (int i = 0; i < n && start + i < dst.length; i++) {
            double t = i / (double) RATE;
            double env = Math.min(1, t / 0.30) * Math.min(1, Math.max(0, (dur - t) / 0.50));
            double s = Math.sin(w * i) + 0.4 * Math.sin(2 * w * i) + 0.25 * Math.sin(w * 1.004 * i);
            dst[start + i] += (float) (vol * env * s);
        }
    }

    private static void pluck(float[] dst, double t0, double dur, double f, double vol, double bright) {
        int start = (int) (t0 * RATE), n = (int) (dur * RATE);
        double w = 2 * Math.PI * f / RATE;
        for (int i = 0; i < n && start + i < dst.length; i++) {
            double t = i / (double) RATE;
            double env = Math.min(1, t / 0.004) * Math.exp(-4.0 * t / dur);
            double s = Math.sin(w * i) + bright * 0.5 * Math.sin(2 * w * i) + bright * 0.25 * Math.sin(3 * w * i);
            dst[start + i] += (float) (vol * env * s * 0.7);
        }
    }

    /** Glassy, slightly inharmonic bell tone. Good for sparkles and magic. */
    private static void bell(float[] dst, double t0, double dur, double f, double vol) {
        int start = (int) (t0 * RATE), n = (int) (dur * RATE);
        double w = 2 * Math.PI * f / RATE;
        for (int i = 0; i < n && start + i < dst.length; i++) {
            double t = i / (double) RATE;
            double env = Math.min(1, t / 0.002);
            double s = Math.exp(-3 * t / dur) * Math.sin(w * i)
                     + 0.5 * Math.exp(-6 * t / dur) * Math.sin(2.76 * w * i)
                     + 0.25 * Math.exp(-9 * t / dur) * Math.sin(5.40 * w * i);
            dst[start + i] += (float) (vol * env * s * 0.6);
        }
    }

    private static void bass(float[] dst, double t0, double dur, double f, double vol) {
        int start = (int) (t0 * RATE), n = (int) (dur * RATE);
        double w = 2 * Math.PI * f / RATE;
        for (int i = 0; i < n && start + i < dst.length; i++) {
            double t = i / (double) RATE;
            double env = Math.min(1, t / 0.01) * Math.exp(-2.2 * t / dur);
            double s = Math.tanh(1.3 * (Math.sin(w * i) + 0.35 * Math.sin(3 * w * i)));
            dst[start + i] += (float) (vol * env * s * 0.6);
        }
    }

    /** Bright, friendly brass: a few harmonics with a soft attack and release. */
    private static void brass(float[] dst, double t0, double dur, double f, double vol) {
        int start = (int) (t0 * RATE), n = (int) (dur * RATE);
        double w = 2 * Math.PI * f / RATE;
        for (int i = 0; i < n && start + i < dst.length; i++) {
            double t = i / (double) RATE;
            double env = Math.min(1, t / 0.025) * Math.exp(-1.0 * t / dur)
                       * Math.min(1, Math.max(0, (dur - t) / 0.05));
            double s = 0;
            for (int h = 1; h <= 5; h++) s += Math.sin(w * h * i) / h;
            dst[start + i] += (float) (vol * env * Math.tanh(1.6 * s));
        }
    }

    private static void kick(float[] dst, double t0, double vol) {
        int start = (int) (t0 * RATE), n = (int) (0.30 * RATE);
        double ph = 0;
        for (int i = 0; i < n && start + i < dst.length; i++) {
            double t = i / (double) RATE;
            ph += 2 * Math.PI * (50 + 80 * Math.exp(-t * 28)) / RATE;
            dst[start + i] += (float) (vol * Math.exp(-t * 11) * Math.sin(ph));
        }
    }

    private static void snare(float[] dst, double t0, double vol) {
        int start = (int) (t0 * RATE), n = (int) (0.20 * RATE);
        for (int i = 0; i < n && start + i < dst.length; i++) {
            double t = i / (double) RATE;
            double tone = Math.sin(2 * Math.PI * 190 * t) * Math.exp(-t * 20) * 0.4;
            double hiss = noise(start + i) * Math.exp(-t * 24) * 0.8;
            dst[start + i] += (float) (vol * (hiss + tone));
        }
    }

    private static void hat(float[] dst, double t0, double vol) {
        int start = (int) (t0 * RATE), n = (int) (0.06 * RATE);
        for (int i = 0; i < n && start + i < dst.length; i++) {
            double t = i / (double) RATE;
            double x = noise(start + i) - noise(start + i - 1);   // high-passed noise
            dst[start + i] += (float) (vol * Math.exp(-t * 65) * x * 0.5);
        }
    }

    /** A pitch sweep from f0 to f1 with a fast attack and a decaying tail. */
    private static void sweep(float[] dst, double t0, double dur, double f0, double f1, double vol) {
        int start = (int) (t0 * RATE), n = (int) (dur * RATE);
        double ph = 0;
        for (int i = 0; i < n && start + i < dst.length; i++) {
            double t = i / (double) RATE, p = t / dur;
            ph += 2 * Math.PI * (f0 + (f1 - f0) * p) / RATE;
            double env = Math.min(1, t / 0.004) * Math.exp(-3 * p);
            dst[start + i] += (float) (vol * env * Math.sin(ph));
        }
    }

    /** Filtered noise. A lower cutoff gives a softer, darker whoosh. */
    private static void noiseBurst(float[] dst, double t0, double dur, double vol, double cutoff) {
        int start = (int) (t0 * RATE), n = (int) (dur * RATE);
        double lp = 0;
        for (int i = 0; i < n && start + i < dst.length; i++) {
            double t = i / (double) RATE;
            lp += cutoff * (noise(start + i) - lp);
            double env = Math.exp(-3 * t / dur) * Math.min(1, t / 0.002);
            dst[start + i] += (float) (vol * env * lp * 2);
        }
    }

    /** A rising hum that swells and then cuts, used for the launch. */
    private static void riser(float[] dst, double t0, double dur, double vol) {
        int start = (int) (t0 * RATE), n = (int) (dur * RATE);
        double ph = 0, lp = 0;
        for (int i = 0; i < n && start + i < dst.length; i++) {
            double t = i / (double) RATE, p = t / dur;
            ph += 2 * Math.PI * (60 + 500 * p * p) / RATE;
            lp += (0.02 + 0.5 * p * p) * (noise(start + i) - lp);
            double env = Math.min(1, t / 0.05) * (0.3 + 0.7 * p) * Math.min(1, (1 - p) / 0.08);
            dst[start + i] += (float) (vol * env * (Math.sin(ph) * 0.5 + lp * 1.6));
        }
    }

    /** Deterministic pseudo-random value in [-1, 1). Depends only on the index, so it is thread-safe. */
    private static double noise(long i) {
        long x = i * 0x9E3779B97F4A7C15L;
        x ^= (x >>> 31);
        x *= 0xBF58476D1CE4E5B9L;
        x ^= (x >>> 29);
        return ((x & 0xFFFFFFL) / 8388608.0) - 1.0;
    }

    // ================================================================ processing

    /** Short room reverb for effects. Adds a soft tail after the dry sound. */
    private static float[] addRoom(float[] dry) {
        float[] out = dry.clone();
        int[] taps = {(int) (0.023 * RATE), (int) (0.041 * RATE), (int) (0.067 * RATE)};
        double[] gain = {0.30, 0.20, 0.12};
        for (int k = 0; k < taps.length; k++) {
            for (int i = 0; i < dry.length; i++) {
                int j = i + taps[k];
                if (j < out.length) out[j] += dry[i] * gain[k];
            }
        }
        return out;
    }

    /** Reverb that wraps around the loop, so a looping track repeats without a click. */
    private static void wrapReverb(float[] x) {
        float[] src = x.clone();
        int n = x.length;
        int[] taps = {(int) (0.047 * RATE), (int) (0.089 * RATE), (int) (0.151 * RATE)};
        double[] gain = {0.35, 0.25, 0.15};
        for (int k = 0; k < taps.length; k++) {
            for (int i = 0; i < n; i++) x[(i + taps[k]) % n] += src[i] * gain[k];
        }
    }

    private static void normalize(float[][] layers, float peak) {
        float max = 0.0001f;
        for (float[] l : layers) for (float v : l) max = Math.max(max, Math.abs(v));
        float k = peak / max;
        for (float[] l : layers) for (int i = 0; i < l.length; i++) l[i] *= k;
    }

    private static float[] trimmed(float[] s) {
        int last = s.length - 1;
        while (last > 0 && Math.abs(s[last]) < 1e-4f) last--;
        return Arrays.copyOf(s, Math.min(s.length, last + 1 + (int) (0.02 * RATE)));
    }

    private static byte[] toPcm(float[] s) {
        byte[] out = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            int v = Math.round(Math.max(-1f, Math.min(1f, s[i])) * 32767f);
            out[2 * i] = (byte) v;
            out[2 * i + 1] = (byte) (v >> 8);
        }
        return out;
    }

    private static Clip openClip(byte[] pcm) throws Exception {
        Clip c = AudioSystem.getClip();
        c.open(new AudioInputStream(new ByteArrayInputStream(pcm), FORMAT, pcm.length / 2));
        return c;
    }

    private static void setGain(Clip c, float linear) {
        if (c == null) return;
        try {
            FloatControl ctl = (FloatControl) c.getControl(FloatControl.Type.MASTER_GAIN);
            float db = linear <= 0.0005f ? ctl.getMinimum() : (float) (20 * Math.log10(linear));
            ctl.setValue(Math.max(ctl.getMinimum(), Math.min(ctl.getMaximum(), db)));
        } catch (Exception ignored) { }
    }

    // ================================================================ small helpers

    private static int note(Theme t, int k) {
        return t.root + t.scale[Math.floorMod(k, 7)] + 12 * Math.floorDiv(k, 7);
    }

    private static double freq(int midi) {
        return 440.0 * Math.pow(2, (midi - 69) / 12.0);
    }

    private static int clampLevel(int v) { return Math.max(0, Math.min(10, v)); }

    private static float lin(int level) {
        float x = clampLevel(level) / 10f;
        return x * x;                          // squared, so the slider feels even to the ear
    }

    private static float clamp01(float v) { return Math.max(0f, Math.min(1f, v)); }
}