
import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Handles every account operation (CRUD + login/logout) and file storage.
 *
 *   Create : register()
 *   Read   : getCurrent(), count()
 *   Update : updateDisplayName(), changePassword(), save()
 *   Delete : deleteCurrent()
 *   Login / Logout : login(), loginGuest(), logout()
 *
 * Accounts are stored in  <user home>/.astranum/accounts.dat  so they survive
 * closing and re-opening the game.
 */
public class AccountManager {
    private final Path file;
    private final Map<String, PlayerAccount> accounts = new LinkedHashMap<>();
    private Account current;
    /** True once the first registered pilot has claimed the old single-file story progress. */
    private boolean legacyStoryClaimed;
    static final String LEGACY_CLAIM_MARK = "#legacy_story_claimed";

    public AccountManager() { this(Paths.get(System.getProperty("user.home"), ".astranum", "accounts.dat")); }

    public AccountManager(Path file) {
        this.file = file;
        load();
    }

    // ================= CREATE =================
    public PlayerAccount register(String username, String displayName, String password, String confirm)
            throws AccountException {
        username = username == null ? "" : username.trim();
        if (!username.matches("[A-Za-z0-9_]{3,16}"))
            throw new AccountException("Username: 3-16 letters, numbers or _");
        if (accounts.containsKey(username.toLowerCase()))
            throw new AccountException("That username is already taken.");
        if (password == null || password.length() < 4)
            throw new AccountException("Password must be at least 4 characters.");
        if (!password.equals(confirm))
            throw new AccountException("Passwords do not match.");
        if (displayName == null || displayName.trim().isEmpty()) displayName = username;

        String salt = PasswordUtil.newSalt();
        PlayerAccount acc = new PlayerAccount(username, displayName.trim(), salt, PasswordUtil.hash(password, salt));
        acc.setDisplayName(displayName);
        accounts.put(username.toLowerCase(), acc);
        current = acc;
        save();
        return acc;
    }

    // ================= LOGIN / LOGOUT =================
    public PlayerAccount login(String username, String password) throws AccountException {
        PlayerAccount acc = accounts.get(username == null ? "" : username.trim().toLowerCase());
        if (acc == null || password == null || !acc.verifyPassword(password))
            throw new AccountException("Wrong username or password.");
        acc.touchLogin();
        current = acc;
        save();
        return acc;
    }

    public GuestAccount loginGuest() {
        GuestAccount g = new GuestAccount();
        current = g;
        return g;
    }

    public void logout() {
        save();
        current = null;
    }

    // ================= READ =================
    public Account getCurrent()  { return current; }
    public boolean isLoggedIn()  { return current != null; }
    public int count()           { return accounts.size(); }
    public boolean isLegacyStoryClaimed() { return legacyStoryClaimed; }

    /**
     * One-time migration: the first registered pilot to log in after the update receives the
     * fragments from the old global story file. Returns false if it was already claimed or
     * the current account cannot hold progress (guests).
     */
    public boolean claimLegacyStory(int legacyMask) {
        if (legacyStoryClaimed || !(current instanceof PlayerAccount)) return false;
        for (int i = 0; i < Account.STORY_FRAGMENTS; i++) {
            if ((legacyMask & (1 << i)) != 0) current.addStoryFragment(i);
        }
        legacyStoryClaimed = true;
        save();
        return true;
    }

    // ================= UPDATE =================
    public void updateDisplayName(String name) throws AccountException {
        requireRegistered();
        if (name == null || name.trim().isEmpty()) throw new AccountException("Name cannot be empty.");
        current.setDisplayName(name);
        save();
    }

    public void changePassword(String oldPw, String newPw, String confirm) throws AccountException {
        PlayerAccount acc = requireRegistered();
        if (!acc.verifyPassword(oldPw == null ? "" : oldPw)) throw new AccountException("Current password is wrong.");
        if (newPw == null || newPw.length() < 4) throw new AccountException("New password needs 4+ characters.");
        if (!newPw.equals(confirm)) throw new AccountException("New passwords do not match.");
        acc.changePassword(newPw);
        save();
    }

    // ================= DELETE =================
    public void deleteCurrent(String password) throws AccountException {
        PlayerAccount acc = requireRegistered();
        if (!acc.verifyPassword(password == null ? "" : password)) throw new AccountException("Wrong password.");
        accounts.remove(acc.getUsername().toLowerCase());
        current = null;
        writeFile();
    }

    private PlayerAccount requireRegistered() throws AccountException {
        if (!(current instanceof PlayerAccount)) throw new AccountException("Guests have no account to change.");
        return (PlayerAccount) current;
    }

    // ================= STORAGE =================
    /** Writes the file, but only if the active account is a saveable one (polymorphism). */
    public boolean save() {
        if (current != null && !current.canSaveProgress()) return true;
        return writeFile();
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
    private static String dec(String s) { return URLDecoder.decode(s, StandardCharsets.UTF_8); }

    private boolean writeFile() {
        try {
            Files.createDirectories(file.getParent());
            List<String> lines = new ArrayList<>();
            for (PlayerAccount a : accounts.values()) {
                lines.add(String.join("|", enc(a.getUsername()), enc(a.getDisplayName()), a.getSalt(), a.getPasswordHash(),
                        "" + a.getSuitRGB(), "" + a.getVisorRGB(), "" + a.getHighScore(), "" + a.getUnlockedLevel(),
                        "" + a.getGamesPlayed(), "" + a.getTotalStars(), "" + a.getCreatedAt(), "" + a.getLastLogin(),
                        "credits=" + a.getCoins(), "story=" + a.getStoryMask(), "intro=" + (a.hasSeenIntro() ? 1 : 0),
                        "avatar=" + a.getAvatar(), "frame=" + a.getFrame(),
                        "title=" + a.getPilotTitle(), "theme=" + a.getTheme()));
            }
            if (legacyStoryClaimed) lines.add(LEGACY_CLAIM_MARK);
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(tmp, lines, StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            System.err.println("Could not save accounts: " + e.getMessage());
            return false;
        }
    }

    private void load() {
        accounts.clear();
        if (!Files.exists(file)) return;
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.equals(LEGACY_CLAIM_MARK)) { legacyStoryClaimed = true; continue; }
                String[] p = line.split("\\|", -1);
                if (p.length < 12) continue;
                try {
                    PlayerAccount a = new PlayerAccount(dec(p[0]), dec(p[1]), p[2], p[3]);
                    a.restoreStats(Integer.parseInt(p[4]), Integer.parseInt(p[5]), Integer.parseInt(p[6]),
                            Integer.parseInt(p[7]), Integer.parseInt(p[8]), Integer.parseInt(p[9]),
                            Long.parseLong(p[10]), Long.parseLong(p[11]), storedCoins(p), storedStory(p));
                    a.restoreIntro(storedIntro(p));
                    a.restoreProfile(storedInt(p, "avatar=", 0), storedInt(p, "frame=", 0),
                            storedInt(p, "title=", 0), storedInt(p, "theme=", 0));
                    accounts.put(a.getUsername().toLowerCase(), a);
                } catch (NumberFormatException skip) { /* ignore corrupt line */ }
            }
        } catch (IOException e) {
            System.err.println("Could not read accounts: " + e.getMessage());
        }
    }

    /** Story fragments are an optional "story=N" field; older files simply have none. */
    private static int storedStory(String[] fields) {
        for (int i = 12; i < fields.length; i++) {
            if (!fields[i].startsWith("story=")) continue;
            try {
                return Integer.parseInt(fields[i].substring("story=".length()));
            } catch (NumberFormatException ex) {
                System.err.println("Invalid saved story progress; starting with no fragments.");
                return 0;
            }
        }
        return 0;
    }

    private static boolean storedIntro(String[] fields) {
        for (int i = 12; i < fields.length; i++) {
            if (fields[i].startsWith("intro=")) return fields[i].equals("intro=1");
        }
        return false;
    }

    private static int storedCoins(String[] fields) {
        for (int i = 12; i < fields.length; i++) {
            if (!fields[i].startsWith("credits=")) continue;
            try {
                return Math.max(0, Integer.parseInt(fields[i].substring("credits=".length())));
            } catch (NumberFormatException ex) {
                System.err.println("Invalid saved credit balance; using the starter balance.");
                return Account.STARTING_COINS;
            }
        }
        return Account.STARTING_COINS;
    }

    /** Optional "key=N" field. Older save files simply don't have it, so the fallback is used. */
    private static int storedInt(String[] fields, String key, int fallback) {
        for (int i = 12; i < fields.length; i++) {
            if (fields[i].startsWith(key)) {
                try { return Integer.parseInt(fields[i].substring(key.length())); }
                catch (NumberFormatException ex) { return fallback; }
            }
        }
        return fallback;
    }
}
