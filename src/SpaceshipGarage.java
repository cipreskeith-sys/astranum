import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import java.util.Set;

/**
 * ASTRANUM - SPACESHIP GARAGE
 * ------------------------------------------------------------------------
 * Drop this file into your project's source folder (same package as your
 * other screens - add a "package ..." line at the top if you use packages).
 *
 * HOW TO CONNECT IT TO YOUR GAME (3 steps)
 *
 * 1) Implement SpaceshipGarage.Host using YOUR existing player/account classes:
 *
 *      SpaceshipGarage.Host host = new SpaceshipGarage.Host() {
 *          public String  getUsername()     { return Session.getUser().getName(); }
 *          public boolean isGuest()         { return Session.getUser().isGuest(); }
 *          public int     getCoins()        { return Session.getUser().getCoins(); }
 *          public boolean spendCoins(int n) {                  // must never go negative
 *              if (n <= 0 || Session.getUser().getCoins() < n) return false;
 *              Session.getUser().setCoins(Session.getUser().getCoins() - n);
 *              Session.save();                                  // your existing save call
 *              return true;
 *          }
 *          public int     getBestScore()    { return Session.getUser().getBestScore(); }
 *          public int     getPilotLevel()   { return Session.getUser().getLevel(); }
 *          public double  getLevelProgress(){ return Session.getUser().getLevelProgress(); } // 0..1
 *          public void    onHome()          { cards.show(root, "MAIN_MENU"); }
 *          public void    onBack()          { cards.show(root, previousScreen); }
 *      };
 *
 * 2) Add the panel to your existing CardLayout / main frame (NO new JFrame):
 *
 *      SpaceshipGarage garage = new SpaceshipGarage(host);
 *      root.add(garage, "GARAGE");
 *
 * 3) In your Solo submenu's SPACESHIP GARAGE button ActionListener:
 *
 *      garage.refresh();                 // reloads the current player's garage data
 *      cards.show(root, "GARAGE");
 *
 * The game can read the equipped ship at any time with:
 *      String id   = SpaceshipGarage.getEquippedShipId(username, isGuest);
 *      int[] stats = SpaceshipGarage.getEquippedStats(username, isGuest);
 *                    // {maxSpeed, shield, acceleration, durability} incl. upgrades
 *
 * Ownership, equipped ship and upgrade levels are saved per player in
 *      <user home>/.astranum/garage_<username>.properties
 * Guests keep their garage only for the current session (not written to disk).
 * Coins are NOT stored here - they always come from / go to your Host.
 *
 * Run this file directly (main method) to preview the garage on its own.
 */
public class SpaceshipGarage extends JPanel {

    // =====================================================================
    //  HOST INTERFACE (bridge to the existing game)
    // =====================================================================
    public interface Host {
        String getUsername();
        boolean isGuest();
        int getCoins();
        /** Deduct coins. Return false (and change nothing) if funds are insufficient. */
        boolean spendCoins(int amount);
        int getBestScore();
        default int getStars() { return 0; }
        int getPilotLevel();
        default String getDisplayName() { return getUsername(); }
        default int getAvatar() { return 0; }
        default int getFrame() { return 0; }
        default int getPilotTitle() { return 0; }
        default int getTheme() { return 0; }
        default String getRankTitle() { return "CADET"; }
        /** Progress to next pilot level, 0.0 - 1.0 */
        double getLevelProgress();
        void onHome();
        void onBack();
        /** Optional: called after the player equips a ship. */
        default void onEquipChanged(String shipId) { }
    }

    // =====================================================================
    //  SPACESHIP DATA
    // =====================================================================
    public enum Rarity {
        COMMON("COMMON", new Color(175, 185, 200)),
        RARE("RARE", new Color(70, 160, 255)),
        EPIC("EPIC", new Color(185, 100, 255)),
        LEGENDARY("LEGENDARY", new Color(255, 205, 70));
        final String label; final Color color;
        Rarity(String l, Color c) { label = l; color = c; }
    }

    public enum Stat {
        SPEED("MAX SPEED", 2500), SHIELD("SHIELD", 2000),
        ACCELERATION("ACCELERATION", 2000), DURABILITY("DURABILITY", 2200);
        final String label; final int baseCost;
        Stat(String l, int c) { label = l; baseCost = c; }
    }

    public static final int MAX_UPGRADE_LEVEL = 5;
    public static final int POINTS_PER_LEVEL = 15;
    public static final int STAT_BAR_MAX = 400;
    /** A repair kit restores one lost heart when a planet starts. */
    public static final int REPAIR_KIT_PRICE = 1500;
    public static final int MAX_REPAIR_KITS = 3;

    /** Cost to go from `level` to `level + 1`. */
    public static int upgradeCost(Stat s, int level) { return s.baseCost * (level + 1); }

    public static final class ShipDef {
        public final String id, name, description, abilityName, abilityDesc;
        public final Rarity rarity;
        public final int price;
        public final boolean startsOwned;
        public final int[] base; // speed, shield, acceleration, durability
        final Color primary, secondary, accent;
        final int style;

        ShipDef(String id, String name, Rarity r, int price, boolean owned, int[] base, String desc,
                String abilityName, String abilityDesc, Color p, Color s, Color a, int style) {
            this.id = id; this.name = name; this.rarity = r; this.price = price; this.startsOwned = owned;
            this.base = base; this.description = desc; this.abilityName = abilityName;
            this.abilityDesc = abilityDesc; this.primary = p; this.secondary = s; this.accent = a;
            this.style = style;
        }
    }

    public static final List<ShipDef> CATALOG;
    static {
        List<ShipDef> l = new ArrayList<>();
        l.add(new ShipDef("astro_falcon", "ASTRO FALCON", Rarity.COMMON, 0, true,
                new int[]{220, 180, 160, 200},
                "A reliable ship for new pilots. Balanced and easy to handle.",
                "BOOST DASH", "Increase speed for a short time.",
                new Color(235, 240, 250), new Color(50, 110, 220), new Color(60, 220, 255), 0));
        l.add(new ShipDef("orbital_eagle", "ORBITAL EAGLE", Rarity.RARE, 0, true,
                new int[]{210, 170, 260, 180},
                "A razor-sharp interceptor with explosive acceleration out of every turn.",
                "AFTERBURN", "Instantly max out acceleration for 3 seconds.",
                new Color(45, 45, 58), new Color(210, 35, 55), new Color(255, 80, 80), 1));
        l.add(new ShipDef("void_racer", "VOID RACER", Rarity.EPIC, 50000, false,
                new int[]{320, 140, 220, 150},
                "Built for pure velocity. Fragile hull, unmatched top speed.",
                "VOID SLIP", "Phase through the next hazard unharmed.",
                new Color(95, 50, 190), new Color(35, 20, 80), new Color(210, 130, 255), 2));
        l.add(new ShipDef("star_defender", "STAR DEFENDER", Rarity.RARE, 75000, false,
                new int[]{180, 300, 130, 320},
                "A heavy escort frigate wrapped in layered shielding and armor plating.",
                "AEGIS FIELD", "Absorb all damage for a short time.",
                new Color(238, 228, 205), new Color(215, 165, 55), new Color(255, 215, 95), 3));
        l.add(new ShipDef("galaxy_drifter", "GALAXY DRIFTER", Rarity.LEGENDARY, 100000, false,
                new int[]{260, 240, 240, 260},
                "An advanced deep-space exploration vessel with a prototype warp core.",
                "WARP SCAN", "Reveals nearby pickups and briefly slows hazards.",
                new Color(30, 34, 40), new Color(40, 205, 95), new Color(100, 255, 150), 4));
        l.add(new ShipDef("nebula_sprinter", "NEBULA SPRINTER", Rarity.EPIC, 60000, false,
                new int[]{300, 150, 240, 160},
                "A sleek racer that leaves a trail of nebula dust at full throttle.",
                "NOVA DASH", "Surge forward at top speed for a short burst.",
                new Color(255, 140, 200), new Color(90, 40, 140), new Color(255, 200, 240), 5));
        l.add(new ShipDef("plasma_hawk", "PLASMA HAWK", Rarity.RARE, 40000, false,
                new int[]{230, 160, 250, 190},
                "A long-winged hunter with quick turns and a sharp, focused engine.",
                "TALON STRIKE", "Shots pierce through the next asteroid.",
                new Color(40, 200, 160), new Color(15, 70, 70), new Color(120, 255, 220), 6));
        l.add(new ShipDef("iron_titan", "IRON TITAN", Rarity.EPIC, 80000, false,
                new int[]{170, 280, 150, 300},
                "A heavy armoured gunship that takes a beating and keeps flying.",
                "PLATE GUARD", "Block the next hazard and recover one heart.",
                new Color(120, 125, 140), new Color(60, 60, 75), new Color(255, 150, 60), 7));
        l.add(new ShipDef("aurora_wing", "AURORA WING", Rarity.RARE, 55000, false,
                new int[]{240, 200, 200, 230},
                "A graceful ice-blue glider wrapped in a shimmering light field.",
                "AURORA VEIL", "Hazards pass through you for a few seconds.",
                new Color(180, 230, 255), new Color(80, 120, 220), new Color(255, 240, 140), 8));
        l.add(new ShipDef("phoenix", "PHOENIX", Rarity.LEGENDARY, 150000, false,
                new int[]{280, 240, 290, 240},
                "A legendary ship with flame-plated wings and the strongest engine in the fleet.",
                "RISING FLAME", "Burns brighter at full power, boosting speed and acceleration.",
                new Color(255, 110, 40), new Color(120, 20, 30), new Color(255, 220, 90), 9));
        CATALOG = java.util.Collections.unmodifiableList(l);
    }

    static ShipDef shipById(String id) {
        for (ShipDef d : CATALOG) if (d.id.equals(id)) return d;
        return null;
    }

    // =====================================================================
    //  PERSISTENT GARAGE DATA
    // =====================================================================
    public static final class GarageData {
        private static GarageData guestSession;

        private final String user;
        private final boolean persistent;
        private final Set<String> owned = new HashSet<>();
        private final Map<String, Integer> levels = new HashMap<>();
        private String equipped = "astro_falcon";
        private int repairKits;

        public int getRepairKits() { return repairKits; }

        private GarageData(String user, boolean persistent) { this.user = user; this.persistent = persistent; }

        public static GarageData load(String username, boolean guest) {
            if (guest) {
                if (guestSession == null) {
                    guestSession = new GarageData("guest", false);
                    guestSession.applyDefaults();
                }
                return guestSession;
            }
            GarageData d = new GarageData(username == null ? "player" : username, true);
            Properties p = new Properties();
            Path f = file(d.user);
            if (Files.exists(f)) {
                try (InputStream in = Files.newInputStream(f)) {
                    p.load(in);
                } catch (IOException ex) {
                    System.err.println("Could not load garage data: " + ex.getMessage());
                }
            }
            String own = p.getProperty("owned", "");
            for (String s : own.split(",")) if (shipById(s.trim()) != null) d.owned.add(s.trim());
            String eq = p.getProperty("equipped");
            if (eq != null && shipById(eq) != null) d.equipped = eq;
            try {
                d.repairKits = Math.max(0, Math.min(MAX_REPAIR_KITS, Integer.parseInt(p.getProperty("repairKits", "0"))));
            } catch (NumberFormatException ignored) { d.repairKits = 0; }
            for (ShipDef s : CATALOG) for (Stat st : Stat.values()) {
                try {
                    int lv = Integer.parseInt(p.getProperty("lvl." + s.id + "." + st.name(), "0"));
                    d.levels.put(key(s, st), Math.max(0, Math.min(MAX_UPGRADE_LEVEL, lv)));
                } catch (NumberFormatException ignored) { }
            }
            d.applyDefaults();
            return d;
        }

        private void applyDefaults() {
            for (ShipDef s : CATALOG) if (s.startsOwned) owned.add(s.id);
            if (!owned.contains(equipped)) equipped = "astro_falcon";
        }

        private static String key(ShipDef s, Stat st) { return s.id + "." + st.name(); }
        private static Path file(String user) {
            String safe = user.replaceAll("[^A-Za-z0-9_\\-]", "_");
            return Paths.get(System.getProperty("user.home"), ".astranum", "garage_" + safe + ".properties");
        }

        public boolean isOwned(ShipDef s) { return owned.contains(s.id); }
        public String getEquipped() { return equipped; }
        public int level(ShipDef s, Stat st) { return levels.getOrDefault(key(s, st), 0); }
        public int statValue(ShipDef s, Stat st) { return s.base[st.ordinal()] + level(s, st) * POINTS_PER_LEVEL; }

        boolean save() {
            if (!persistent) return true;
            Properties p = new Properties();
            p.setProperty("owned", String.join(",", owned));
            p.setProperty("equipped", equipped);
            p.setProperty("repairKits", String.valueOf(repairKits));
            for (Map.Entry<String, Integer> e : levels.entrySet()) p.setProperty("lvl." + e.getKey(), String.valueOf(e.getValue()));
            try {
                Path f = file(user);
                Files.createDirectories(f.getParent());
                try (OutputStream out = Files.newOutputStream(f)) { p.store(out, "ASTRANUM spaceship garage"); }
                return true;
            } catch (IOException ex) {
                System.err.println("Could not save garage data: " + ex.getMessage());
                return false;
            }
        }
    }

    public static String getEquippedShipId(String username, boolean guest) {
        return GarageData.load(username, guest).getEquipped();
    }

    public static int[] getEquippedStats(String username, boolean guest) {
        GarageData d = GarageData.load(username, guest);
        ShipDef s = shipById(d.getEquipped());
        int[] r = new int[4];
        for (Stat st : Stat.values()) r[st.ordinal()] = d.statValue(s, st);
        return r;
    }

    /** Stats of any ship for a player, including that player's upgrades. */
    public static int[] statsFor(String username, boolean guest, ShipDef s) {
        GarageData d = GarageData.load(username, guest);
        int[] r = new int[4];
        for (Stat st : Stat.values()) r[st.ordinal()] = d.statValue(s, st);
        return r;
    }

    // =====================================================================
    //  PURCHASE / EQUIP / UPGRADE LOGIC
    // =====================================================================
    static final class Result {
        final boolean ok; final String message;
        Result(boolean ok, String message) { this.ok = ok; this.message = message; }
    }

    static final class GarageService {
        private final Host host; private final GarageData data;
        GarageService(Host host, GarageData data) { this.host = host; this.data = data; }

        Result buy(ShipDef s) {
            if (data.isOwned(s)) return new Result(false, "You already own the " + s.name + ".");
            if (s.price <= 0) return new Result(false, "This ship is not for sale.");
            int coins = host.getCoins();
            if (coins < s.price)
                return new Result(false, "Insufficient funds! You need " + fmt(s.price - coins) + " more coins.");
            data.owned.add(s.id);
            if (!data.save()) {
                data.owned.remove(s.id);
                return new Result(false, "Could not save your garage. Purchase cancelled.");
            }
            if (!host.spendCoins(s.price)) {
                data.owned.remove(s.id);
                if (!data.save()) System.err.println("Could not roll back an uncharged ship purchase.");
                return new Result(false, host.getCoins() >= s.price
                        ? "Could not save your credits. Purchase cancelled."
                        : "Insufficient funds!");
            }
            return new Result(true, s.name + " purchased! It is now yours - equip it anytime.");
        }

        Result equip(ShipDef s) {
            if (!data.isOwned(s)) return new Result(false, "You must own this ship before equipping it.");
            String previous = data.equipped;
            data.equipped = s.id;
            if (!data.save()) {
                data.equipped = previous;
                return new Result(false, "Could not save your equipped ship. Please try again.");
            }
            host.onEquipChanged(s.id);
            return new Result(true, s.name + " equipped!");
        }

        Result buyRepairKit() {
            if (data.getRepairKits() >= MAX_REPAIR_KITS)
                return new Result(false, "You already carry the maximum of " + MAX_REPAIR_KITS + " repair kits.");
            int coins = host.getCoins();
            if (coins < REPAIR_KIT_PRICE)
                return new Result(false, "Insufficient funds! A repair kit costs " + fmt(REPAIR_KIT_PRICE) + ".");
            data.repairKits++;
            if (!data.save()) {
                data.repairKits--;
                return new Result(false, "Could not save your garage. Purchase cancelled.");
            }
            if (!host.spendCoins(REPAIR_KIT_PRICE)) {
                data.repairKits--;
                if (!data.save()) System.err.println("Could not roll back an uncharged repair kit.");
                return new Result(false, "Could not save your credits. Purchase cancelled.");
            }
            return new Result(true, "Repair kit added. It restores one lost heart when your next planet starts.");
        }

        Result upgrade(ShipDef s, Stat st) {
            if (!data.isOwned(s)) return new Result(false, "Buy this ship before upgrading it.");
            int lv = data.level(s, st);
            if (lv >= MAX_UPGRADE_LEVEL) return new Result(false, st.label + " is already at max level.");
            int cost = upgradeCost(st, lv);
            if (host.getCoins() < cost)
                return new Result(false, "Insufficient funds! " + st.label + " upgrade costs " + fmt(cost) + ".");
            data.levels.put(GarageData.key(s, st), lv + 1);
            if (!data.save()) {
                data.levels.put(GarageData.key(s, st), lv);
                return new Result(false, "Could not save your upgrade. Purchase cancelled.");
            }
            if (!host.spendCoins(cost)) {
                data.levels.put(GarageData.key(s, st), lv);
                if (!data.save()) System.err.println("Could not roll back an uncharged ship upgrade.");
                return new Result(false, host.getCoins() >= cost
                        ? "Could not save your credits. Upgrade cancelled."
                        : "Insufficient funds!");
            }
            return new Result(true, st.label + " upgraded to level " + (lv + 1) + "!");
        }
    }

    static String fmt(int n) { return String.format("%,d", n); }

    /** Uses one repair kit from the given player's garage. Returns false if they have none. */
    public static boolean useRepairKit(String username, boolean guest) {
        GarageData d = GarageData.load(username, guest);
        if (d.repairKits <= 0) return false;
        d.repairKits--;
        if (!d.save()) {
            d.repairKits++;
            return false;
        }
        return true;
    }

    // =====================================================================
    //  STATE
    // =====================================================================
    private static final double LW = 1280, LH = 720;
    private static final int VISIBLE = 5;

    private final Host host;
    private GarageData data;
    private GarageService service;
    private int selected = 0, scrollOffset = 0, slideDir = 1;
    private double t = 0, transition = 1;
    private double scale = 1, ox = 0, oy = 0;
    private String toast; private Color toastColor = Color.WHITE; private long toastUntil;

    private final HudButton home = new HudButton(null, HudButton.Style.DARK, HudButton.Icon.HOME);
    private final HudButton back = new HudButton("BACK", HudButton.Style.DARK, HudButton.Icon.LEFT);
    private final HudButton prev = new HudButton(null, HudButton.Style.DARK, HudButton.Icon.LEFT);
    private final HudButton next = new HudButton(null, HudButton.Style.DARK, HudButton.Icon.RIGHT);
    private final HudButton action = new HudButton("BUY", HudButton.Style.GOLD, HudButton.Icon.NONE);
    private final HudButton repair = new HudButton("REPAIR KIT", HudButton.Style.CYAN, HudButton.Icon.NONE);
    private final HudButton[] upgradeBtns = new HudButton[4];
    private final ShipCard[] cards = new ShipCard[CATALOG.size()];
    private final Timer timer;

    private final float[] sx = new float[160], sy = new float[160], ss = new float[160];

    public SpaceshipGarage(Host host) {
        this.host = host;
        setLayout(null);
        setOpaque(true);
        setPreferredSize(new Dimension(1280, 720));
        setMinimumSize(new Dimension(960, 540));
        Random r = new Random(7);
        for (int i = 0; i < sx.length; i++) { sx[i] = r.nextFloat(); sy[i] = r.nextFloat() * 0.75f; ss[i] = 0.5f + r.nextFloat() * 1.8f; }

        add(home); add(back); add(prev); add(next); add(action); add(repair);
        for (int i = 0; i < 4; i++) {
            final Stat st = Stat.values()[i];
            upgradeBtns[i] = new HudButton("UPGRADE", HudButton.Style.CYAN, HudButton.Icon.NONE);
            upgradeBtns[i].addActionListener(e -> show(service.upgrade(CATALOG.get(selected), st)));
            add(upgradeBtns[i]);
        }
        for (int i = 0; i < cards.length; i++) { cards[i] = new ShipCard(i); add(cards[i]); }

        home.addActionListener(e -> host.onHome());
        back.addActionListener(e -> host.onBack());
        prev.addActionListener(e -> select((selected - 1 + CATALOG.size()) % CATALOG.size(), -1));
        next.addActionListener(e -> select((selected + 1) % CATALOG.size(), 1));
        action.addActionListener(e -> onActionClicked());
        repair.addActionListener(e -> show(service.buyRepairKit()));

        timer = new Timer(33, e -> tick());
        refresh();
    }

    /** Reloads the garage for the current player. Call before showing this screen. */
    public final void refresh() {
        data = GarageData.load(host.getUsername(), host.isGuest());
        service = new GarageService(host, data);
        selected = Math.max(0, CATALOG.indexOf(shipById(data.getEquipped())));
        scrollOffset = Math.max(0, Math.min(selected, CATALOG.size() - VISIBLE));
        if (selected >= scrollOffset + VISIBLE) scrollOffset = selected - VISIBLE + 1;
        transition = 1; toast = null;
        refreshUI();
        revalidate(); repaint();
    }

    @Override public void addNotify() { super.addNotify(); timer.start(); }
    @Override public void removeNotify() { timer.stop(); super.removeNotify(); }

    private void tick() {
        t += 0.033;
        if (transition < 1) transition = Math.min(1, transition + 0.07);
        if (toast != null && System.currentTimeMillis() > toastUntil) toast = null;
        if (isShowing()) repaint();
    }

    private void select(int index, int dir) {
        if (index == selected) return;
        selected = index; slideDir = dir; transition = 0;
        if (selected < scrollOffset) scrollOffset = selected;
        if (selected >= scrollOffset + VISIBLE) scrollOffset = selected - VISIBLE + 1;
        refreshUI(); revalidate();
    }

    private void onActionClicked() {
        ShipDef d = CATALOG.get(selected);
        show(data.isOwned(d) ? service.equip(d) : service.buy(d));
    }

    private void show(Result r) {
        toast = r.message; toastColor = r.ok ? new Color(110, 255, 170) : new Color(255, 120, 120);
        toastUntil = System.currentTimeMillis() + 2800;
        refreshUI(); repaint();
    }

    private void refreshUI() {
        ShipDef d = CATALOG.get(selected);
        int kits = data.getRepairKits();
        repair.setText("REPAIR KIT  " + fmt(REPAIR_KIT_PRICE) + "\n" + kits + " / " + MAX_REPAIR_KITS + " held");
        repair.setEnabled(kits < MAX_REPAIR_KITS);
        repair.setToolTipText(kits < MAX_REPAIR_KITS ? "Restores one lost heart when a planet starts" : "You already carry the maximum");
        boolean owned = data.isOwned(d), eq = d.id.equals(data.getEquipped());
        if (!owned) { action.setText(fmt(d.price) + "\nBUY"); action.setStyle(HudButton.Style.GOLD); action.setEnabled(true); }
        else if (eq) { action.setText("EQUIPPED"); action.setStyle(HudButton.Style.GREEN); action.setEnabled(false); }
        else { action.setText("EQUIP"); action.setStyle(HudButton.Style.CYAN); action.setEnabled(true); }
        for (Stat st : Stat.values()) {
            HudButton b = upgradeBtns[st.ordinal()];
            int lv = data.level(d, st);
            if (!owned) { b.setText("LOCKED"); b.setEnabled(false); b.setToolTipText("Buy this ship to upgrade it"); }
            else if (lv >= MAX_UPGRADE_LEVEL) { b.setText("MAX"); b.setEnabled(false); b.setToolTipText(st.label + " is maxed"); }
            else {
                b.setText("UPGRADE\n" + fmt(upgradeCost(st, lv)));
                b.setEnabled(true);
                b.setToolTipText("Level " + (lv + 1) + ": +" + POINTS_PER_LEVEL + " " + st.label);
            }
        }
        for (ShipCard c : cards) c.repaint();
    }

    // =====================================================================
    //  LAYOUT
    // =====================================================================
    @Override public void doLayout() {
        int w = getWidth(), h = getHeight();
        scale = Math.min(w / LW, h / LH);
        ox = (w - LW * scale) / 2; oy = (h - LH * scale) / 2;
        place(home, 20, 662, 120, 48);
        place(back, 1140, 662, 120, 48);
        place(prev, 20, 515, 56, 90);
        place(next, 1204, 515, 56, 90);
        place(action, 925, 382, 315, 58);
        place(repair, 900, 662, 220, 48);
        for (int i = 0; i < 4; i++) place(upgradeBtns[i], 288, 166 + i * 62, 72, 42);
        for (int i = 0; i < cards.length; i++) {
            boolean vis = i >= scrollOffset && i < scrollOffset + VISIBLE;
            cards[i].setVisible(vis);
            if (vis) place(cards[i], 85 + (i - scrollOffset) * 220, 470, 210, 175);
        }
    }

    private void place(Component c, double x, double y, double w, double h) {
        c.setBounds((int) Math.round(ox + x * scale), (int) Math.round(oy + y * scale),
                (int) Math.round(w * scale), (int) Math.round(h * scale));
    }

    // =====================================================================
    //  PAINTING
    // =====================================================================
    static Font font(int style, double size) { return new Font("Segoe UI", style, Math.max(8, (int) Math.round(size))); }

    static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    static Color alpha(Color c, int a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a))); }
    static Color shade(Color c, double f) {
        return new Color(Math.max(0, Math.min(255, (int) (c.getRed() * f))),
                Math.max(0, Math.min(255, (int) (c.getGreen() * f))),
                Math.max(0, Math.min(255, (int) (c.getBlue() * f))), c.getAlpha());
    }
    static Color mix(Color a, Color b, double f) {
        return new Color((int) (a.getRed() * (1 - f) + b.getRed() * f), (int) (a.getGreen() * (1 - f) + b.getGreen() * f),
                (int) (a.getBlue() * (1 - f) + b.getBlue() * f));
    }

    static Path2D chamfer(double x, double y, double w, double h, double c) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(x + c, y); p.lineTo(x + w - c, y); p.lineTo(x + w, y + c); p.lineTo(x + w, y + h - c);
        p.lineTo(x + w - c, y + h); p.lineTo(x + c, y + h); p.lineTo(x, y + h - c); p.lineTo(x, y + c);
        p.closePath();
        return p;
    }

    static void glow(Graphics2D g, Shape s, Color c, float w) {
        for (int i = 4; i >= 1; i--) {
            g.setStroke(new BasicStroke(w + i * 3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(alpha(c, 20));
            g.draw(s);
        }
        g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(c);
        g.draw(s);
    }

    static void hudPanel(Graphics2D g, Shape s, Rectangle2D b, Color edge) {
        g.setPaint(new GradientPaint(0, (float) b.getY(), new Color(16, 36, 84, 225), 0, (float) (b.getY() + b.getHeight()), new Color(5, 12, 34, 235)));
        g.fill(s);
        glow(g, s, edge, 2f);
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        aa(g);
        drawBackground(g, getWidth(), getHeight());
        g.translate(ox, oy);
        g.scale(scale, scale);
        drawTopBar(g);
        drawStatsPanel(g);
        drawCenter(g);
        drawInfoPanel(g);
        drawBottomBar(g);
        drawToast(g);
        g.dispose();
    }

    // ---------- background ----------
    private void drawBackground(Graphics2D g, int w, int h) {
        g.setPaint(new LinearGradientPaint(0, 0, 0, h, new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(5, 10, 28), new Color(10, 30, 76), new Color(3, 7, 20)}));
        g.fillRect(0, 0, w, h);

        // twinkling stars
        for (int i = 0; i < sx.length; i++) {
            double tw = 0.55 + 0.45 * Math.sin(t * 1.7 + i);
            g.setColor(new Color(200, 225, 255, (int) (140 * tw)));
            double sz = ss[i];
            g.fill(new Ellipse2D.Double(sx[i] * w, sy[i] * h, sz, sz));
        }

        // big observation window with planet
        double wx = w * 0.17, wy = h * 0.09, ww = w * 0.27, wh = h * 0.27;
        Path2D win = chamfer(wx, wy, ww, wh, wh * 0.28);
        Shape oldClip = g.getClip();
        g.setClip(win);
        g.setPaint(new GradientPaint(0, (float) wy, new Color(4, 12, 44), 0, (float) (wy + wh), new Color(18, 60, 150)));
        g.fill(win);
        double pr = wh * 1.5;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(wx + ww * 0.35, wy + wh * 1.55), (float) pr,
                new float[]{0f, 0.85f, 0.93f, 1f},
                new Color[]{new Color(30, 110, 200), new Color(20, 70, 160), new Color(90, 190, 255), new Color(90, 190, 255, 0)}));
        g.fill(new Ellipse2D.Double(wx + ww * 0.35 - pr, wy + wh * 1.55 - pr, pr * 2, pr * 2));
        g.setClip(oldClip);
        glow(g, win, new Color(40, 150, 255, 200), 3f);

        // small ringed planet
        double px = w * 0.57, py = h * 0.17, pr2 = h * 0.03;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(px - pr2 * 0.3, py - pr2 * 0.3), (float) pr2,
                new float[]{0f, 1f}, new Color[]{new Color(190, 205, 255), new Color(60, 70, 150)}));
        g.fill(new Ellipse2D.Double(px - pr2, py - pr2, pr2 * 2, pr2 * 2));
        g.setColor(new Color(170, 190, 255, 140));
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(px - pr2 * 2, py - pr2 * 0.5, pr2 * 4, pr2));

        // second planet (right)
        double qx = w * 0.79, qy = h * 0.20, qr = h * 0.075;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(qx - qr * 0.4, qy - qr * 0.4), (float) (qr * 1.6),
                new float[]{0f, 1f}, new Color[]{new Color(160, 190, 240), new Color(15, 25, 70)}));
        g.fill(new Ellipse2D.Double(qx - qr, qy - qr, qr * 2, qr * 2));

        // floor with perspective grid
        double horizon = h * 0.46;
        g.setPaint(new GradientPaint(0, (float) horizon, new Color(8, 20, 54, 0), 0, h, new Color(6, 16, 46, 230)));
        g.fill(new Rectangle2D.Double(0, horizon, w, h - horizon));
        g.setStroke(new BasicStroke(1f));
        for (int i = -12; i <= 12; i++) {
            g.setColor(new Color(60, 150, 255, 38));
            g.draw(new Line2D.Double(w / 2.0 + i * 12, horizon, w / 2.0 + i * w / 11.0, h));
        }
        for (int i = 1; i < 14; i++) {
            double k = Math.pow(i / 14.0, 2.2);
            g.setColor(new Color(60, 150, 255, (int) (14 + 40 * k)));
            double y = horizon + (h - horizon) * k;
            g.draw(new Line2D.Double(0, y, w, y));
        }

        // bulkheads with light strips
        for (int side = 0; side < 2; side++) {
            double bx = side == 0 ? 0 : w * 0.94;
            g.setPaint(new GradientPaint((float) bx, 0, new Color(4, 8, 22, 235), (float) (bx + w * 0.06), 0, new Color(10, 24, 60, 40)));
            if (side == 1) g.setPaint(new GradientPaint((float) bx, 0, new Color(10, 24, 60, 40), (float) (bx + w * 0.06), 0, new Color(4, 8, 22, 235)));
            g.fill(new Rectangle2D.Double(bx, 0, w * 0.06, h));
            for (int k = 0; k < 5; k++) {
                g.setColor(new Color(255, 170, 60, 90));
                g.fill(new Rectangle2D.Double(side == 0 ? w * 0.012 : w * 0.972, h * (0.16 + k * 0.1), w * 0.014, 3));
            }
        }

        // center glow + vignette
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h * 0.5), (float) (w * 0.45),
                new float[]{0f, 1f}, new Color[]{new Color(40, 140, 255, 70), new Color(40, 140, 255, 0)}));
        g.fillRect(0, 0, w, h);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h / 2.0), (float) (Math.max(w, h) * 0.75),
                new float[]{0.55f, 1f}, new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 10, 170)}));
        g.fillRect(0, 0, w, h);
    }

    // ---------- top bar ----------
    private void drawTopBar(Graphics2D g) {
        Path2D plate = chamfer(14, 10, 420, 84, 16);
        hudPanel(g, plate, plate.getBounds2D(), new Color(50, 160, 255));
        boolean signed = !host.isGuest();
        Color th = signed ? PilotArt.theme(host.getTheme()) : new Color(170, 190, 230);
        if (signed) PilotArt.drawPortrait(g, host.getAvatar(), host.getFrame(), th, 62, 52, 32);
        else drawAvatar(g, 62, 52, 32);

        String name = signed ? host.getDisplayName() : "GUEST PILOT";
        g.setFont(font(Font.BOLD, 22));
        FontMetrics fm = g.getFontMetrics();
        while (name.length() > 3 && fm.stringWidth(name) > 290) name = name.substring(0, name.length() - 2) + "\u2026";
        g.setColor(Color.WHITE);
        g.drawString(name, 112, 46);
        g.setFont(font(Font.BOLD, 13));
        g.setColor(th);
        g.drawString(signed ? PilotArt.TITLES[host.getPilotTitle()] : "NO ACCOUNT", 112, 66);
        g.setFont(font(Font.PLAIN, 11));
        g.setColor(new Color(170, 190, 230));
        g.drawString("RANK: " + (signed ? host.getRankTitle().toUpperCase() : "CADET"), 112, 82);

        pill(g, 744, 20, 145, "BEST SCORE", fmt(host.getBestScore()), 0);
        pill(g, 900, 20, 160, "COINS", fmt(host.getCoins()), 1);
        pill(g, 1070, 20, 195, "STARS", fmt(host.getStars()), 2);
    }

    private void pill(Graphics2D g, double x, double y, double w, String caption, String value, int icon) {
        Path2D p = chamfer(x, y, w, 58, 14);
        hudPanel(g, p, p.getBounds2D(), new Color(50, 160, 255));
        if (icon == 0) drawTrophy(g, x + 32, y + 29, 20);
        else if (icon == 1) drawCoin(g, x + 32, y + 29, 17);
        else drawGem(g, x + 32, y + 29, 17);
        g.setFont(font(Font.BOLD, 10));
        g.setColor(new Color(130, 190, 255));
        g.drawString(caption, (float) (x + 64), (float) (y + 20));
        g.setFont(font(Font.BOLD, 24));
        g.setColor(Color.WHITE);
        g.drawString(value, (float) (x + 64), (float) (y + 48));
    }

    // ---------- left stats panel ----------
    private void drawStatsPanel(Graphics2D g) {
        ShipDef d = CATALOG.get(selected);
        boolean owned = data.isOwned(d);
        Path2D p = chamfer(20, 112, 350, 310, 18);
        hudPanel(g, p, p.getBounds2D(), new Color(50, 160, 255));
        Path2D tab = chamfer(36, 102, 190, 40, 12);
        hudPanel(g, tab, tab.getBounds2D(), new Color(90, 200, 255));
        g.setFont(font(Font.BOLD, 20)); g.setColor(Color.WHITE);
        g.drawString("SHIP STATS", 56, 130);

        for (Stat st : Stat.values()) {
            int i = st.ordinal(), y0 = 166 + i * 62;
            int lv = owned ? data.level(d, st) : 0;
            int val = d.base[i] + lv * POINTS_PER_LEVEL;
            drawStatIcon(g, st, 54, y0 + 22, 15);
            g.setFont(font(Font.BOLD, 13)); g.setColor(new Color(190, 220, 255));
            g.drawString(st.label, 82, y0 + 14);
            g.setFont(font(Font.BOLD, 11)); g.setColor(new Color(255, 205, 70));
            g.drawString(owned ? "LV " + lv + "/" + MAX_UPGRADE_LEVEL : "LV -", 182, y0 + 14);

            double bx = 82, by = y0 + 24, bw = 150, bh = 12;
            g.setColor(new Color(0, 0, 0, 170));
            g.fill(new RoundRectangle2D.Double(bx, by, bw, bh, 8, 8));
            double baseF = Math.min(1, d.base[i] / (double) STAT_BAR_MAX);
            double totF = Math.min(1, val / (double) STAT_BAR_MAX);
            g.setPaint(new GradientPaint((float) bx, 0, new Color(20, 150, 255), (float) (bx + bw), 0, new Color(80, 235, 255)));
            g.fill(new RoundRectangle2D.Double(bx, by, bw * baseF, bh, 8, 8));
            if (lv > 0) {
                g.setPaint(new GradientPaint((float) bx, 0, new Color(255, 190, 40), (float) (bx + bw), 0, new Color(255, 235, 120)));
                Shape oc = g.getClip();
                g.clip(new Rectangle2D.Double(bx + bw * baseF - 6, by, bw * (totF - baseF) + 6, bh));
                g.fill(new RoundRectangle2D.Double(bx, by, bw * totF, bh, 8, 8));
                g.setClip(oc);
            }
            g.setColor(new Color(120, 200, 255, 120));
            g.setStroke(new BasicStroke(1f));
            g.draw(new RoundRectangle2D.Double(bx, by, bw, bh, 8, 8));

            g.setFont(font(Font.BOLD, 20)); g.setColor(Color.WHITE);
            g.drawString(String.valueOf(val), 240, y0 + 36);
        }
    }

    // ---------- center ----------
    private void drawCenter(Graphics2D g) {
        ShipDef d = CATALOG.get(selected);
        double e = 1 - Math.pow(1 - transition, 3);
        double cx = 640, cy = 395;

        g.setFont(font(Font.BOLD, 28)); g.setColor(Color.WHITE);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(d.name, (float) (cx - fm.stringWidth(d.name) / 2.0), 138);
        g.setFont(font(Font.BOLD, 13)); g.setColor(d.rarity.color);
        String rl = d.rarity.label + " CLASS";
        g.drawString(rl, (float) (cx - g.getFontMetrics().stringWidth(rl) / 2.0), 160);

        drawBeam(g, cx, cy, 235);
        drawPlatform(g, cx, cy, 235, 62, t);

        double bob = Math.sin(t * 1.6) * 7;
        g.setColor(new Color(0, 0, 0, (int) (90 * e)));
        g.fill(new Ellipse2D.Double(cx - 150 + (1 - e) * slideDir * 140, cy - 18 + bob * 0.2, 300, 40));

        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0, Math.min(1, e))));
        drawShip(g, d, cx + (1 - e) * slideDir * 140, cy - 128 + bob, 1.85, t);
        g.setComposite(old);

        if (!data.isOwned(d)) {
            g.setColor(new Color(0, 10, 30, 90));
            drawLockBadge(g, cx, cy - 20, 1.0);
        }
    }

    private void drawBeam(Graphics2D g, double cx, double cy, double rx) {
        Path2D.Double beam = new Path2D.Double();
        beam.moveTo(cx - rx * 0.78, cy);
        beam.lineTo(cx + rx * 0.78, cy);
        beam.lineTo(cx + rx * 0.5, cy - 250);
        beam.lineTo(cx - rx * 0.5, cy - 250);
        beam.closePath();
        g.setPaint(new GradientPaint(0, (float) (cy - 250), new Color(60, 190, 255, 0), 0, (float) cy, new Color(60, 190, 255, 55)));
        g.fill(beam);
    }

    static void drawPlatform(Graphics2D g, double cx, double cy, double rx, double ry, double t) {
        // base slab
        double bx = rx * 1.2, by = ry * 1.3;
        g.setPaint(new GradientPaint(0, (float) (cy - by), new Color(70, 85, 120), 0, (float) (cy + by), new Color(18, 24, 44)));
        g.fill(new Ellipse2D.Double(cx - bx, cy - by + 12, bx * 2, by * 2));
        g.setColor(new Color(130, 160, 220, 120));
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(cx - bx, cy - by + 12, bx * 2, by * 2));
        // dark deck
        g.setPaint(new GradientPaint(0, (float) (cy - ry * 1.1), new Color(24, 36, 70), 0, (float) (cy + ry * 1.1), new Color(8, 14, 32)));
        g.fill(new Ellipse2D.Double(cx - rx * 1.08, cy - ry * 1.1, rx * 2.16, ry * 2.2));
        // glowing rings
        double pulse = 0.65 + 0.35 * Math.sin(t * 2.2);
        Ellipse2D ring = new Ellipse2D.Double(cx - rx, cy - ry, rx * 2, ry * 2);
        glow(g, ring, new Color(60, (int) (170 + 60 * pulse), 255, 235), 3f);
        Ellipse2D ring2 = new Ellipse2D.Double(cx - rx * 0.72, cy - ry * 0.72, rx * 1.44, ry * 1.44);
        glow(g, ring2, new Color(90, 200, 255, 160), 1.5f);
        // holo disc
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) rx, new float[]{0f, 0.7f, 1f},
                new Color[]{new Color(90, 220, 255, (int) (120 + 60 * pulse)), new Color(40, 140, 255, 60), new Color(40, 140, 255, 10)}));
        g.fill(new Ellipse2D.Double(cx - rx * 0.97, cy - ry * 0.97, rx * 1.94, ry * 1.94));
        // rotating ticks
        g.setStroke(new BasicStroke(2f));
        for (int i = 0; i < 72; i++) {
            if (i % 3 == 2) continue;
            double a = i * Math.PI * 2 / 72 + t * 0.35;
            double x1 = cx + Math.cos(a) * rx * 1.04, y1 = cy + Math.sin(a) * ry * 1.04;
            double x2 = cx + Math.cos(a) * rx * 1.1, y2 = cy + Math.sin(a) * ry * 1.1;
            g.setColor(new Color(120, 215, 255, 150));
            g.draw(new Line2D.Double(x1, y1, x2, y2));
        }
        // front light blocks
        for (int s = -1; s <= 1; s += 2) {
            g.setColor(new Color(80, 210, 255, 220));
            g.fill(new Rectangle2D.Double(cx + s * rx * 0.55 - 22, cy + ry * 1.18, 44, 7));
            g.setColor(new Color(255, 180, 70, 200));
            g.fill(new Rectangle2D.Double(cx + s * rx * 1.12 - 8, cy + ry * 0.25, 16, 4));
        }
    }

    // ---------- right info panel ----------
    private void drawInfoPanel(Graphics2D g) {
        ShipDef d = CATALOG.get(selected);
        boolean owned = data.isOwned(d), eq = d.id.equals(data.getEquipped());
        double x = 910, y = 112, w = 350, h = 338;
        Path2D p = chamfer(x, y, w, h, 20);
        hudPanel(g, p, p.getBounds2D(), new Color(50, 160, 255));

        g.setFont(font(Font.BOLD, 27)); g.setColor(Color.WHITE);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(d.name, (float) (x + w / 2 - fm.stringWidth(d.name) / 2.0), (float) (y + 44));

        chip(g, x + w / 2 - 112, y + 58, 104, 24, d.rarity.label, d.rarity.color);
        String st = eq ? "EQUIPPED" : owned ? "OWNED" : "LOCKED";
        Color sc = eq ? new Color(90, 240, 160) : owned ? new Color(90, 200, 255) : new Color(255, 120, 110);
        chip(g, x + w / 2 + 8, y + 58, 104, 24, st, sc);

        g.setFont(font(Font.PLAIN, 15)); g.setColor(new Color(215, 232, 255));
        FontMetrics f2 = g.getFontMetrics();
        int ly = (int) (y + 112);
        List<String> lines = wrap(d.description, f2, (int) (w - 56));
        for (int i = 0; i < Math.min(3, lines.size()); i++) { g.drawString(lines.get(i), (float) (x + 28), ly); ly += 20; }

        g.setColor(new Color(90, 190, 255, 160));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new Line2D.Double(x + 28, y + 176, x + w - 28, y + 176));

        g.setFont(font(Font.BOLD, 12)); g.setColor(new Color(160, 205, 255));
        g.drawString("SPECIAL ABILITY:", (float) (x + 28), (float) (y + 197));
        drawAbilityIcon(g, x + 50, y + 232, d.accent);
        g.setFont(font(Font.BOLD, 17)); g.setColor(Color.WHITE);
        g.drawString(d.abilityName, (float) (x + 84), (float) (y + 224));
        g.setFont(font(Font.PLAIN, 12)); g.setColor(new Color(190, 215, 245));
        List<String> al = wrap(d.abilityDesc, g.getFontMetrics(), (int) (w - 112));
        int ay = (int) (y + 244);
        for (int i = 0; i < Math.min(2, al.size()); i++) { g.drawString(al.get(i), (float) (x + 84), ay); ay += 16; }
    }

    private void chip(Graphics2D g, double x, double y, double w, double h, String text, Color c) {
        RoundRectangle2D r = new RoundRectangle2D.Double(x, y, w, h, 10, 10);
        g.setPaint(new GradientPaint(0, (float) y, alpha(c, 90), 0, (float) (y + h), alpha(c, 35)));
        g.fill(r);
        g.setColor(alpha(c, 220)); g.setStroke(new BasicStroke(1.5f)); g.draw(r);
        g.setFont(font(Font.BOLD, 12)); g.setColor(Color.WHITE);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, (float) (x + w / 2 - fm.stringWidth(text) / 2.0), (float) (y + h / 2 + fm.getAscent() / 2.0 - 2));
    }

    private static List<String> wrap(String text, FontMetrics fm, int maxW) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String test = line.length() == 0 ? word : line + " " + word;
            if (fm.stringWidth(test) > maxW && line.length() > 0) { out.add(line.toString()); line = new StringBuilder(word); }
            else { line = new StringBuilder(test); }
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    // ---------- bottom bar ----------
    private void drawBottomBar(Graphics2D g) {
        Path2D.Double bar = new Path2D.Double();
        bar.moveTo(190, 716); bar.lineTo(240, 668); bar.lineTo(1040, 668); bar.lineTo(1090, 716); bar.closePath();
        hudPanel(g, bar, bar.getBounds2D(), new Color(40, 150, 255));
        g.setFont(font(Font.BOLD | Font.ITALIC, 32)); g.setColor(Color.WHITE);
        String s = "SPACESHIP GARAGE";
        FontMetrics fm = g.getFontMetrics();
        g.drawString(s, (float) (640 - fm.stringWidth(s) / 2.0), 706);
        g.setColor(new Color(60, 170, 255));
        for (int i = 0; i < 3; i++) {
            Path2D.Double sl = new Path2D.Double();
            double o = i * 14;
            sl.moveTo(200 + o + 14, 700); sl.lineTo(200 + o + 26, 700); sl.lineTo(200 + o + 12, 716); sl.lineTo(200 + o, 716);
            sl.closePath();
            g.fill(sl);
            AffineTransform at = AffineTransform.getTranslateInstance(0, 0);
            Path2D.Double sr = new Path2D.Double(sl, at);
            sr.transform(AffineTransform.getTranslateInstance(-200 - o * 2 - 26, 0));
        }
    }

    private void drawToast(Graphics2D g) {
        if (toast == null) return;
        long left = toastUntil - System.currentTimeMillis();
        float a = (float) Math.max(0, Math.min(1, left / 400.0));
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive(a));
        g.setFont(font(Font.BOLD, 17));
        FontMetrics fm = g.getFontMetrics();
        double w = fm.stringWidth(toast) + 56, x = 640 - w / 2, y = 450 - 22;
        RoundRectangle2D r = new RoundRectangle2D.Double(x, y - 36, w, 44, 22, 22);
        g.setColor(new Color(4, 12, 34, 240)); g.fill(r);
        glow(g, r, toastColor, 2f);
        g.setColor(toastColor);
        g.drawString(toast, (float) (x + 28), (float) (y - 8));
        g.setComposite(old);
    }

    // =====================================================================
    //  ICONS
    // =====================================================================
    static void drawAvatar(Graphics2D g, double cx, double cy, double r) {
        g.setPaint(new GradientPaint(0, (float) (cy - r), new Color(60, 140, 240), 0, (float) (cy + r), new Color(10, 30, 90)));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        glow(g, new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2), new Color(110, 210, 255), 2f);
        g.setPaint(new GradientPaint(0, (float) (cy - r * 0.7), Color.WHITE, 0, (float) (cy + r * 0.7), new Color(170, 190, 220)));
        g.fill(new Ellipse2D.Double(cx - r * 0.72, cy - r * 0.8, r * 1.44, r * 1.5));
        g.setPaint(new GradientPaint(0, (float) (cy - r * 0.4), new Color(30, 90, 200), 0, (float) (cy + r * 0.3), new Color(5, 15, 50)));
        g.fill(new RoundRectangle2D.Double(cx - r * 0.55, cy - r * 0.42, r * 1.1, r * 0.78, r * 0.7, r * 0.7));
        g.setColor(new Color(150, 220, 255, 190));
        g.fill(new Ellipse2D.Double(cx - r * 0.38, cy - r * 0.32, r * 0.35, r * 0.2));
    }

    static void drawCoin(Graphics2D g, double cx, double cy, double r) {
        g.setPaint(new GradientPaint(0, (float) (cy - r), new Color(255, 235, 120), 0, (float) (cy + r), new Color(220, 130, 10)));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setColor(new Color(150, 80, 0));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setColor(new Color(255, 245, 190));
        g.draw(new Ellipse2D.Double(cx - r * 0.65, cy - r * 0.65, r * 1.3, r * 1.3));
        g.setFont(font(Font.BOLD, r * 1.1));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(160, 90, 0));
        g.drawString("C", (float) (cx - fm.stringWidth("C") / 2.0), (float) (cy + fm.getAscent() * 0.36));
    }

    static void drawTrophy(Graphics2D g, double cx, double cy, double s) {
        Path2D.Double cup = new Path2D.Double();
        cup.moveTo(cx - s * 0.55, cy - s * 0.7); cup.lineTo(cx + s * 0.55, cy - s * 0.7);
        cup.curveTo(cx + s * 0.55, cy + s * 0.25, cx + s * 0.2, cy + s * 0.35, cx, cy + s * 0.35);
        cup.curveTo(cx - s * 0.2, cy + s * 0.35, cx - s * 0.55, cy + s * 0.25, cx - s * 0.55, cy - s * 0.7);
        cup.closePath();
        g.setPaint(new GradientPaint(0, (float) (cy - s), new Color(255, 235, 110), 0, (float) (cy + s), new Color(220, 140, 20)));
        g.fill(cup);
        g.setStroke(new BasicStroke(2.2f)); g.setColor(new Color(240, 180, 40));
        g.draw(new Arc2D.Double(cx - s * 0.95, cy - s * 0.6, s * 0.7, s * 0.7, 90, 180, Arc2D.OPEN));
        g.draw(new Arc2D.Double(cx + s * 0.25, cy - s * 0.6, s * 0.7, s * 0.7, 90, -180, Arc2D.OPEN));
        g.fill(new Rectangle2D.Double(cx - s * 0.1, cy + s * 0.3, s * 0.2, s * 0.35));
        g.fill(new RoundRectangle2D.Double(cx - s * 0.4, cy + s * 0.62, s * 0.8, s * 0.2, 4, 4));
    }

    static void drawGem(Graphics2D g, double cx, double cy, double s) {
        Path2D.Double gem = new Path2D.Double();
        gem.moveTo(cx, cy - s);
        gem.lineTo(cx + s * 0.82, cy - s * 0.2);
        gem.lineTo(cx + s * 0.48, cy + s);
        gem.lineTo(cx - s * 0.48, cy + s);
        gem.lineTo(cx - s * 0.82, cy - s * 0.2);
        gem.closePath();
        g.setPaint(new GradientPaint((float) (cx - s), (float) (cy - s), new Color(245, 180, 255),
                (float) (cx + s), (float) (cy + s), new Color(120, 35, 220)));
        g.fill(gem);
        g.setColor(new Color(255, 225, 255, 210));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(gem);
    }

    static void drawStatIcon(Graphics2D g, Stat st, double cx, double cy, double s) {
        Graphics2D k = (Graphics2D) g.create();
        k.translate(cx, cy);
        Color c = new Color(140, 215, 255);
        k.setPaint(new GradientPaint(0, (float) -s, Color.WHITE, 0, (float) s, new Color(70, 160, 255)));
        switch (st) {
            case SPEED: {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(s * 0.9, -s * 0.9); p.lineTo(s * 0.15, -s * 0.5); p.lineTo(-s * 0.6, s * 0.2);
                p.lineTo(-s * 0.25, s * 0.4); p.lineTo(-s * 0.1, s * 0.75); p.lineTo(s * 0.55, -s * 0.05);
                p.closePath();
                k.fill(p);
                k.setColor(new Color(255, 170, 60)); k.fill(new Ellipse2D.Double(-s * 0.95, s * 0.35, s * 0.5, s * 0.5));
                break;
            }
            case SHIELD: {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(0, -s); p.lineTo(s * 0.85, -s * 0.6); p.curveTo(s * 0.85, s * 0.3, s * 0.4, s * 0.7, 0, s);
                p.curveTo(-s * 0.4, s * 0.7, -s * 0.85, s * 0.3, -s * 0.85, -s * 0.6); p.closePath();
                k.fill(p); k.setColor(new Color(10, 40, 100, 160)); k.setStroke(new BasicStroke(2f));
                k.draw(new Line2D.Double(0, -s * 0.55, 0, s * 0.6));
                break;
            }
            case ACCELERATION: {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(s * 0.2, -s); p.lineTo(-s * 0.7, s * 0.15); p.lineTo(-s * 0.05, s * 0.15);
                p.lineTo(-s * 0.3, s); p.lineTo(s * 0.75, -s * 0.2); p.lineTo(s * 0.1, -s * 0.2); p.closePath();
                k.fill(p);
                break;
            }
            default: {
                Path2D.Double p = new Path2D.Double();
                p.moveTo(0, s * 0.9);
                p.curveTo(-s * 1.4, -s * 0.1, -s * 0.9, -s * 1.0, 0, -s * 0.35);
                p.curveTo(s * 0.9, -s * 1.0, s * 1.4, -s * 0.1, 0, s * 0.9);
                k.fill(p);
            }
        }
        k.dispose();
    }

    static void drawAbilityIcon(Graphics2D g, double cx, double cy, Color c) {
        Graphics2D k = (Graphics2D) g.create();
        k.translate(cx, cy);
        k.rotate(-0.6);
        k.setPaint(new GradientPaint(-20, 0, alpha(c, 0), 18, 0, c));
        Path2D.Double p = new Path2D.Double();
        p.moveTo(24, 0); p.lineTo(2, -10); p.lineTo(-24, -3); p.lineTo(-24, 3); p.lineTo(2, 10); p.closePath();
        k.fill(p);
        k.setColor(Color.WHITE);
        k.fill(new Ellipse2D.Double(10, -3, 8, 6));
        k.dispose();
    }

    static void drawLockIcon(Graphics2D g, double cx, double cy, double s, Color c) {
        g.setColor(c);
        g.setStroke(new BasicStroke((float) (s * 0.16), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(cx - s * 0.32, cy - s * 0.85, s * 0.64, s * 0.9, 0, 180, Arc2D.OPEN));
        g.fill(new RoundRectangle2D.Double(cx - s * 0.5, cy - s * 0.15, s, s * 0.75, s * 0.15, s * 0.15));
        g.setColor(new Color(10, 20, 50));
        g.fill(new Ellipse2D.Double(cx - s * 0.08, cy + s * 0.12, s * 0.16, s * 0.16));
    }

    static void drawLockBadge(Graphics2D g, double cx, double cy, double k) {
        // translucent lock floating on the platform for locked ships
        drawLockIcon(g, cx, cy, 26 * k, new Color(255, 255, 255, 0));
    }

    static void drawCheck(Graphics2D g, double cx, double cy, double s, Color c) {
        g.setColor(c);
        g.setStroke(new BasicStroke((float) (s * 0.28), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D.Double p = new Path2D.Double();
        p.moveTo(cx - s * 0.5, cy); p.lineTo(cx - s * 0.12, cy + s * 0.38); p.lineTo(cx + s * 0.55, cy - s * 0.4);
        g.draw(p);
    }

    // =====================================================================
    //  SPACESHIP ARTWORK (procedural, no image files needed)
    // =====================================================================
    /** Draws a ship centred on (cx, cy). Nose points right. s = size multiplier. */
    static void drawShip(Graphics2D g0, ShipDef d, double cx, double cy, double s, double t) {
        Graphics2D g = (Graphics2D) g0.create();
        aa(g);
        g.translate(cx, cy);
        g.rotate(Math.toRadians(-9));
        g.scale(s, s * 0.62);

        double fw, span, sweep;
        switch (d.style) {
            case 1: fw = 0.9; span = 70; sweep = 56; break;
            case 2: fw = 0.7; span = 80; sweep = 72; break;
            case 3: fw = 1.25; span = 56; sweep = 22; break;
            case 4: fw = 0.95; span = 66; sweep = 30; break;
            case 5: fw = 0.85; span = 74; sweep = 60; break;   // sprinter: swept, slim
            case 6: fw = 1.0; span = 90; sweep = 80; break;    // hawk: long wings
            case 7: fw = 1.3; span = 58; sweep = 18; break;    // titan: broad and heavy
            case 8: fw = 0.95; span = 70; sweep = 48; break;   // aurora: balanced glider
            case 9: fw = 1.1; span = 84; sweep = 64; break;    // phoenix: wide flame wings
            default: fw = 1.0; span = 62; sweep = 40;
        }
        Color P = d.primary, S = d.secondary, A = d.accent;
        double pulse = 0.75 + 0.25 * Math.sin(t * 9);

        // engine glows (behind)
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            double ey = sgn * 8 * fw;
            g.setPaint(new RadialGradientPaint(new Point2D.Double(-108, ey), 38f, new float[]{0f, 0.4f, 1f},
                    new Color[]{alpha(Color.WHITE, (int) (230 * pulse)), alpha(A, (int) (170 * pulse)), alpha(A, 0)}));
            g.fill(new Ellipse2D.Double(-146, ey - 38, 76, 76));
        }

        // wings
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            Path2D.Double w = new Path2D.Double();
            w.moveTo(48, sgn * 10 * fw);
            w.lineTo(-18 - sweep, sgn * (10 * fw + span));
            w.lineTo(-92, sgn * (10 * fw + span * 0.78));
            w.lineTo(-76, sgn * 10 * fw);
            w.closePath();
            g.setPaint(new GradientPaint(40, 0, mix(P, Color.WHITE, 0.15), -90, 0, shade(S, 0.8)));
            g.fill(w);
            g.setColor(shade(S, 0.45)); g.setStroke(new BasicStroke(1.6f)); g.draw(w);
            g.setColor(alpha(A, 220)); g.setStroke(new BasicStroke(2.4f));
            g.draw(new Line2D.Double(46, sgn * 11 * fw, -16 - sweep, sgn * (10 * fw + span - 2)));
            g.setColor(alpha(shade(S, 0.4), 150)); g.setStroke(new BasicStroke(1f));
            g.draw(new Line2D.Double(0, sgn * 13 * fw, -62, sgn * (10 * fw + span * 0.6)));
        }

        // style details
        if (d.style == 3) {          // armored side pods
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                RoundRectangle2D pod = new RoundRectangle2D.Double(-70, sgn * (10 * fw + span * 0.5) - 8, 110, 16, 12, 12);
                g.setPaint(new GradientPaint(0, (float) (sgn * (10 * fw + span * 0.5) - 8), mix(P, Color.WHITE, 0.2), 0, (float) (sgn * (10 * fw + span * 0.5) + 8), shade(S, 0.7)));
                g.fill(pod); g.setColor(shade(S, 0.4)); g.draw(pod);
                g.setColor(alpha(A, (int) (230 * pulse)));
                g.fill(new Ellipse2D.Double(-76, sgn * (10 * fw + span * 0.5) - 5, 10, 10));
            }
        }
        if (d.style == 4) {          // canards + halo ring
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                Path2D.Double c = new Path2D.Double();
                c.moveTo(80, sgn * 8 * fw); c.lineTo(58, sgn * (8 * fw + 24)); c.lineTo(46, sgn * 8 * fw); c.closePath();
                g.setPaint(new GradientPaint(80, 0, A, 46, 0, S)); g.fill(c);
            }
            g.setColor(alpha(A, 150)); g.setStroke(new BasicStroke(2.5f));
            g.draw(new Ellipse2D.Double(-58, -34, 70, 68));
        }
        // tail fins
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            double fl = d.style == 1 || d.style == 2 ? 30 : 20;
            Path2D.Double f = new Path2D.Double();
            f.moveTo(-82, sgn * 9 * fw); f.lineTo(-104 - fl * 0.5, sgn * (9 * fw + fl)); f.lineTo(-108, sgn * 9 * fw); f.closePath();
            g.setPaint(new GradientPaint(-82, 0, S, -118, 0, shade(S, 0.55)));
            g.fill(f);
            g.setColor(alpha(A, 200)); g.setStroke(new BasicStroke(1.5f)); g.draw(new Line2D.Double(-82, sgn * 9 * fw, -104 - fl * 0.5, sgn * (9 * fw + fl)));
        }

        // fuselage
        Path2D.Double body = new Path2D.Double();
        body.moveTo(122, 0);
        body.curveTo(104, -9 * fw, 80, -15 * fw, 50, -17 * fw);
        body.lineTo(-8, -22 * fw); body.lineTo(-72, -22 * fw); body.lineTo(-100, -14 * fw); body.lineTo(-106, 0);
        body.lineTo(-100, 14 * fw); body.lineTo(-72, 22 * fw); body.lineTo(-8, 22 * fw); body.lineTo(50, 17 * fw);
        body.curveTo(80, 15 * fw, 104, 9 * fw, 122, 0);
        body.closePath();
        g.setPaint(new LinearGradientPaint(0, (float) (-22 * fw), 0, (float) (22 * fw), new float[]{0f, 0.45f, 1f},
                new Color[]{mix(P, Color.WHITE, 0.45), P, shade(P, 0.45)}));
        g.fill(body);
        g.setColor(shade(P, 0.3)); g.setStroke(new BasicStroke(1.8f)); g.draw(body);

        // panel lines & stripe
        g.setColor(new Color(0, 0, 0, 70)); g.setStroke(new BasicStroke(1.1f));
        g.draw(new Line2D.Double(-40, -21 * fw, -40, 21 * fw));
        g.draw(new Line2D.Double(-8, -21 * fw, -8, 21 * fw));
        g.draw(new Line2D.Double(70, -14 * fw, 70, 14 * fw));
        g.setColor(alpha(A, 230)); g.setStroke(new BasicStroke(3f));
        g.draw(new Line2D.Double(104, 0, -92, 0));
        g.setColor(alpha(S, 255)); g.setStroke(new BasicStroke(5f));
        g.draw(new Line2D.Double(-14, -17 * fw, -66, -17 * fw));
        g.draw(new Line2D.Double(-14, 17 * fw, -66, 17 * fw));

        // cockpit
        Ellipse2D canopy = new Ellipse2D.Double(8, -11 * fw, 64, 22 * fw);
        g.setPaint(new GradientPaint(0, (float) (-11 * fw), new Color(170, 235, 255), 0, (float) (11 * fw), new Color(10, 40, 120)));
        g.fill(canopy);
        g.setColor(alpha(Color.WHITE, 200));
        g.fill(new Ellipse2D.Double(18, -9 * fw, 30, 6 * fw));
        g.setColor(shade(P, 0.3)); g.setStroke(new BasicStroke(1.4f)); g.draw(canopy);

        // engine nozzles
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            double ey = sgn * 8 * fw;
            g.setColor(new Color(20, 24, 34));
            g.fill(new RoundRectangle2D.Double(-112, ey - 6, 14, 12, 6, 6));
            g.setPaint(new RadialGradientPaint(new Point2D.Double(-110, ey), 9f, new float[]{0f, 1f},
                    new Color[]{Color.WHITE, alpha(A, (int) (255 * pulse))}));
            g.fill(new Ellipse2D.Double(-117, ey - 7, 14, 14));
        }
        // nose lights
        g.setColor(alpha(A, (int) (255 * pulse)));
        g.fill(new Ellipse2D.Double(104, -3, 6, 6));
        g.dispose();
    }

    // =====================================================================
    //  SHIP CARD (carousel item)
    // =====================================================================
    private final class ShipCard extends JComponent {
        private final int index; private boolean hover;

        ShipCard(int index) {
            this.index = index;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { select(index, index > selected ? 1 : -1); }
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            ShipDef d = CATALOG.get(index);
            boolean sel = index == selected, owned = data.isOwned(d), eq = d.id.equals(data.getEquipped());
            int w = getWidth(), h = getHeight();
            Path2D p = chamfer(3, 3, w - 6, h - 6, h * 0.1);
            Color edge = sel ? new Color(90, 220, 255) : hover ? new Color(110, 160, 220) : new Color(110, 125, 150);
            g.setPaint(new GradientPaint(0, 0, new Color(18, 38, 88, 240), 0, h, new Color(6, 12, 34, 245)));
            g.fill(p);

            Shape oc = g.getClip();
            g.clip(p);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h * 0.45), w * 0.5f,
                    new float[]{0f, 1f}, new Color[]{alpha(d.accent, sel ? 70 : 38), alpha(d.accent, 0)}));
            g.fillRect(0, 0, w, h);

            g.setFont(font(Font.BOLD, h * 0.088)); g.setColor(Color.WHITE);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(d.name, (float) (w / 2.0 - fm.stringWidth(d.name) / 2.0), (float) (h * 0.14));

            double bob = sel ? Math.sin(t * 2) * 2 : 0;
            drawShip(g, d, w / 2.0, h * 0.42 + bob, w / 330.0, t);

            double stripH = owned ? h * 0.24 : h * 0.4;
            g.setPaint(owned ? new GradientPaint(0, (float) (h - stripH), new Color(25, 85, 190), 0, h, new Color(15, 50, 130))
                    : new GradientPaint(0, (float) (h - stripH), new Color(14, 20, 38), 0, h, new Color(8, 12, 26)));
            if (eq) g.setPaint(new GradientPaint(0, (float) (h - stripH), new Color(20, 140, 90), 0, h, new Color(10, 85, 55)));
            g.fill(new Rectangle2D.Double(0, h - stripH, w, stripH));

            if (owned) {
                String s = eq ? "EQUIPPED" : "OWNED";
                g.setFont(font(Font.BOLD, h * 0.11));
                FontMetrics f2 = g.getFontMetrics();
                double tw = f2.stringWidth(s) + h * 0.14;
                drawCheck(g, w / 2.0 - tw / 2.0 + h * 0.04, h - stripH / 2.0, h * 0.065, Color.WHITE);
                g.setColor(Color.WHITE);
                g.drawString(s, (float) (w / 2.0 - tw / 2.0 + h * 0.14), (float) (h - stripH / 2.0 + f2.getAscent() * 0.36));
            } else {
                g.setFont(font(Font.BOLD, h * 0.1));
                FontMetrics f2 = g.getFontMetrics();
                String s = "LOCKED";
                double tw = f2.stringWidth(s) + h * 0.16;
                drawLockIcon(g, w / 2.0 - tw / 2.0 + h * 0.05, h - stripH + h * 0.12, h * 0.1, new Color(220, 230, 245));
                g.setColor(new Color(220, 230, 245));
                g.drawString(s, (float) (w / 2.0 - tw / 2.0 + h * 0.17), (float) (h - stripH + h * 0.145));
                String price = fmt(d.price);
                g.setFont(font(Font.BOLD, h * 0.105));
                FontMetrics f3 = g.getFontMetrics();
                double pw = f3.stringWidth(price) + h * 0.15;
                drawCoin(g, w / 2.0 - pw / 2.0 + h * 0.05, h - h * 0.1, h * 0.05);
                g.setColor(host.getCoins() >= d.price ? Color.WHITE : new Color(255, 140, 130));
                g.drawString(price, (float) (w / 2.0 - pw / 2.0 + h * 0.15), (float) (h - h * 0.1 + f3.getAscent() * 0.34));
            }
            g.setClip(oc);

            if (sel) glow(g, p, edge, 3f); else { g.setColor(edge); g.setStroke(new BasicStroke(2f)); g.draw(p); }
            g.dispose();
        }
    }

    // =====================================================================
    //  HUD BUTTON (custom painted JButton)
    // =====================================================================
    static final class HudButton extends JButton {
        enum Style { GOLD, CYAN, GREEN, DARK }
        enum Icon { NONE, HOME, LEFT, RIGHT }
        private Style style; private final Icon icon;

        HudButton(String text, Style style, Icon icon) {
            super(text);
            this.style = style; this.icon = icon;
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        void setStyle(Style s) { this.style = s; repaint(); }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            aa(g);
            int w = getWidth(), h = getHeight();
            boolean en = isEnabled(), hov = en && getModel().isRollover(), press = en && getModel().isArmed();
            Color top, bot, edge, txt = Color.WHITE;
            switch (style) {
                case GOLD: top = new Color(255, 222, 80); bot = new Color(232, 150, 10); edge = new Color(255, 242, 160); txt = new Color(75, 42, 0); break;
                case CYAN: top = new Color(50, 175, 255); bot = new Color(10, 70, 175); edge = new Color(150, 232, 255); break;
                case GREEN: top = new Color(60, 215, 140); bot = new Color(10, 125, 80); edge = new Color(170, 255, 210); break;
                default: top = new Color(24, 56, 120); bot = new Color(8, 22, 60); edge = new Color(70, 165, 255);
            }
            if (!en && style != Style.GREEN) {
                Color gray = new Color(55, 65, 88);
                top = mix(top, gray, 0.75); bot = mix(bot, gray, 0.8); edge = mix(edge, gray, 0.6); txt = new Color(150, 160, 180);
            }
            if (press) { top = shade(top, 0.85); bot = shade(bot, 0.85); }
            Path2D p = chamfer(3, 3, w - 6, h - 6, Math.min(h * 0.28, 14));
            if (hov) glow(g, p, edge, 2f);
            g.setPaint(new GradientPaint(0, 0, top, 0, h, bot));
            g.fill(p);
            Shape oc = g.getClip();
            g.clip(p);
            g.setColor(new Color(255, 255, 255, hov ? 70 : 40));
            g.fill(new Rectangle2D.Double(0, 0, w, h * 0.45));
            g.setClip(oc);
            g.setColor(edge); g.setStroke(new BasicStroke(2f)); g.draw(p);

            String text = getText();
            double textCx = w / 2.0;
            double ih = h * 0.42;
            if (icon != Icon.NONE) {
                double ix = text == null ? w / 2.0 : w * 0.24;
                drawIcon(g, ix, h / 2.0, ih, txt);
                textCx = w * 0.6;
            }
            if (text != null && !text.isEmpty()) {
                String[] lines = text.split("\n");
                double[] sizes = new double[lines.length];
                for (int i = 0; i < lines.length; i++) {
                    sizes[i] = lines.length == 1 ? h * (icon != Icon.NONE ? 0.34 : 0.4)
                            : (style == Style.GOLD ? (i == 0 ? h * 0.3 : h * 0.4) : h * 0.24);
                }
                double total = 0;
                for (double sz : sizes) total += sz * 1.12;
                double y = h / 2.0 - total / 2.0;
                for (int i = 0; i < lines.length; i++) {
                    g.setFont(font(Font.BOLD | (style == Style.GOLD && i == 1 ? Font.ITALIC : 0), sizes[i]));
                    FontMetrics fm = g.getFontMetrics();
                    y += sizes[i] * 1.0;
                    if (style == Style.GOLD && i == 0 && lines.length == 2)
                        drawCoin(g, textCx - fm.stringWidth(lines[i]) / 2.0 - sizes[i] * 0.7, y - sizes[i] * 0.35, sizes[i] * 0.5);
                    g.setColor(txt);
                    g.drawString(lines[i], (float) (textCx - fm.stringWidth(lines[i]) / 2.0), (float) y);
                    y += sizes[i] * 0.12;
                }
            }
            g.dispose();
        }

        private void drawIcon(Graphics2D g, double cx, double cy, double s, Color c) {
            g.setColor(c);
            g.setStroke(new BasicStroke((float) (s * 0.2), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (icon) {
                case HOME: {
                    Path2D.Double roof = new Path2D.Double();
                    roof.moveTo(cx - s * 0.9, cy - s * 0.05); roof.lineTo(cx, cy - s * 0.85); roof.lineTo(cx + s * 0.9, cy - s * 0.05);
                    g.draw(roof);
                    g.fill(new Rectangle2D.Double(cx - s * 0.58, cy, s * 1.16, s * 0.8));
                    g.setColor(new Color(10, 30, 80));
                    g.fill(new Rectangle2D.Double(cx - s * 0.16, cy + s * 0.25, s * 0.32, s * 0.55));
                    break;
                }
                case LEFT: {
                    Path2D.Double a = new Path2D.Double();
                    a.moveTo(cx + s * 0.35, cy - s * 0.8); a.lineTo(cx - s * 0.4, cy); a.lineTo(cx + s * 0.35, cy + s * 0.8);
                    g.draw(a); break;
                }
                case RIGHT: {
                    Path2D.Double a = new Path2D.Double();
                    a.moveTo(cx - s * 0.35, cy - s * 0.8); a.lineTo(cx + s * 0.4, cy); a.lineTo(cx - s * 0.35, cy + s * 0.8);
                    g.draw(a); break;
                }
                default:
            }
        }
    }

    // =====================================================================
    //  STANDALONE PREVIEW (run this file directly to test)
    // =====================================================================
    static final class StandaloneHost implements Host {
        private final Path file = Paths.get(System.getProperty("user.home"), ".astranum", "standalone_profile.properties");
        private final Properties p = new Properties();
        private final JFrame frame;

        StandaloneHost(JFrame frame) {
            this.frame = frame;
            if (Files.exists(file)) { try (InputStream in = Files.newInputStream(file)) { p.load(in); } catch (IOException ignored) { } }
        }
        public String getUsername() { return "PilotDemo"; }
        public boolean isGuest() { return false; }
        public int getCoins() { try { return Integer.parseInt(p.getProperty("coins", "150000")); } catch (NumberFormatException e) { return 150000; } }
        public boolean spendCoins(int n) {
            int c = getCoins();
            if (n <= 0 || c < n) return false;
            p.setProperty("coins", String.valueOf(c - n));
            try { Files.createDirectories(file.getParent()); try (OutputStream o = Files.newOutputStream(file)) { p.store(o, "demo"); } } catch (IOException ignored) { }
            return true;
        }
        public int getBestScore() { return 5000; }
        public int getPilotLevel() { return 1; }
        public double getLevelProgress() { return 0.3; }
        public void onHome() { frame.dispose(); System.exit(0); }
        public void onBack() { frame.dispose(); System.exit(0); }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("ASTRANUM - Spaceship Garage (preview)");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.setContentPane(new SpaceshipGarage(new StandaloneHost(f)));
            f.pack();
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }
}
