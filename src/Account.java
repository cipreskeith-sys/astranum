
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Base class for every kind of account in ASTRANUM.
 *
 * Demonstrates ENCAPSULATION (private fields + validated getters/setters),
 * INHERITANCE (PlayerAccount and GuestAccount extend it) and
 * POLYMORPHISM (abstract methods implemented differently per subclass).
 */
public abstract class Account {
    public static final int MAX_LEVEL = 8;
    public static final int STARTING_COINS = 20000;
    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("MMM d, yyyy  HH:mm").withZone(ZoneId.systemDefault());

    // default look = white suit + blue visor (same as the game's first swatches)
    public static final int DEFAULT_SUIT  = 0xFFF5F5FA;
    public static final int DEFAULT_VISOR = 0xFF3C8CE6;

    private final String username;
    private String displayName;
    private int suitRGB = DEFAULT_SUIT;
    private int visorRGB = DEFAULT_VISOR;
    private int avatar, frame, pilotTitle, theme;
    private int highScore;
    private int unlockedLevel = 1;
    private int gamesPlayed;
    private int totalStars;
    private int coins = STARTING_COINS;
    private long createdAt;
    private long lastLogin;
    /** Bit i is set when memory fragment i (0 = Mercury ... 7 = Neptune) has been recovered. */
    private int storyMask;
    private boolean introSeen;
    public static final int STORY_FRAGMENTS = 8;

    protected Account(String username, String displayName) {
        this.username = username;
        this.displayName = displayName;
        this.createdAt = System.currentTimeMillis();
        this.lastLogin = this.createdAt;
    }

    // ---------- polymorphic behaviour ----------
    /** Short role label shown on the account screen. */
    public abstract String getRole();
    /** Whether this account's progress is written to disk. */
    public abstract boolean canSaveProgress();
    /** Rank title earned from progress. */
    public abstract String getRankTitle();

    // ---------- getters ----------
    public String getUsername()    { return username; }
    public String getDisplayName() { return displayName; }
    public int getSuitRGB()        { return suitRGB; }
    public int getVisorRGB()       { return visorRGB; }
    public int getAvatar()         { return avatar; }
    public int getFrame()          { return frame; }
    public int getPilotTitle()     { return pilotTitle; }
    public int getTheme()          { return theme; }
    public int getHighScore()      { return highScore; }
    public int getUnlockedLevel()  { return unlockedLevel; }
    public int getGamesPlayed()    { return gamesPlayed; }
    public int getTotalStars()     { return totalStars; }
    public int getCoins()          { return coins; }
    public long getCreatedAt()     { return createdAt; }
    public int getStoryMask()      { return storyMask; }
    public boolean hasSeenIntro()  { return introSeen; }
    public void markIntroSeen()    { introSeen = true; }
    void restoreIntro(boolean seen) { introSeen = seen; }
    public int storyCount()        { return Integer.bitCount(storyMask); }
    public boolean hasStoryFragment(int index) {
        return index >= 0 && index < STORY_FRAGMENTS && (storyMask & (1 << index)) != 0;
    }
    public long getLastLogin()     { return lastLogin; }
    public String getCreatedText() { return FMT.format(Instant.ofEpochMilli(createdAt)); }
    public String getLastLoginText(){ return FMT.format(Instant.ofEpochMilli(lastLogin)); }

    // ---------- validated setters ----------
    public void setDisplayName(String n) {
        if (n == null) return;
        n = n.trim();
        if (!n.isEmpty()) this.displayName = n.length() > 16 ? n.substring(0, 16) : n;
    }
    public void setSuitRGB(int rgb)  { this.suitRGB = rgb; }
    public void setVisorRGB(int rgb) { this.visorRGB = rgb; }
    public void setAvatar(int value)     { avatar = PilotArt.clamp(value, PilotArt.AVATAR_COUNT); }
    public void setFrame(int value)      { frame = PilotArt.clamp(value, PilotArt.FRAME_COUNT); }
    public void setPilotTitle(int value) { pilotTitle = PilotArt.clamp(value, PilotArt.TITLE_COUNT); }
    public void setTheme(int value)      { theme = PilotArt.clamp(value, PilotArt.THEME_COUNT); }
    void restoreProfile(int avatar, int frame, int pilotTitle, int theme) {
        setAvatar(avatar); setFrame(frame); setPilotTitle(pilotTitle); setTheme(theme);
    }
    /** Only ever raises the best score. */
    public void submitScore(int s)   { if (s > highScore) highScore = s; }
    /** Only ever raises the unlocked level, clamped to 1..MAX_LEVEL. */
    public void unlockLevel(int lvl) { unlockedLevel = Math.max(unlockedLevel, Math.max(1, Math.min(MAX_LEVEL, lvl))); }
    public void recordGame()         { gamesPlayed++; }
    public void addStars(int n)      { if (n > 0) totalStars += n; }
    public void addCoins(int amount) {
        if (amount > 0) coins = coins > Integer.MAX_VALUE - amount ? Integer.MAX_VALUE : coins + amount;
    }
    public boolean spendCoins(int amount) {
        if (amount <= 0 || coins < amount) return false;
        coins -= amount;
        return true;
    }
    public void touchLogin()         { lastLogin = System.currentTimeMillis(); }
    /** Records a recovered memory fragment. Returns true only the first time it is recovered. */
    public boolean addStoryFragment(int index) {
        if (index < 0 || index >= STORY_FRAGMENTS) return false;
        int bit = 1 << index;
        if ((storyMask & bit) != 0) return false;
        storyMask |= bit;
        return true;
    }

    /** Used by AccountManager when reading a stored record. */
    void restoreStats(int suit, int visor, int high, int unlocked, int games, int stars, long created, long login) {
        restoreStats(suit, visor, high, unlocked, games, stars, created, login, STARTING_COINS);
    }

    void restoreStats(int suit, int visor, int high, int unlocked, int games, int stars,
                      long created, long login, int coins) {
        restoreStats(suit, visor, high, unlocked, games, stars, created, login, coins, 0);
    }

    void restoreStats(int suit, int visor, int high, int unlocked, int games, int stars,
                      long created, long login, int coins, int storyMask) {
        this.suitRGB = suit; this.visorRGB = visor; this.highScore = Math.max(0, high);
        this.unlockedLevel = Math.max(1, Math.min(MAX_LEVEL, unlocked));
        this.gamesPlayed = Math.max(0, games); this.totalStars = Math.max(0, stars);
        this.coins = Math.max(0, coins);
        this.storyMask = storyMask & ((1 << STORY_FRAGMENTS) - 1);
        this.createdAt = created; this.lastLogin = login;
    }

    @Override public String toString() { return getRole() + "[" + username + "]"; }
}
