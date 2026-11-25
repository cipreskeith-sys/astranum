
/** A registered player. Has a password and its progress is saved to disk. */
public class PlayerAccount extends Account {
    private String salt;
    private String passwordHash;

    public PlayerAccount(String username, String displayName, String salt, String passwordHash) {
        super(username, displayName);
        this.salt = salt;
        this.passwordHash = passwordHash;
    }

    public boolean verifyPassword(String password) {
        return PasswordUtil.matches(password, salt, passwordHash);
    }

    public void changePassword(String newPassword) {
        this.salt = PasswordUtil.newSalt();
        this.passwordHash = PasswordUtil.hash(newPassword, salt);
    }

    String getSalt() { return salt; }
    String getPasswordHash() { return passwordHash; }

    @Override public String getRole() { return "REGISTERED PILOT"; }
    @Override public boolean canSaveProgress() { return true; }

    @Override public String getRankTitle() {
        String[] ranks = {"Cadet", "Pilot", "Navigator", "Captain", "Commander", "Admiral", "Star Marshal", "Legend"};
        return ranks[Math.max(0, Math.min(ranks.length - 1, getUnlockedLevel() - 1))];
    }
}
