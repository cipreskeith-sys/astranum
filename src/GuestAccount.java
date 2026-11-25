
/** A temporary session. No password, nothing is written to disk. */
public class GuestAccount extends Account {
    public GuestAccount() { super("guest", "GUEST"); }

    @Override public String getRole() { return "GUEST (NOT SAVED)"; }
    @Override public boolean canSaveProgress() { return false; }
    @Override public String getRankTitle() { return "Visitor"; }
}
