
import javax.sound.sampled.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;
import java.util.prefs.Preferences;
import astranum.story.DialogueBox;
import astranum.story.StoryCollectionPanel;
import astranum.story.StoryPlanet;
import astranum.story.StoryProgress;

public class ASTRANUM extends JPanel implements ActionListener, KeyListener, MouseListener, MouseMotionListener {

    // ============ WINDOW ============
    static final int GW = 1100, GH = 650;
    static final int MAX_LEVEL = 8;
    static final int COINS_PER_STAR = 250, COINS_PER_CRYSTAL = 1000, COINS_PER_LEVEL = 1000;
    static final String[] PLANETS = {"MERCURY","VENUS","EARTH","MARS","JUPITER","SATURN","URANUS","NEPTUNE"};
    static final String[] TAGS = {
        "Closest to the sun. Watch the heat!",
        "Toxic clouds and fast rocks!",
        "Home sweet home. Easy start!",
        "Red dust storms ahead!",
        "The giant. Huge asteroids!",
        "Rings of ice. Slippery path!",
        "Sideways planet. Weird gravity!",
        "The final frontier. Good luck!"};
    // Level 1 (Mercury) is the entry planet, so it is tuned gentler. Levels 2-8 are unchanged.
    static final int[] GOALS = {10,20,25,30,40,50,60,75};
    static final Color[] SKY_TOP = {
        new Color(60,40,30), new Color(80,60,20), new Color(5,10,40), new Color(60,15,10),
        new Color(70,50,30), new Color(50,45,30), new Color(20,50,70), new Color(5,10,50)};
    static final Color[] SKY_BOT = {
        new Color(120,80,50), new Color(140,100,30), new Color(20,5,60), new Color(120,40,20),
        new Color(120,80,40), new Color(90,80,50), new Color(40,90,120), new Color(5,5,30)};
    static final String[] CHECKPOINT_BOSSES = {
        "EMBER IMP", "VENOM WISP", "MOON GOBBLER", "DUST WRAITH",
        "STORM EYE", "FROST LURKER", "TILT TENTACLE", "VOID STARER"};
    static final String[] PLANET_BOSSES = {
        "MOLTEN BEHEMOTH", "VENUS HYDRA", "TERRA TYRANT", "MARS WARLORD",
        "JOVE COLOSSUS", "SATURN SERPENT", "URANUS TITAN", "NEPTUNE LEVIATHAN"};
    static final Color[] BOSS_COLORS = {
        new Color(240,120,50), new Color(190,210,60), new Color(60,200,170), new Color(235,70,60),
        new Color(235,165,80), new Color(200,170,235), new Color(90,225,235), new Color(120,105,255)};

    enum State { INTRO, AUTH, ACCOUNT, ACCOUNT_FORM, MENU, MODE_SELECT, SOLO_LEVELS, STORY_COLLECTION, PROFILE, HOWTO, GARAGE, LEVELS, LEVEL_INTRO, PLAYING, PAUSED, REVIVE, LEVEL_COMPLETE, GAME_OVER, VICTORY }
    enum Mode { SOLO, COOP, VERSUS }

    static final int MENU_ITEMS = 5;

    // ============ CORE ============
    JFrame frame;
    FullScreenManager fullScreenManager;
    javax.swing.Timer timer;
    Random rnd = new Random();
    Preferences prefs = Preferences.userNodeForPackage(ASTRANUM.class);   // only used for the local co-op partner (P2)
    AccountManager accounts = new AccountManager();
    Account account;          // null until the player logs in / continues as guest
    int starsReported = 0;

    State state = State.INTRO;
    Mode mode = Mode.SOLO;
    int frameCount = 0, introFrame = 0, levelIntroTimer = 0, flashAlpha = 0, shake = 0;

    int score = 0, score2 = 0, highScore = 0;
    int lives = 3, lives2 = 3;
    int starsCollected = 0, crystalsCollected = 0;
    int levelProgress = 0, levelProgress2 = 0, levelGoal = 15, level = 1, unlockedLevel = 1, levelBonus = 0;

    int menuIndex = 0, levelCursor = 1;

    String message = ""; int messageTimer = 0;
    String gameOverReason = "";

    // ============ PROFILES ============
    String p1Name = "PLAYER 1", p2Name = "PLAYER 2";
    Color p1Suit = new Color(245,245,250), p2Suit = new Color(255,180,120);
    Color p1Visor = new Color(60,140,230), p2Visor = new Color(230,80,80);
    SpaceshipGarage.ShipDef equippedShip = SpaceshipGarage.CATALOG.get(0);
    int profileEditing = 1;

    static final Color[] SUIT_COLORS = {
        new Color(245,245,250), new Color(255,180,120), new Color(120,220,160),
        new Color(255,120,180), new Color(180,160,255), new Color(255,220,90),
        new Color(100,200,255), new Color(220,220,220)};
    static final Color[] VISOR_COLORS = {
        new Color(60,140,230), new Color(230,80,80), new Color(80,230,160),
        new Color(255,150,40), new Color(200,80,255), new Color(80,255,255)};

    // ============ MATH REVIVE ============
    long reviveEndTime; long reviveTotalMs = 5000;
    String mathQuestion = ""; int correctAnswer;
    int mathTier = 1, reviveCount = 0, mathCombo = 0, bestCombo = 0;
    int lastTickSecond = -1; int[] answerChoices = new int[4];
    int revivingPlayer = 1;

    // ============ PLAYERS ============
    int p1X = 150, p1Y = GH/2, p2X = 150, p2Y = GH/2 + 80;
    final int PW = 72, PH = 42;
    double v1Y = 0, v2Y = 0;
    boolean p1Up, p1Down, p2Up, p2Down;
    int inv1 = 0, inv2 = 0;
    boolean p1Alive = true, p2Alive = true;

    // ============ POWER-UPS ============
    boolean sh1=false, mg1=false, sp1=false, db1=false;
    boolean sh2=false, mg2=false, sp2=false, db2=false;
    int sh1T=0, mg1T=0, sp1T=0, db1T=0;
    // Player 1 uses the equipped garage ship's tuning; Player 2 has no garage ship and keeps the standard values.
    ShipTuning tune1 = ShipTuning.STANDARD, tune2 = ShipTuning.STANDARD;
    int sh1Max = 600;
    // Briefings: the planet we last briefed (so retries stay quiet) and one waiting for the dialogue to be free.
    private int briefedLevel, pendingBriefing;
    private boolean briefingActive;
    int sh2T=0, mg2T=0, sp2T=0, db2T=0;

    // ============ WORLD OBJECTS ============
    ArrayList<Asteroid> asteroids = new ArrayList<>();
    ArrayList<Comet> comets = new ArrayList<>();
    ArrayList<Star> stars = new ArrayList<>();
    ArrayList<Crystal> crystals = new ArrayList<>();
    ArrayList<PowerUp> powerUps = new ArrayList<>();
    ArrayList<SolarFlare> flares = new ArrayList<>();
    ArrayList<Planet3D> planets = new ArrayList<>();
    ArrayList<Explosion> explosions = new ArrayList<>();
    ArrayList<Particle> particles = new ArrayList<>();
    ArrayList<BgStar> bgStars = new ArrayList<>();
    ArrayList<Nebula> nebulas = new ArrayList<>();
    ArrayList<Bullet> bullets = new ArrayList<>();
    ArrayList<EnemyShot> enemyShots = new ArrayList<>();
    Boss activeBoss;
    boolean checkpointBossDefeated, planetBossDefeated;
    boolean p1Firing, p2Firing;
    int fireCooldown1, fireCooldown2, bossGap, bossBannerTimer, shotCount, hitStop;

    ArrayList<Asteroid> asteroidsP2 = new ArrayList<>();
    ArrayList<Comet> cometsP2 = new ArrayList<>();
    ArrayList<Star> starsP2 = new ArrayList<>();
    ArrayList<Crystal> crystalsP2 = new ArrayList<>();
    ArrayList<PowerUp> powerUpsP2 = new ArrayList<>();
    ArrayList<SolarFlare> flaresP2 = new ArrayList<>();

    int spawnC=0, starC=0, puC=0, evC=0;
    int spawnC2=0, starC2=0, puC2=0, evC2=0;

    // ============ ALIEN ============
    String alienHint = "Welcome, traveler. Collect stars to open the portal!";
    int alienTimer = 0, alienBlink = 0;

    // ============ LOST ASTRONAUT STORY ============
    final StoryProgress storyProgress = new StoryProgress();
    final StoryCollectionPanel storyCollection = new StoryCollectionPanel(storyProgress);
    final DialogueBox astronautDialogue = new DialogueBox();

    // ============ WARP INTRO ============
    final int WC = 260;
    double[] wA = new double[WC], wD = new double[WC], wS = new double[WC];

    // ============ SWING ============
    JLabel scoreLabel = new JLabel("Score: 0");
    JLabel score2Label = new JLabel("");
    JLabel bestLabel = new JLabel("Best: 0");
    JLabel zoneLabel = new JLabel("Level 1: MERCURY");
    JLabel statusLabel = new JLabel("LOADING");
    JLabel modeLabel = new JLabel("Mode: SOLO");

    JButton pauseBtn = new JButton("PAUSE / RESUME");
    JButton soundBtn = new JButton("SOUND: ON");
    JButton menuBtn = new JButton("MAIN MENU");
    JButton restartBtn = new JButton("RESTART");
    JButton exitBtn = new JButton("EXIT");

    JPanel topPanel = hudBar(new FlowLayout(FlowLayout.LEFT, 18, 6), true);
    JPanel bottomPanel = hudBar(new FlowLayout(FlowLayout.CENTER, 12, 6), false);
    final MainMenuRenderer menuArt = new MainMenuRenderer(this);
    final AuthScreenRenderer authArt = new AuthScreenRenderer(this);
    State lastState = State.INTRO;
    int fadeT = 0;

    JPanel revivePanel;
    SpaceshipGarage garagePanel;
    JLabel reviveTierLabel, reviveQuestionLabel, reviveTimerLabel, reviveWhoLabel;
    JProgressBar reviveBar;
    JButton[] answerButtons = new JButton[4];

    // ============================================================
    // CONSTRUCTOR
    // ============================================================
    public ASTRANUM(JFrame f) {
        this.frame = f;
        this.fullScreenManager = f == null ? null : new FullScreenManager(f);
        storyCollection.setOnBack(this::closeStoryCollection);
        storyProgress.addListener(planet -> SwingUtilities.invokeLater(() ->
            astronautDialogue.play(NovaDialogue.forMemory(planet, storyProgress.count()),
                choice -> {
                    // After the final memory the ending plays first; the archive is offered from there.
                    if (choice == 1 && !storyProgress.isComplete()) {
                        showStoryCollection();
                    }
                },
                () -> {
                    if (storyProgress.isComplete()) playFinalRevelation();
                    else playPendingBriefing();
                })));
        garagePanel = new SpaceshipGarage(new SpaceshipGarage.Host() {
            @Override public String getUsername() { return account != null ? account.getUsername() : "guest"; }
            @Override public boolean isGuest() { return account == null || !account.canSaveProgress(); }
            @Override public int getCoins() { return account != null ? account.getCoins() : 0; }
            @Override public boolean spendCoins(int amount) {
                if (account == null || !account.spendCoins(amount)) return false;
                if (!accounts.save()) {
                    account.addCoins(amount);
                    return false;
                }
                return true;
            }
            @Override public int getBestScore() { return highScore; }
            @Override public int getStars() { return account != null ? account.getTotalStars() : 0; }
            @Override public int getPilotLevel() { return Math.max(1, unlockedLevel); }
            @Override public double getLevelProgress() { return (levelProgress <= 0) ? 0.0 : Math.min(1.0, levelProgress / (double) Math.max(1, levelGoal)); }
            @Override public void onEquipChanged(String shipId) { setEquippedShip(shipId); }
            @Override public void onHome() { goSoloHub(); }
            @Override public void onBack() { goSoloHub(); }
        });
        refreshEquippedShip();
        garagePanel.setVisible(false);
        setPreferredSize(new Dimension(GW, GH));
        setFocusable(true);
        addKeyListener(this); addMouseListener(this); addMouseMotionListener(this);

        try {
            p2Name = prefs.get("p2Name", "PLAYER 2");
            p2Suit = new Color(prefs.getInt("p2Suit", p2Suit.getRGB()), true);
            p2Visor = new Color(prefs.getInt("p2Visor", p2Visor.getRGB()), true);
        } catch (Exception ignored) {}

        setupControls();
        createBg(); createPlanets(); createWarp();
        SoundFX.init();
        updateTopPanelVisibility();
        timer = new javax.swing.Timer(16, this);
        timer.start();
    }

    void setupControls() {
        topPanel.setBackground(new Color(8,8,30));
        bottomPanel.setBackground(new Color(8,8,30));
        styleLbl(scoreLabel, Color.WHITE); styleLbl(score2Label, new Color(255,180,120));
        styleLbl(bestLabel, new Color(255,215,0)); styleLbl(zoneLabel, new Color(120,220,255));
        styleLbl(statusLabel, Color.YELLOW); styleLbl(modeLabel, new Color(180,255,180));
        topPanel.add(scoreLabel); topPanel.add(score2Label); topPanel.add(sep()); topPanel.add(bestLabel);
        topPanel.add(sep()); topPanel.add(zoneLabel); topPanel.add(sep());
        topPanel.add(modeLabel); topPanel.add(sep()); topPanel.add(statusLabel);

        for (JButton b : new JButton[]{pauseBtn,soundBtn,menuBtn,restartBtn,exitBtn}) styleBtn(b);
        pauseBtn.addActionListener(e->togglePause());
        soundBtn.addActionListener(e->toggleSound());
        menuBtn.addActionListener(e->goMenu());
        restartBtn.addActionListener(e->{ if (inRun()) startGame(level); });
        exitBtn.addActionListener(e->{ syncAccount(); System.exit(0); });
        bottomPanel.add(pauseBtn); bottomPanel.add(restartBtn);
        bottomPanel.add(soundBtn); bottomPanel.add(menuBtn); bottomPanel.add(exitBtn);
    }

    void updateTopPanelVisibility() {
        boolean show2 = (mode==Mode.COOP);
        score2Label.setVisible(show2);
        if (show2) score2Label.setText(p2Name+": "+score2);
        topPanel.revalidate();
        topPanel.repaint();
    }

    boolean inRun(){
        return state==State.PLAYING||state==State.PAUSED||state==State.LEVEL_INTRO
             ||state==State.REVIVE||state==State.LEVEL_COMPLETE||state==State.GAME_OVER;
    }

    boolean menuScene(){
        switch (state){
            case AUTH: case ACCOUNT: case ACCOUNT_FORM: case MENU: case MODE_SELECT:
            case SOLO_LEVELS: case STORY_COLLECTION: case PROFILE: case HOWTO: case GARAGE: case LEVELS: return true;
            default: return false;
        }
    }

    JLabel sep(){
        JLabel l = new JLabel("|");
        l.setForeground(new Color(0,180,255));
        l.setFont(new Font("Arial",Font.BOLD,16));
        return l;
    }

    JPanel hudBar(LayoutManager lm, final boolean top){
        JPanel p = new JPanel(lm){
            @Override protected void paintComponent(Graphics g){
                Graphics2D g2 = (Graphics2D)g.create();
                int w = getWidth(), h = getHeight();
                g2.setPaint(new GradientPaint(0,0,new Color(3,8,34),0,h,new Color(8,24,78)));
                g2.fillRect(0,0,w,h);
                g2.setColor(new Color(0,200,255,60));
                g2.fillRect(0,top?h-6:3,w,4);
                g2.setPaint(new GradientPaint(0,0,new Color(0,120,255),w,0,new Color(0,220,255)));
                g2.fillRect(0,top?h-2:0,w,2);
                if (top){
                    for (int i=0;i<4;i++){
                        int x = w-250+i*22;
                        g2.setColor(new Color(0,190,255,70+i*40));
                        g2.fillPolygon(new int[]{x,x+12,x+22,x+10},new int[]{h-3,h-3,3,3},4);
                    }
                }
                g2.dispose();
            }
        };
        p.setOpaque(true);
        return p;
    }

    void closeProfile(){
        save();
        state = State.MODE_SELECT;
        menuIndex = 2;
        SoundFX.play(SoundFX.click);
    }

    Rectangle profileOkRect(){ return new Rectangle(GW/2-150,545,300,50); }

    void updateMenuControls(){
        boolean run = state==State.PLAYING||state==State.PAUSED||state==State.LEVEL_INTRO
                   ||state==State.REVIVE||state==State.LEVEL_COMPLETE||state==State.GAME_OVER;
        boolean pz  = state==State.PLAYING||state==State.PAUSED;
        if (pauseBtn.isEnabled()   != pz)  pauseBtn.setEnabled(pz);
        if (restartBtn.isEnabled() != run) restartBtn.setEnabled(run);
        for (JButton b : new JButton[]{pauseBtn,restartBtn,soundBtn,menuBtn,exitBtn})
            if (!b.isVisible()) b.setVisible(true);

        boolean showBars = state != State.AUTH && state != State.GARAGE;
        if (topPanel.isVisible() != showBars){
            topPanel.setVisible(showBars);
            bottomPanel.setVisible(showBars);
            if (frame != null && !fullScreenManager.isFullScreen()) {
                frame.pack();                               // window shrinks/grows around the 1100x650 canvas
                frame.setLocationRelativeTo(null);
            }
            requestFocusInWindow();
        }
        if (storyCollection.isVisible() != (state == State.STORY_COLLECTION)) {
            storyCollection.refresh();
            storyCollection.setVisible(state == State.STORY_COLLECTION);
        }
        if (state == State.STORY_COLLECTION) {
            Container parent = storyCollection.getParent();
            if (parent instanceof JLayeredPane) {
                JLayeredPane layers = (JLayeredPane) parent;
                layers.setLayer(storyCollection, JLayeredPane.MODAL_LAYER);
                layers.moveToFront(storyCollection);
                storyCollection.repaint();
            }
        }
    }

    void styleLbl(JLabel l, Color c){ l.setForeground(c); l.setFont(new Font("Arial",Font.BOLD,15)); }
    void styleBtn(JButton b){
        b.setFocusable(false); b.setBackground(new Color(30,40,95)); b.setForeground(Color.WHITE);
        b.setFont(new Font("Arial",Font.BOLD,13));
        b.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(90,120,220),2),
            BorderFactory.createEmptyBorder(5,12,5,12)));
    }

    // ============================================================
    // FLOW
    // ============================================================
    void goMenu(){
        // A mission briefing does not follow the pilot into the menu; it plays again on the next visit.
        if (briefingActive) { astronautDialogue.dismiss(); briefingActive = false; briefedLevel = 0; pendingBriefing = 0; }
        if (garagePanel != null) garagePanel.setVisible(false);
        if (account == null){ goAuth(); return; }
        syncAccount();
        hideRevive();
        state = State.MENU; level = 1; menuIndex = 0;
        p1Up=p1Down=p2Up=p2Down=false;
        clearObjects(); createBg(); createPlanets();
        updateTopPanelVisibility();
        SoundFX.playMusic("menu");
    }

    void openGarage(){
        garagePanel.refresh();
        Container parent = garagePanel.getParent();
        if (parent instanceof JLayeredPane) {
            JLayeredPane layers = (JLayeredPane) parent;
            layers.setLayer(garagePanel, JLayeredPane.POPUP_LAYER);
            layers.moveToFront(garagePanel);
        }
        state = State.GARAGE;
        garagePanel.setVisible(true);
        garagePanel.revalidate();
        garagePanel.repaint();
        if (parent != null) parent.repaint();
        SoundFX.playMusic("menu");
    }

    void goSoloHub(){
        if (garagePanel != null) garagePanel.setVisible(false);
        mode = Mode.SOLO;
        updateTopPanelVisibility();
        levelCursor = unlockedLevel;
        state = State.SOLO_LEVELS;
        requestFocusInWindow();
        SoundFX.playMusic("menu");
    }

    void showStoryCollection(){
        storyCollection.refresh();
        state = State.STORY_COLLECTION;
        storyCollection.setVisible(true);
        Container parent = storyCollection.getParent();
        if (parent instanceof JLayeredPane) {
            JLayeredPane layers = (JLayeredPane) parent;
            layers.setLayer(storyCollection, JLayeredPane.MODAL_LAYER);
            layers.moveToFront(storyCollection);
        }
        storyCollection.revalidate();
        storyCollection.repaint();
    }

    void closeStoryCollection(){
        state = State.SOLO_LEVELS;
        levelCursor = unlockedLevel;
        storyCollection.setVisible(false);
        SoundFX.play(SoundFX.click);
        requestFocusInWindow();
    }

    void startGame(int fromLevel){
        if (account == null){ goAuth(); return; }
        refreshEquippedShip();
        flushStats();
        account.recordGame();
        score = 0; score2 = 0; lives = 3; lives2 = 3;
        starsCollected = 0; crystalsCollected = 0; starsReported = 0;
        reviveCount = 0; mathCombo = 0; bestCombo = 0;
        p1Alive = p2Alive = true;
        sh1=mg1=sp1=db1=sh2=mg2=sp2=db2=false;
        sh1T=mg1T=sp1T=db1T=sh2T=mg2T=sp2T=db2T=0;
        startLevel(fromLevel);
    }

    /** Plays the story's ending once all eight memories are recovered. */
    void playFinalRevelation(){
        astronautDialogue.play(FinalRevelation.script(), choice -> {
            if (choice == 1) showStoryCollection();
        }, null);
    }

    /** NOVA's opening. The pilot hears it once; a guest hears it every session. */
    void playIntroduction(){
        astronautDialogue.play(NovaDialogue.introduction(), null, () -> {
            if (account != null) { account.markIntroSeen(); accounts.save(); }
            playPendingBriefing();
        });
    }

    /** Gives the mission line for a planet that is the current objective and not yet recovered. */
    void requestBriefing(int nl){
        StoryPlanet planet = StoryPlanet.values()[nl-1];
        if (nl == briefedLevel || storyProgress.isCollected(planet) || storyProgress.nextObjective() != planet) return;
        briefedLevel = nl;
        pendingBriefing = nl;
        playPendingBriefing();
    }

    /** Plays a waiting briefing as soon as the dialogue box is free. */
    void playPendingBriefing(){
        if (pendingBriefing == 0 || astronautDialogue.isPlaying()) return;
        StoryPlanet planet = StoryPlanet.values()[pendingBriefing-1];
        pendingBriefing = 0;
        briefingActive = true;
        astronautDialogue.play(NovaDialogue.briefing(planet), null, () -> briefingActive = false);
    }

    /** When a planet starts with a lost heart, Player 1 uses one repair kit from their garage to restore it. */
    void applyRepairKit(){
        if (account == null || lives >= 3) return;
        if (SpaceshipGarage.useRepairKit(account.getUsername(), !account.canSaveProgress())) {
            lives++;
            setMsg("REPAIR KIT USED: +1 HEART", 150);
        }
    }

    void startLevel(int nl){
        level = nl; levelGoal = GOALS[level-1];
        levelProgress = 0; levelProgress2 = 0; levelBonus = 0;
        checkpointBossDefeated = planetBossDefeated = false;
        p1Firing = p2Firing = false;
        fireCooldown1 = fireCooldown2 = 0;
        bossGap = bossBannerTimer = hitStop = 0;
        inv1 = inv2 = 0;
        clearObjects(); createBg(); createPlanets();
        spawnC=starC=puC=evC=0;
        spawnC2=starC2=puC2=evC2=0;
        if (mode==Mode.VERSUS){
            p1X = -120; p1Y = GH/4 - PH/2;
            p2X = -120; p2Y = 3*GH/4 - PH/2;
        } else {
            p1X = -120; p1Y = GH/2 - 40;
            p2X = -120; p2Y = GH/2 + 60;
        }
        v1Y = v2Y = 0;
        p1Alive = p2Alive = true;
        if (lives < 1) lives = 1;
        if (lives2 < 1) lives2 = 1;
        levelIntroTimer = 0;
        state = State.LEVEL_INTRO;
        message = ""; messageTimer = 0;
        applyRepairKit();
        requestBriefing(nl);
        alienHint = "Level " + level + ": " + PLANETS[level-1] + " - " + TAGS[level-1];
        alienTimer = 220;
        updateTopPanelVisibility();
        SoundFX.play(SoundFX.levelUp);
        SoundFX.playMusic("game");
        requestFocusInWindow();
    }

    void clearObjects(){
        asteroids.clear(); comets.clear(); stars.clear(); crystals.clear();
        powerUps.clear(); flares.clear(); explosions.clear(); particles.clear();
        asteroidsP2.clear(); cometsP2.clear(); starsP2.clear();
        crystalsP2.clear(); powerUpsP2.clear(); flaresP2.clear();
        bullets.clear(); enemyShots.clear(); activeBoss = null;
    }

    void togglePause(){
        if (state==State.PLAYING){ p1Firing=p2Firing=false; state=State.PAUSED; SoundFX.play(SoundFX.click); }
        else if (state==State.PAUSED){ state=State.PLAYING; SoundFX.play(SoundFX.click); }
        requestFocusInWindow();
    }
    void toggleSound(){
        SoundFX.setEnabled(!SoundFX.enabled);
        soundBtn.setText("SOUND: " + (SoundFX.enabled?"ON":"OFF"));
        SoundFX.play(SoundFX.click);
        requestFocusInWindow();
    }

    void completeLevel(){
        levelBonus = 500*level;
        boolean player1Won = mode != Mode.VERSUS || levelProgress >= levelGoal;
        if (mode==Mode.VERSUS){
            if (levelProgress >= levelGoal) score += levelBonus;
            else                            score2 += levelBonus;
        } else {
            score += levelBonus;
            if (mode==Mode.COOP) score2 = score;
        }
        if (player1Won) awardCoins(COINS_PER_LEVEL * level);
        if (score > highScore) highScore = score;
        if (level < MAX_LEVEL && unlockedLevel < level+1) unlockedLevel = level+1;
        // Every mode records the planet's fragment on the signed-in account. Versus rivals who are not
        // the account holder have no account, so only the account holder's progress is recorded.
        storyProgress.award(StoryPlanet.values()[level-1]);
        save();
        clearObjects(); SoundFX.stopMusic(); SoundFX.play(SoundFX.levelUp);
        state = (level >= MAX_LEVEL) ? State.VICTORY : State.LEVEL_COMPLETE;
    }

    /** Saves local settings (co-op partner) and the active account's progress. */
    void save(){
        try {
            prefs.put("p2Name", p2Name);
            prefs.putInt("p2Suit", p2Suit.getRGB());
            prefs.putInt("p2Visor", p2Visor.getRGB());
        } catch (Exception ignored) {}
        syncAccount();
    }

    /** Copies in-game progress into the Account object and writes it to disk (registered players only). */
    void syncAccount(){
        if (account == null) return;
        flushStats();
        account.setDisplayName(p1Name);
        p1Name = account.getDisplayName();
        account.setSuitRGB(p1Suit.getRGB());
        account.setVisorRGB(p1Visor.getRGB());
        account.submitScore(highScore);
        account.unlockLevel(unlockedLevel);
        accounts.save();
    }

    void flushStats(){
        if (account == null) return;
        account.addStars(starsCollected - starsReported);
        starsReported = starsCollected;
    }

    // ============================================================
    // LOOP
    // ============================================================
    @Override public void actionPerformed(ActionEvent e){
        frameCount++;
        switch (state){
            case INTRO: updateIntro(); break;
            case AUTH: case ACCOUNT: case ACCOUNT_FORM:
            case MENU: case MODE_SELECT: case SOLO_LEVELS: case STORY_COLLECTION: case PROFILE: case HOWTO: case GARAGE: case LEVELS:
                updateBackdrop(1.4); break;
            case LEVEL_INTRO: updateLevelIntro(); break;
            case PLAYING: if (hitStop>0) hitStop--; else updateGame(); break;
            case REVIVE: updateReviveTimer(); break;
            case LEVEL_COMPLETE: case GAME_OVER: case VICTORY:
                updateBackdrop(1.0); updateParticles();
                if (state==State.VICTORY && frameCount%2==0) spawnConfetti();
                break;
            default: break;
        }
        if (messageTimer>0) messageTimer--;
        if (flashAlpha>0) flashAlpha = Math.max(0, flashAlpha-8);
        if (shake>0) shake--;
        if (alienTimer>0) alienTimer--;
        alienBlink = (alienBlink+1)%40;
        if (state != lastState){ lastState = state; fadeT = 16; }
        if (fadeT > 0) fadeT--;
        menuArt.update(state==State.MENU,menuIndex);
        updateMenuControls();
        updateLabels();
        repaint();
    }

    void updateIntro(){
        introFrame++;
        if (introFrame==2) SoundFX.play(SoundFX.swoosh);
        if (introFrame==130){ SoundFX.play(SoundFX.boom); flashAlpha=255; }
        if (introFrame==300) SoundFX.play(SoundFX.levelUp);
        double sp = warpSpeed();
        for (int i=0;i<WC;i++){
            wD[i] += wS[i]*sp*(1+wD[i]/120.0);
            if (wD[i]>900){ wD[i]=5+rnd.nextInt(60); wA[i]=rnd.nextDouble()*Math.PI*2; }
        }
        if (introFrame>=340) goMenu();
    }
    double warpSpeed(){
        if (introFrame<140) return 0.4+0.6*introFrame/140.0;
        return Math.max(0.05, 1.0-(introFrame-140)/70.0);
    }
    void createWarp(){
        for (int i=0;i<WC;i++){
            wA[i]=rnd.nextDouble()*Math.PI*2;
            wD[i]=rnd.nextInt(600);
            wS[i]=0.6+rnd.nextDouble()*1.8;
        }
    }

    void updateLevelIntro(){
        levelIntroTimer++;
        updateBackdrop(3.0);
        double t = Math.min(1.0, levelIntroTimer/100.0);
        double ease = 1-Math.pow(1-t,3);
        if (mode==Mode.VERSUS){
            p1X = (int)(-120+270*ease);
            p1Y = GH/4 - PH/2 + (int)(Math.sin(levelIntroTimer*0.08)*8);
            p2X = (int)(-120+270*ease);
            p2Y = 3*GH/4 - PH/2 + (int)(Math.cos(levelIntroTimer*0.09)*8);
        } else {
            p1X = (int)(-120+270*ease);
            p1Y = GH/2 - 40 + (int)(Math.sin(levelIntroTimer*0.08)*10);
            if (mode!=Mode.SOLO){
                p2X = (int)(-180+270*ease);
                p2Y = GH/2 + 60 + (int)(Math.cos(levelIntroTimer*0.09)*10);
            }
        }
        if (levelIntroTimer%3==0){ addTrail(p1X,p1Y); if (mode!=Mode.SOLO) addTrail(p2X,p2Y); }
        updateParticles();
        if (levelIntroTimer>=170){
            p1X = 150;
            if (mode==Mode.VERSUS){ p1Y = GH/4 - PH/2; p2Y = 3*GH/4 - PH/2; }
            if (mode!=Mode.SOLO) p2X = 120;
            state = State.PLAYING;
            setMsg("GO! Collect stars, dodge rocks!", 120);
        }
    }

    void updateGame(){
        updatePlayer();
        updateObjects();
        spawnObjects();
        updateCombat();
        if (state != State.PLAYING) return;
        checkCollisions();
        if (state != State.PLAYING) return;
        updateTimers();
        if (inv1>0) inv1--; if (inv2>0) inv2--;
        if (frameCount%2==0){ addTrail(p1X,p1Y); if (mode!=Mode.SOLO && p2Alive) addTrail(p2X,p2Y); }
        updateParticles();

        evC++;
        if (evC>800 && level>=3){
            evC=0;
            if (rnd.nextInt(100)<55){
                flares.add(new SolarFlare(GW+50, rnd.nextInt(GH-330)+90));
                setMsg("WARNING: SOLAR FLARE!", 100);
            }
        }
        if (mode==Mode.VERSUS){
            evC2++;
            if (evC2>800 && level>=3){
                evC2=0;
                if (rnd.nextInt(100)<55){
                    flaresP2.add(new SolarFlare(GW+50, GH/2 + 30 + rnd.nextInt(Math.max(1, GH/2 - 130))));
                }
            }
        }
    }

    int scrollSpeed(){ return 5+level+(sp1?4:0); }

    void updatePlayer(){
        double g = 0.55;
        if (p1Alive){
            if (p1Up) v1Y -= tune1.thrust(0.75);
            if (p1Down) v1Y += tune1.thrust(0.75);
            v1Y += g;
            double cap1 = tune1.speedCap(9);
            v1Y = Math.max(-cap1, Math.min(cap1, v1Y));
            p1Y += (int)v1Y;
            int top = 70;
            int bot = (mode==Mode.VERSUS) ? (GH/2 - PH - 10) : (GH-100-PH);
            if (p1Y < top){ p1Y=top; v1Y=1; }
            if (p1Y > bot){ p1Y=bot; v1Y=-1; }
        }
        if (mode!=Mode.SOLO && p2Alive){
            if (p2Up) v2Y -= 0.75;
            if (p2Down) v2Y += 0.75;
            v2Y += g; v2Y = Math.max(-9, Math.min(9, v2Y));
            p2Y += (int)v2Y;
            int top = (mode==Mode.VERSUS) ? (GH/2 + 10) : 70;
            int bot = GH-100-PH;
            if (p2Y < top){ p2Y=top; v2Y=1; }
            if (p2Y > bot){ p2Y=bot; v2Y=-1; }
        }
    }

    void updateObjects(){
        int sp = scrollSpeed();
        for (SpaceObject o : allObjects(asteroids,comets,stars,crystals,powerUps,flares)) o.update(sp);
        for (Star s:stars){
            if (mg1 && p1Alive){ int dx=p1X-s.x, dy=p1Y-s.y; if (Math.abs(dx)<260&&Math.abs(dy)<260){ s.x+=dx/7; s.y+=dy/7; } }
        }
        removeOffscreen(asteroids,comets,stars,crystals,powerUps,flares);

        if (mode==Mode.VERSUS){
            for (SpaceObject o : allObjects(asteroidsP2,cometsP2,starsP2,crystalsP2,powerUpsP2,flaresP2)) o.update(sp);
            for (Star s:starsP2){
                if (mg2 && p2Alive){ int dx=p2X-s.x, dy=p2Y-s.y; if (Math.abs(dx)<260&&Math.abs(dy)<260){ s.x+=dx/7; s.y+=dy/7; } }
            }
            removeOffscreen(asteroidsP2,cometsP2,starsP2,crystalsP2,powerUpsP2,flaresP2);
        }

        for (Explosion ex:explosions) ex.life--;
        explosions.removeIf(ex->ex.life<=0);
        updateBackdrop(sp*0.35);
    }

    void spawnObjects(){
        spawnC++; starC++; puC++;
        int aDelay = level==1 ? 95 : Math.max(20, 68-level*7);

        int p1YMin = 70;
        int p1YMax = (mode==Mode.VERSUS) ? (GH/2 - 60) : (GH - 100);
        int p1Range = Math.max(1, p1YMax - p1YMin);

        if (spawnC>=aDelay){
            spawnC=0;
            asteroids.add(new Asteroid(GW+30, p1YMin + rnd.nextInt(p1Range), 30+rnd.nextInt(30)));
            if (level>=4 && rnd.nextInt(100)<40)
                asteroids.add(new Asteroid(GW+120, p1YMin + rnd.nextInt(p1Range), 28+rnd.nextInt(26)));
            if (level>=3 && rnd.nextInt(100)<10+level*5)
                comets.add(new Comet(GW+100, p1YMin + rnd.nextInt(p1Range)));
        }
        if (starC>=90){
            starC=0;
            int count = 3+rnd.nextInt(3);
            int sMin = (mode==Mode.VERSUS) ? (GH/4 - 30) : 130;
            int sMax = (mode==Mode.VERSUS) ? (GH/2 - 80) : (GH - 170);
            int by = sMin + rnd.nextInt(Math.max(1, sMax - sMin));
            for (int i=0;i<count;i++){
                int y = by+(int)(Math.sin(i*0.9)*35);
                y = Math.max(p1YMin, Math.min(p1YMax, y));
                stars.add(new Star(GW+30+i*42, y));
            }
            if (rnd.nextInt(100)<25){
                int cy = p1YMin + rnd.nextInt(p1Range);
                crystals.add(new Crystal(GW+260, cy));
            }
        }
        if (puC>=420){
            puC=0;
            if (rnd.nextInt(100)<80){
                String[] types = {"SHIELD","MAGNET","SPEED","DOUBLE","LIFE"};
                String t = types[rnd.nextInt(types.length)];
                if (t.equals("LIFE") && lives>=3) t="SHIELD";
                powerUps.add(new PowerUp(GW+50, p1YMin + rnd.nextInt(p1Range), t));
            }
        }

        if (mode==Mode.VERSUS){
            spawnC2++; starC2++; puC2++;
            int p2YMin = GH/2 + 40;
            int p2YMax = GH - 100;
            int p2Range = Math.max(1, p2YMax - p2YMin);

            if (spawnC2>=aDelay){
                spawnC2=0;
                asteroidsP2.add(new Asteroid(GW+30, p2YMin + rnd.nextInt(p2Range), 30+rnd.nextInt(30)));
                if (level>=4 && rnd.nextInt(100)<40)
                    asteroidsP2.add(new Asteroid(GW+120, p2YMin + rnd.nextInt(p2Range), 28+rnd.nextInt(26)));
                if (level>=3 && rnd.nextInt(100)<10+level*5)
                    cometsP2.add(new Comet(GW+100, p2YMin + rnd.nextInt(p2Range)));
            }
            if (starC2>=90){
                starC2=0;
                int count = 3+rnd.nextInt(3);
                int sMin = 3*GH/4 - 30;
                int sMax = GH - 90;
                int by = sMin + rnd.nextInt(Math.max(1, sMax - sMin));
                for (int i=0;i<count;i++){
                    int y = by+(int)(Math.sin(i*0.9)*35);
                    y = Math.max(p2YMin, Math.min(p2YMax, y));
                    starsP2.add(new Star(GW+30+i*42, y));
                }
                if (rnd.nextInt(100)<25){
                    int cy = p2YMin + rnd.nextInt(p2Range);
                    crystalsP2.add(new Crystal(GW+260, cy));
                }
            }
            if (puC2>=420){
                puC2=0;
                if (rnd.nextInt(100)<80){
                    String[] types = {"SHIELD","MAGNET","SPEED","DOUBLE","LIFE"};
                    String t = types[rnd.nextInt(types.length)];
                    if (t.equals("LIFE") && lives2>=3) t="SHIELD";
                    powerUpsP2.add(new PowerUp(GW+50, p2YMin + rnd.nextInt(p2Range), t));
                }
            }
        }
    }

    // ============ COLLISIONS ============
    Rectangle p1Bounds(){ return new Rectangle(p1X+8,p1Y+4,PW-16,PH-8); }
    Rectangle p2Bounds(){ return new Rectangle(p2X+8,p2Y+4,PW-16,PH-8); }

    void checkCollisions(){
        Rectangle r1 = p1Bounds();
        Rectangle r2 = p2Bounds();

        if (p1Alive)
            collideWith(r1, 1, asteroids, comets, stars, crystals, powerUps, flares);

        if (mode==Mode.VERSUS){
            if (p2Alive)
                collideWith(r2, 2, asteroidsP2, cometsP2, starsP2, crystalsP2, powerUpsP2, flaresP2);
        } else if (mode==Mode.COOP){
            if (p2Alive)
                collideWith(r2, 2, asteroids, comets, stars, crystals, powerUps, flares);
        }

        if (state != State.PLAYING) return;

        if (mode==Mode.SOLO || mode==Mode.COOP){
            checkBossTriggers();
        } else if (mode==Mode.VERSUS){
            if (levelProgress >= levelGoal || levelProgress2 >= levelGoal) completeLevel();
        }
    }

    boolean weaponsOnline(){ return activeBoss!=null && activeBoss.state==1 && mode!=Mode.VERSUS; }

    void checkBossTriggers(){
        if (activeBoss!=null) return;
        if (bossGap>0){ bossGap--; return; }
        if (levelProgress>=levelGoal){
            if (planetBossDefeated) completeLevel();
            else startBoss(true);
        } else if (!checkpointBossDefeated && levelProgress>=levelGoal/2){
            startBoss(false);
        }
    }

    void startBoss(boolean planetBoss){
        activeBoss = new Boss(planetBoss,level);
        if (planetBoss) checkpointBossDefeated=true;
        bossBannerTimer=170;
        flashAlpha=140;
        shake=Math.max(shake,10);
        SoundFX.play(SoundFX.alarm);
        SoundFX.play(SoundFX.boom);
        setMsg(planetBoss?"WARNING: PLANET BOSS APPROACHING!":"CHECKPOINT GUARDIAN AHEAD!",160);
        alienHint=(planetBoss?"The guardian of "+PLANETS[level-1]+"! ":"A checkpoint guardian! ")
            +"Hold SPACE to fire!"+(mode==Mode.COOP?" (P2: ENTER)":"");
        alienTimer=260;
    }

    void updateCombat(){
        if (bossBannerTimer>0) bossBannerTimer--;
        if (fireCooldown1 > 0) fireCooldown1--;
        if (fireCooldown2 > 0) fireCooldown2--;
        if (activeBoss==null) return;
        activeBoss.update();
        if (weaponsOnline() && p1Firing && p1Alive && fireCooldown1<=0) shoot(1);
        if (weaponsOnline() && p2Firing && p2Alive && fireCooldown2<=0) shoot(2);
        for (EnemyShot shot:enemyShots) shot.update();
        enemyShots.removeIf(EnemyShot::off);
        for (int i=bullets.size()-1;i>=0;i--){
            // A boss defeat clears the whole shot list mid-loop, so skip any index that no longer exists.
            if (i>=bullets.size()) continue;
            Bullet bullet=bullets.get(i);
            bullet.update();
            Rectangle bounds=bullet.bounds();
            if (activeBoss!=null && activeBoss.state==1 && bounds.intersects(activeBoss.bounds())){
                bullets.remove(i);
                burst(bullet.x+14,bullet.y+3,activeBoss.color.brighter(),5,3);
                if (bullet.owner==1) addScore1(5); else addScore2(5);
                activeBoss.hit(1);
                continue;
            }
            for (EnemyShot shot:enemyShots){
                if (!shot.dead && bounds.intersects(shot.bounds())){
                    shot.dead=true;
                    bullets.remove(i);
                    break;
                }
            }
            if (i<bullets.size() && bullets.get(i)==bullet){
                for(int asteroidIndex=asteroids.size()-1;asteroidIndex>=0;asteroidIndex--){
                    Asteroid asteroid=asteroids.get(asteroidIndex);
                    if(!bounds.intersects(asteroid.bounds())) continue;
                    burst(asteroid.x+asteroid.size/2.0,asteroid.y+asteroid.size/2.0,new Color(255,190,80),12,4);
                    asteroids.remove(asteroidIndex);
                    if(bullet.owner==1) addScore1(25); else addScore2(25);
                    bullets.remove(i);
                    break;
                }
            }
            if (i<bullets.size() && bullets.get(i)==bullet && bullet.x>GW+40) bullets.remove(i);
        }
        enemyShots.removeIf(shot->shot.dead);
        checkBossCollisions();
    }

    void shoot(int who){
        int px=who==1?p1X:p2X, py=who==1?p1Y:p2Y;
        bullets.add(new Bullet(px+PW-4,py+PH/2-3,who));
        if (who==1) fireCooldown1=12; else fireCooldown2=12;
        if ((shotCount++&1)==0) SoundFX.play(SoundFX.alarm);
    }

    void checkBossCollisions(){
        for (int who=1;who<=2;who++){
            if (who==2 && mode!=Mode.COOP) break;
            if (state!=State.PLAYING) return;
            boolean alive=who==1?p1Alive:p2Alive;
            if (!alive) continue;
            Rectangle player=who==1?p1Bounds():p2Bounds();
            boolean speed=who==1?sp1:sp2;
            int inv=who==1?inv1:inv2;
            for (EnemyShot shot:enemyShots){
                if (shot.dead || !player.intersects(shot.bounds())) continue;
                shot.dead=true;
                if (speed || inv>0) continue;
                crash(who);
                break;
            }
            if (state!=State.PLAYING) return;
            inv=who==1?inv1:inv2;
            if (activeBoss!=null && activeBoss.state==1 && !speed && inv<=0
                    && player.intersects(activeBoss.bounds())) crash(who);
            if (state==State.PLAYING && activeBoss!=null && activeBoss.beamState==2
                    && !speed && inv<=0 && player.intersects(activeBoss.beamBounds())) crash(who);
        }
    }

    void collideWith(Rectangle rect, int who,
                     ArrayList<Asteroid> ast, ArrayList<Comet> com,
                     ArrayList<Star> sta, ArrayList<Crystal> cry,
                     ArrayList<PowerUp> pow, ArrayList<SolarFlare> flr){
        boolean speedBoost = (who==1)?sp1:sp2;
        int inv = (who==1)?inv1:inv2;
        boolean vulnerable = inv <= 0 && !speedBoost;

        for (int i=ast.size()-1;i>=0;i--){
            Asteroid a = ast.get(i);
            if (rect.intersects(a.bounds())){
                if (speedBoost){ smash(a.x+a.size/2,a.y+a.size/2); ast.remove(i); }
                else if (vulnerable){ crash(who); return; }
            }
        }
        for (int i=com.size()-1;i>=0;i--){
            Comet c = com.get(i);
            if (rect.intersects(c.bounds())){
                if (speedBoost){ smash(c.x+12,c.y+12); com.remove(i); }
                else if (vulnerable){ crash(who); return; }
            }
        }
        if (vulnerable){
            for (SolarFlare f:flr) if (rect.intersects(f.bounds())){ crash(who); return; }
        }

        for (int i=sta.size()-1;i>=0;i--){
            Star s = sta.get(i);
            if (rect.intersects(s.bounds())){
                burst(s.x+12,s.y+12,Color.YELLOW,8,3);
                sta.remove(i);
                if (mode==Mode.VERSUS){
                    if (who==1){ addScore1(50); levelProgress++; }
                    else       { addScore2(50); levelProgress2++; }
                } else {
                    starsCollected++;
                    // Solo: only P1 progresses. Co-op: any player progresses the shared goal.
                    if (mode==Mode.SOLO){
                        if (who==1) levelProgress++;
                    } else if (mode==Mode.COOP){
                        levelProgress++;
                    }
                    if (who==1) addScore1(50); else addScore2(50);
                }
                boolean earnsCoins = mode != Mode.VERSUS || who == 1;
                if (earnsCoins) awardCoins(COINS_PER_STAR);
                setMsg(earnsCoins ? "+50 STAR / +250 COINS" : "+50 STAR!", 30);
                SoundFX.play(SoundFX.collect);
            }
        }
        for (int i=cry.size()-1;i>=0;i--){
            Crystal c = cry.get(i);
            if (rect.intersects(c.bounds())){
                burst(c.x+11,c.y+16,new Color(80,230,255),14,4);
                cry.remove(i);
                if (mode==Mode.VERSUS){
                    if (who==1){ addScore1(150); levelProgress+=3; }
                    else       { addScore2(150); levelProgress2+=3; }
                } else {
                    crystalsCollected++;
                    if (mode==Mode.SOLO){
                        if (who==1) levelProgress+=3;
                    } else if (mode==Mode.COOP){
                        levelProgress+=3;
                    }
                    if (who==1) addScore1(150); else addScore2(150);
                }
                boolean earnsCoins = mode != Mode.VERSUS || who == 1;
                if (earnsCoins) {
                    awardCoins(COINS_PER_CRYSTAL);
                    setMsg("+150 POINTS / +1,000 COINS", 45);
                }
                SoundFX.play(SoundFX.crystal);
            }
        }
        for (int i=pow.size()-1;i>=0;i--){
            PowerUp p = pow.get(i);
            if (rect.intersects(p.bounds())){
                burst(p.x+19,p.y+19,powerColor(p.type),16,4);
                pow.remove(i); activatePowerUp(who,p.type);
            }
        }
    }

    void smash(int x,int y){
        burst(x,y,new Color(255,190,80),14,5);
        addScore1(25); SoundFX.play(SoundFX.collect);
        shake = Math.max(shake,5);
    }

    void crash(int who){
        if (state != State.PLAYING) return;
        int px = (who==1)?p1X:p2X;
        int py = (who==1)?p1Y:p2Y;
        explosions.add(new Explosion(px+PW/2, py+PH/2));
        burst(px+36, py+21, new Color(255,160,40), 40, 7);
        burst(px+36, py+21, Color.WHITE, 15, 5);
        shake = 18; SoundFX.play(SoundFX.crash);

        boolean shield = (who==1)?sh1:sh2;
        if (shield){
            if (who==1){ sh1=false; sh1T=0; inv1=90; } else { sh2=false; sh2T=0; inv2=90; }
            setMsg("SHIELD SAVED "+(who==1?p1Name:p2Name)+"!", 100);
            clearHazards(who, 250);
            return;
        }

        if (who==1) lives--; else lives2--;
        clearHazards(who, 250);

        int remaining = (who==1)?lives:lives2;

        if (mode == Mode.VERSUS){
            if (remaining <= 0){
                if (who==1){ p1Alive=false; setMsg(p1Name+" ELIMINATED!", 150); }
                else       { p2Alive=false; setMsg(p2Name+" ELIMINATED!", 150); }
                SoundFX.play(SoundFX.gameOver);

                boolean p1Out = !p1Alive;
                boolean p2Out = !p2Alive;
                if (p1Out && p2Out) endGame("BOTH PLAYERS ELIMINATED!");
                else if (p1Out)     endGame(p2Name + " WINS!  " + p1Name + " was eliminated.");
                else if (p2Out)     endGame(p1Name + " WINS!  " + p2Name + " was eliminated.");
                return;
            }
            if (who==1) inv1=tune1.hitInvulnerability(120); else inv2=tune2.hitInvulnerability(120);
            setMsg((who==1?p1Name:p2Name)+": "+remaining+" HEART"+(remaining==1?"":"S")+" LEFT!", 100);
            return;
        }

        if (remaining > 0){
            if (who==1) inv1=tune1.hitInvulnerability(120); else inv2=tune2.hitInvulnerability(120);
            setMsg((who==1?p1Name:p2Name)+": "+remaining+" HEART"+(remaining==1?"":"S")+" LEFT!", 100);
            return;
        }
        startMath(who);
    }

    void clearHazards(int who, int range){
        if (mode==Mode.VERSUS){
            if (who==1){
                asteroids.removeIf(a->a.x<p1X+range && a.x>p1X-150);
                comets.removeIf(c->c.x<p1X+range+50 && c.x>p1X-150);
                flares.removeIf(f->f.x<p1X+range+150 && f.x>p1X-150);
            } else {
                asteroidsP2.removeIf(a->a.x<p2X+range && a.x>p2X-150);
                cometsP2.removeIf(c->c.x<p2X+range+50 && c.x>p2X-150);
                flaresP2.removeIf(f->f.x<p2X+range+150 && f.x>p2X-150);
            }
        } else {
            enemyShots.removeIf(e -> e.x < (who==1?p1X:p2X) + range);
            asteroids.removeIf(a->a.x<p1X+range && a.x>p1X-150);
            comets.removeIf(c->c.x<p1X+range+50 && c.x>p1X-150);
            flares.removeIf(f->f.x<p1X+range+150 && f.x>p1X-150);
        }
    }

    // ============ MATH (Solo / Co-op only) ============
    void startMath(int who){
        if (mode == Mode.VERSUS){
            if (who==1){ p1Alive=false; setMsg(p1Name+" ELIMINATED!", 150); }
            else       { p2Alive=false; setMsg(p2Name+" ELIMINATED!", 150); }
            boolean p1Out = !p1Alive, p2Out = !p2Alive;
            if (p1Out && p2Out) endGame("BOTH PLAYERS ELIMINATED!");
            else if (p1Out)     endGame(p2Name + " WINS!");
            else if (p2Out)     endGame(p1Name + " WINS!");
            return;
        }

        state = State.REVIVE;
        revivingPlayer = who;
        SoundFX.stopMusic(); SoundFX.play(SoundFX.alarm);
        mathTier = Math.min(7, level + reviveCount/2);
        genMath();
        reviveTotalMs = 5000;
        reviveEndTime = System.currentTimeMillis() + reviveTotalMs;
        lastTickSecond = -1;
        showRevive();
    }

    int r(int lo,int hi){ return lo+rnd.nextInt(hi-lo+1); }

    void genMath(){
        int a,b,c;
        switch (mathTier){
            case 1: a=r(1,9); b=r(1,9); mathQuestion=a+" + "+b; correctAnswer=a+b; break;
            case 2:
                if (rnd.nextBoolean()){ a=r(10,30); b=r(3,19); mathQuestion=a+" + "+b; correctAnswer=a+b; }
                else { a=r(12,30); b=r(2,11); mathQuestion=a+" - "+b; correctAnswer=a-b; }
                break;
            case 3:
                if (rnd.nextBoolean()){ a=r(2,6); b=r(2,6); mathQuestion=a+" \u00D7 "+b; correctAnswer=a*b; }
                else { a=r(25,70); b=r(6,24); mathQuestion=a+" - "+b; correctAnswer=a-b; }
                break;
            case 4:
                if (rnd.nextBoolean()){ a=r(3,9); b=r(3,9); mathQuestion=a+" \u00D7 "+b; correctAnswer=a*b; }
                else { b=r(2,9); c=r(2,9); mathQuestion=(b*c)+" \u00F7 "+b; correctAnswer=c; }
                break;
            case 5:
                int p = rnd.nextInt(3);
                if (p==0){ a=r(25,90); b=r(15,60); mathQuestion=a+" + "+b; correctAnswer=a+b; }
                else if (p==1){ a=r(6,12); b=r(6,12); mathQuestion=a+" \u00D7 "+b; correctAnswer=a*b; }
                else { b=r(3,12); c=r(4,12); mathQuestion=(b*c)+" \u00F7 "+b; correctAnswer=c; }
                break;
            case 6:
                if (rnd.nextBoolean()){ a=r(2,20); b=r(2,9); c=r(2,9); mathQuestion=a+" + "+b+" \u00D7 "+c; correctAnswer=a+b*c; }
                else { a=r(40,90); b=r(2,6); c=r(2,6); mathQuestion=a+" - "+b+" \u00D7 "+c; correctAnswer=a-b*c; }
                break;
            default:
                int q = rnd.nextInt(3);
                if (q==0){ a=r(3,15); b=r(3,15); c=r(2,9); mathQuestion="("+a+" + "+b+") \u00D7 "+c; correctAnswer=(a+b)*c; }
                else if (q==1){ a=r(12,25); b=r(3,9); c=r(5,30); mathQuestion=a+" \u00D7 "+b+" - "+c; correctAnswer=a*b-c; }
                else { a=r(12,19); b=r(3,9); mathQuestion=a+" \u00D7 "+b; correctAnswer=a*b; }
                break;
        }
        createChoices();
    }

    void createChoices(){
        HashSet<Integer> used = new HashSet<>();
        used.add(correctAnswer);
        answerChoices[0] = correctAnswer;
        int spread = Math.max(5, correctAnswer/4);
        for (int i=1;i<4;i++){
            int wrong; int guard=0;
            do {
                int off = r(1,spread)*(rnd.nextBoolean()?1:-1);
                wrong = correctAnswer+off;
                guard++;
                if (guard>50) wrong = correctAnswer+10+i+guard;
            } while (wrong<0 || used.contains(wrong));
            used.add(wrong); answerChoices[i] = wrong;
        }
        for (int i=0;i<4;i++){
            int j = rnd.nextInt(4);
            int t = answerChoices[i]; answerChoices[i]=answerChoices[j]; answerChoices[j]=t;
        }
    }

    public boolean chooseAnswer(int ans){
        if (state != State.REVIVE) return false;
        if (ans == correctAnswer){
            revivePlayer();
            return true;
        } else {
            SoundFX.play(SoundFX.wrong);
            if (mode==Mode.SOLO || (revivingPlayer==1 && lives2<1) || (revivingPlayer==2 && lives<1)){
                endGame("WRONG! Answer was "+correctAnswer);
            } else {
                if (revivingPlayer==1){ p1Alive=false; lives=0; }
                else { p2Alive=false; lives2=0; }
                hideRevive();
                state = State.PLAYING;
                setMsg((revivingPlayer==1?p1Name:p2Name)+" eliminated!", 120);
                SoundFX.playMusic("game");
            }
            return false;
        }
    }

    void updateReviveTimer(){
        long remaining = reviveEndTime - System.currentTimeMillis();
        if (remaining<=0){
            SoundFX.play(SoundFX.wrong);
            if (mode==Mode.SOLO || (revivingPlayer==1 && lives2<1) || (revivingPlayer==2 && lives<1)){
                endGame("TIME'S UP! Answer was "+correctAnswer);
            } else {
                if (revivingPlayer==1){ p1Alive=false; lives=0; }
                else { p2Alive=false; lives2=0; }
                hideRevive();
                state = State.PLAYING;
                setMsg((revivingPlayer==1?p1Name:p2Name)+" eliminated!", 120);
                SoundFX.playMusic("game");
            }
            return;
        }
        int sec = (int)Math.ceil(remaining/1000.0);
        if (sec != lastTickSecond){
            lastTickSecond = sec;
            if (sec<=3) SoundFX.play(SoundFX.tick);
        }
        updateReviveDisplay(remaining);
    }

    void revivePlayer(){
        reviveCount++; mathCombo++; bestCombo = Math.max(bestCombo, mathCombo);
        int bonus = mathTier*100 + mathCombo*50;
        if (revivingPlayer==1) addScore1(bonus); else addScore2(bonus);

        if (revivingPlayer==1){ lives=1; inv1=180; p1Y=GH/2; v1Y=0; p1Alive=true; }
        else { lives2=1; inv2=180; p2Y=GH/2+80; v2Y=0; p2Alive=true; }
        clearHazards(revivingPlayer, 600);
        state = State.PLAYING;
        hideRevive();
        setMsg("REVIVED! COMBO x"+mathCombo+" +"+bonus, 150);
        SoundFX.play(SoundFX.revive);
        SoundFX.playMusic("game");
        requestFocusInWindow();
    }

    void endGame(String reason){
        state = State.GAME_OVER;
        gameOverReason = reason;
        if (score > highScore) highScore = score;
        save(); hideRevive(); SoundFX.stopMusic();
        SoundFX.play(SoundFX.gameOver);
        shake = 12; requestFocusInWindow();
    }

    // ============ POWER-UPS ============
    void activatePowerUp(int who, String type){
        SoundFX.play(SoundFX.powerup);
        switch (type){
            case "SHIELD": if (who==1){ sh1=true; sh1T=sh1Max=tune1.shieldFrames(600); } else { sh2=true; sh2T=600; } setMsg("SHIELD!", 70); break;
            case "MAGNET": if (who==1){ mg1=true; mg1T=600; } else { mg2=true; mg2T=600; } setMsg("MAGNET!", 70); break;
            case "SPEED":  if (who==1){ sp1=true; sp1T=360; } else { sp2=true; sp2T=360; } setMsg("HYPER SPEED!", 80); break;
            case "DOUBLE": if (who==1){ db1=true; db1T=600; } else { db2=true; db2T=600; } setMsg("2X SCORE!", 70); break;
            case "LIFE":
                if (who==1){ if (lives<3) lives++; } else { if (lives2<3) lives2++; }
                setMsg("+1 HEART!", 70); break;
        }
    }

    void updateTimers(){
        if (sh1T>0) sh1T--; else sh1=false;
        if (mg1T>0) mg1T--; else mg1=false;
        if (sp1T>0) sp1T--; else sp1=false;
        if (db1T>0) db1T--; else db1=false;
        if (sh2T>0) sh2T--; else sh2=false;
        if (mg2T>0) mg2T--; else mg2=false;
        if (sp2T>0) sp2T--; else sp2=false;
        if (db2T>0) db2T--; else db2=false;
    }

    void awardCoins(int amount) {
        if (account != null) account.addCoins(amount);
    }

    void addScore1(int a){ if (db1) a*=2; score+=a; if (score>highScore) highScore=score; }
    void addScore2(int a){ if (db2) a*=2; score2+=a; }

    Color powerColor(String t){
        switch (t){
            case "SHIELD": return new Color(60,200,255);
            case "MAGNET": return new Color(220,80,255);
            case "SPEED": return new Color(255,140,40);
            case "DOUBLE": return new Color(255,215,0);
            default: return new Color(255,70,100);
        }
    }

    // ============ BACKGROUND ============
    void createBg(){
        bgStars.clear();
        for (int i=0;i<150;i++){
            int layer = rnd.nextInt(3);
            bgStars.add(new BgStar(rnd.nextInt(GW), rnd.nextInt(GH), layer+1, 0.3+layer*0.35, 0.3+rnd.nextDouble()*0.7));
        }
        nebulas.clear();
        for (int i=0;i<3;i++)
            nebulas.add(new Nebula(rnd.nextInt(GW), rnd.nextInt(GH-200)+50, 160+rnd.nextInt(140)));
    }

    void createPlanets(){
        planets.clear();
        planets.add(new Planet3D(520, 110, 80, PLANETS[level-1], 0.7));
        planets.add(new Planet3D(1000, 440, 100, PLANETS[Math.min(level,MAX_LEVEL-1)], 1.3));
    }

    void spawnPlanet(){
        int sz = 60+rnd.nextInt(60);
        planets.add(new Planet3D(GW+sz, 90+rnd.nextInt(GH-300), sz, PLANETS[level-1], 0.4+rnd.nextDouble()*1.2));
    }

    void updateBackdrop(double sp){
        for (BgStar s:bgStars){
            s.x -= sp*s.layer;
            if (s.x<0){ s.x=GW; s.y=rnd.nextInt(GH); }
        }
        for (Nebula n:nebulas){
            n.x -= sp*0.25;
            if (n.x+n.r<0){ n.x=GW+n.r; n.y=rnd.nextInt(GH-200)+50; }
        }
        for (Planet3D p:planets) p.x -= Math.max(0.4, sp*0.45);
        planets.removeIf(p->p.x<-p.size-50);
        if (planets.size()<2 && rnd.nextInt(100)==0) spawnPlanet();
    }

    void burst(double x,double y,Color c,int n,double sp){
        for (int i=0;i<n && particles.size()<700;i++){
            double a = rnd.nextDouble()*Math.PI*2;
            double s = rnd.nextDouble()*sp+0.5;
            particles.add(new Particle(x,y,Math.cos(a)*s,Math.sin(a)*s,0,18+rnd.nextInt(24),c,2+rnd.nextInt(4)));
        }
    }

    void addTrail(int px,int py){
        if (particles.size()>700) return;
        particles.add(new Particle(px-4, py+24+rnd.nextInt(6),
            -2-rnd.nextDouble()*2, rnd.nextDouble()*2-1, 0, 14,
            rnd.nextBoolean()?new Color(255,170,40):new Color(255,230,120), 4));
    }

    void spawnConfetti(){
        Color[] cols = {Color.YELLOW,Color.CYAN,Color.MAGENTA,Color.ORANGE,Color.GREEN,Color.WHITE};
        for (int i=0;i<2 && particles.size()<700;i++)
            particles.add(new Particle(rnd.nextInt(GW),-10,rnd.nextDouble()*2-1,1+rnd.nextDouble()*2,0.04,200,cols[rnd.nextInt(cols.length)],6));
    }

    void updateParticles(){
        for (Particle p:particles) p.update();
        particles.removeIf(p->p.life<=0);
    }

    // ============ LABELS ============
    void updateLabels(){
        setLbl(scoreLabel, p1Name+": "+score);
        if (mode==Mode.COOP) setLbl(score2Label, p2Name+": "+score2);
        else setLbl(score2Label, "");
        setLbl(bestLabel, "Best: "+highScore);
        setLbl(zoneLabel, "Level "+level+": "+PLANETS[level-1]);
        setLbl(modeLabel, "Mode: "+mode);
        setLbl(statusLabel, statusText());
    }
    void setLbl(JLabel l,String t){ if (!t.equals(l.getText())) l.setText(t); }
    String statusText(){
        switch (state){
            case INTRO: return "LOADING...";
            case AUTH: return "LOGIN";
            case ACCOUNT: return "MY ACCOUNT";
            case ACCOUNT_FORM: return "ACCOUNT";
            case MENU: return "MENU";
            case MODE_SELECT: return "CHOOSE MODE";
            case SOLO_LEVELS: return "SOLO MODE";
            case STORY_COLLECTION: return "STORY COLLECTION";
            case PROFILE: return "CUSTOMIZE";
            case HOWTO: return "HOW TO PLAY";
            case GARAGE: return "GARAGE";
            case LEVELS: return "SELECT PLANET";
            case LEVEL_INTRO: return "GET READY";
            case PLAYING: return "FLY!";
            case PAUSED: return "PAUSED";
            case REVIVE: return "REVIVE!";
            case LEVEL_COMPLETE: return "LEVEL CLEAR";
            case GAME_OVER: return "GAME OVER";
            default: return "VICTORY!";
        }
    }
    void setMsg(String t,int f){ message=t; messageTimer=f; }

    // ============ REVIVE PANEL ============
    public JPanel createRevivePanel(){
        revivePanel = new JPanel(new BorderLayout(10,10));
        revivePanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(0,220,255),3),
            BorderFactory.createEmptyBorder(20,50,20,50)));
        revivePanel.setBackground(new Color(10,10,35));

        JPanel north = new JPanel();
        north.setOpaque(false);
        north.setLayout(new BoxLayout(north, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("MATH REVIVE CHALLENGE!");
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        title.setForeground(new Color(255,90,90));
        title.setFont(new Font("Arial",Font.BOLD,26));

        reviveWhoLabel = new JLabel(" ");
        reviveWhoLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        reviveWhoLabel.setForeground(Color.WHITE);
        reviveWhoLabel.setFont(new Font("Arial",Font.BOLD,18));

        reviveTierLabel = new JLabel("DIFFICULTY: EASY");
        reviveTierLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        reviveTierLabel.setFont(new Font("Arial",Font.BOLD,16));

        north.add(title);
        north.add(Box.createRigidArea(new Dimension(0,4)));
        north.add(reviveWhoLabel);
        north.add(Box.createRigidArea(new Dimension(0,4)));
        north.add(reviveTierLabel);

        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        reviveQuestionLabel = new JLabel("?", SwingConstants.CENTER);
        reviveQuestionLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        reviveQuestionLabel.setForeground(Color.YELLOW);
        reviveQuestionLabel.setFont(new Font("Arial",Font.BOLD,48));

        reviveBar = new JProgressBar(0,1000);
        reviveBar.setValue(1000);
        reviveBar.setBorderPainted(false);
        reviveBar.setBackground(new Color(40,40,70));
        reviveBar.setForeground(Color.GREEN);
        reviveBar.setMaximumSize(new Dimension(520,16));
        reviveBar.setPreferredSize(new Dimension(520,16));
        reviveBar.setAlignmentX(Component.CENTER_ALIGNMENT);

        reviveTimerLabel = new JLabel("TIME: 5", SwingConstants.CENTER);
        reviveTimerLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        reviveTimerLabel.setForeground(Color.WHITE);
        reviveTimerLabel.setFont(new Font("Arial",Font.BOLD,22));

        center.add(Box.createVerticalGlue());
        center.add(reviveQuestionLabel);
        center.add(Box.createRigidArea(new Dimension(0,10)));
        center.add(reviveBar);
        center.add(Box.createRigidArea(new Dimension(0,6)));
        center.add(reviveTimerLabel);
        center.add(Box.createRigidArea(new Dimension(0,16)));

        JPanel choices = new JPanel(new GridLayout(2,2,15,15));
        choices.setOpaque(false);
        for (int i=0;i<4;i++){
            final int idx = i;
            answerButtons[i] = new JButton("Answer");
            answerButtons[i].setFont(new Font("Arial",Font.BOLD,24));
            answerButtons[i].setFocusable(false);
            answerButtons[i].setBackground(new Color(30,45,110));
            answerButtons[i].setForeground(Color.WHITE);
            answerButtons[i].setBorder(BorderFactory.createLineBorder(new Color(90,140,255),2));
            answerButtons[i].addActionListener(e->chooseAnswer(answerChoices[idx]));
            choices.add(answerButtons[i]);
        }
        center.add(choices);
        center.add(Box.createVerticalGlue());

        JLabel instr = new JLabel("Click an answer or press 1/2/3/4 before time runs out!", SwingConstants.CENTER);
        instr.setForeground(Color.LIGHT_GRAY);
        instr.setFont(new Font("Arial",Font.PLAIN,14));

        revivePanel.add(north, BorderLayout.NORTH);
        revivePanel.add(center, BorderLayout.CENTER);
        revivePanel.add(instr, BorderLayout.SOUTH);
        return revivePanel;
    }

    void showRevive(){
        if (revivePanel==null) return;
        Color tc; String tn;
        if (mathTier<=2){ tn="EASY"; tc=new Color(90,255,120); }
        else if (mathTier<=4){ tn="MEDIUM"; tc=Color.YELLOW; }
        else if (mathTier<=6){ tn="HARD"; tc=new Color(255,150,50); }
        else { tn="EXPERT"; tc=new Color(255,70,70); }
        reviveTierLabel.setText("DIFFICULTY: "+tn+"   (Question #"+(reviveCount+1)+")");
        reviveTierLabel.setForeground(tc);
        reviveWhoLabel.setText((revivingPlayer==1?p1Name:p2Name)+" needs your help!");
        reviveQuestionLabel.setText(mathQuestion+" = ?");
        for (int i=0;i<4;i++) answerButtons[i].setText("["+(i+1)+"]  "+answerChoices[i]);
        updateReviveDisplay(reviveTotalMs);
        revivePanel.setBounds(150, 70, 800, 500);
        revivePanel.setVisible(true);
    }

    void hideRevive(){ if (revivePanel!=null) revivePanel.setVisible(false); }

    void updateReviveDisplay(long rem){
        if (revivePanel==null) return;
        double ratio = Math.max(0,Math.min(1.0, rem/(double)reviveTotalMs));
        reviveBar.setValue((int)(ratio*1000));
        reviveBar.setForeground(ratio>0.5?new Color(60,220,100):ratio>0.25?new Color(255,200,40):new Color(255,60,60));
        int s = (int)Math.ceil(Math.max(0,rem)/1000.0);
        reviveTimerLabel.setText("TIME: "+s);
        reviveTimerLabel.setForeground(s<=3?new Color(255,90,90):Color.WHITE);
    }

    // ============================================================
    // PAINT
    // ============================================================
    @Override protected void paintComponent(Graphics g){
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D)g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        if (state==State.INTRO){ drawIntro(g2); g2.dispose(); return; }

        AffineTransform orig = g2.getTransform();
        if (shake>0) g2.translate(rnd.nextInt(shake+1)-shake/2, rnd.nextInt(shake+1)-shake/2);

        boolean inGame = state==State.LEVEL_INTRO||state==State.PLAYING||state==State.PAUSED
                      ||state==State.REVIVE||state==State.LEVEL_COMPLETE||state==State.GAME_OVER;

        if (mode==Mode.VERSUS && inGame){
            drawVersusSplit(g2);
        } else {
            drawSpace(g2);
            drawSun(g2);
            if (!menuScene()) for (Planet3D p:planets) p.draw(g2);
            if (state==State.MENU || state==State.AUTH) menuArt.drawScenery(g2);
            if (inGame){
                drawObjects3D(g2);
                drawBossLayer(g2);
                if (state!=State.GAME_OVER && state!=State.LEVEL_COMPLETE){
                    if (p1Alive) drawPlayer(g2, p1X, p1Y, 1);
                    if (mode==Mode.COOP && p2Alive) drawPlayer(g2, p2X, p2Y, 2);
                    drawAlien(g2);
                }
            }
            for (Particle p:particles) p.draw(g2);
        }

        g2.setTransform(orig);

        if (state==State.LEVEL_INTRO||state==State.PLAYING||state==State.PAUSED||state==State.REVIVE){
            if (mode==Mode.VERSUS) drawVersusHUD(g2);
            else drawHUD(g2);
        }

        switch (state){
            case AUTH: drawAuth(g2); break;
            case ACCOUNT: drawAccount(g2); break;
            case ACCOUNT_FORM: drawAccountForm(g2); break;
            case MENU: drawMenu(g2); break;
            case MODE_SELECT: drawModeSelect(g2); break;
            case SOLO_LEVELS: drawSoloLevels(g2); break;
            case STORY_COLLECTION: break;
            case PROFILE: drawProfile(g2); break;
            case HOWTO: drawHowTo(g2); break;
            case GARAGE: break;
            case LEVELS: drawLevelSelect(g2); break;
            case LEVEL_INTRO: drawLevelBanner(g2); break;
            case PAUSED: drawPause(g2); break;
            case REVIVE:
                g2.setColor(new Color(120,0,0,110));
                g2.fillRect(0,0,GW,GH); break;
            case LEVEL_COMPLETE: drawLevelComplete(g2); break;
            case GAME_OVER: drawGameOver(g2); break;
            case VICTORY: drawVictory(g2); break;
            default: break;
        }
        if (flashAlpha>0){
            g2.setColor(new Color(255,255,255,Math.min(255,flashAlpha)));
            g2.fillRect(0,0,GW,GH);
        }
        if (fadeT>0 && menuScene()){
            g2.setColor(new Color(0,0,10,Math.min(255,fadeT*9)));
            g2.fillRect(0,0,GW,GH);
        }
        g2.dispose();
    }

    void drawVersusSplit(Graphics2D g2){
        int half = GH/2;
        Shape old = g2.getClip();
        AffineTransform oldTx = g2.getTransform();
        int th = Math.max(0, Math.min(MAX_LEVEL-1, level-1));

        // TOP HALF
        g2.setClip(0, 0, GW, half);
        drawSpaceLocal(g2, th, 0, half);
        drawSunLocal(g2, th, 0);
        g2.translate(0, -half/2);
        for (Planet3D p:planets) p.draw(g2);
        g2.translate(0, half/2);
        drawObjects3D(g2);
        if (state!=State.GAME_OVER && state!=State.LEVEL_COMPLETE && p1Alive)
            drawPlayer(g2, p1X, p1Y, 1);
        for (Particle p:particles) p.draw(g2);
        g2.setClip(old);

        // BOTTOM HALF
        g2.setClip(0, half, GW, half);
        g2.translate(0, half);
        drawSpaceLocal(g2, th, 0, half);
        drawSunLocal(g2, th, 0);
        g2.translate(0, -half/2);
        for (Planet3D p:planets) p.draw(g2);
        g2.translate(0, half/2);
        g2.translate(0, -half);
        drawObjects3DP2(g2);
        if (state!=State.GAME_OVER && state!=State.LEVEL_COMPLETE && p2Alive)
            drawPlayer(g2, p2X, p2Y, 2);
        for (Particle p:particles) p.draw(g2);
        g2.setClip(old);
        g2.setTransform(oldTx);

        // Divider
        g2.setColor(new Color(0,220,255));
        g2.setStroke(new BasicStroke(4));
        g2.drawLine(0, half, GW, half);
        g2.setStroke(new BasicStroke(1));

        g2.setFont(new Font("Arial",Font.BOLD,16));
        g2.setColor(new Color(255,255,255,230));
        g2.drawString("W / S", GW-90, 26);
        g2.drawString("UP / DOWN", GW-120, half + 26);

        if (!p1Alive){
            g2.setColor(new Color(180,0,0,120));
            g2.fillRect(0,0,GW,half);
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("Arial",Font.BOLD,80));
            int tw = g2.getFontMetrics().stringWidth("ELIMINATED");
            g2.drawString("ELIMINATED",(GW-tw)/2, half/2 + 28);
            g2.setFont(new Font("Arial",Font.BOLD,22));
            int tw2 = g2.getFontMetrics().stringWidth(p1Name);
            g2.drawString(p1Name,(GW-tw2)/2, half/2 - 30);
        }
        if (!p2Alive){
            g2.setColor(new Color(180,0,0,120));
            g2.fillRect(0,half,GW,half);
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("Arial",Font.BOLD,80));
            int tw = g2.getFontMetrics().stringWidth("ELIMINATED");
            g2.drawString("ELIMINATED",(GW-tw)/2, half + half/2 + 28);
            g2.setFont(new Font("Arial",Font.BOLD,22));
            int tw2 = g2.getFontMetrics().stringWidth(p2Name);
            g2.drawString(p2Name,(GW-tw2)/2, half + half/2 - 30);
        }
    }

    void drawSpaceLocal(Graphics2D g2, int theme, int yLocal, int h){
        g2.setPaint(new GradientPaint(0, yLocal, SKY_TOP[theme], 0, yLocal + h, SKY_BOT[theme]));
        g2.fillRect(0, yLocal, GW, h);

        for (Nebula n:nebulas){
            Color c = SKY_TOP[theme].brighter();
            double ny = yLocal + (((n.y % h) + h) % h);
            g2.setPaint(new RadialGradientPaint((float)n.x, (float)ny, n.r, new float[]{0f,1f},
                new Color[]{new Color(c.getRed(),c.getGreen(),c.getBlue(),50),
                            new Color(c.getRed(),c.getGreen(),c.getBlue(),0)}));
            g2.fillRect((int)(n.x-n.r),(int)(ny-n.r), n.r*2, n.r*2);
        }

        for (BgStar s:bgStars){
            int a = 90 + s.size*55;
            if (s.size==1 && ((frameCount + s.y) / 25) % 3 == 0) a = 60;
            int sy = yLocal + (((s.y % h) + h) % h);
            g2.setColor(new Color(255,255,255,Math.min(255,a)));
            g2.fillOval((int)s.x, sy, s.size, s.size);
        }
    }

    void drawSunLocal(Graphics2D g2, int theme, int yLocal){
        if (theme >= 4) return;
        g2.setPaint(new RadialGradientPaint(1050, yLocal - 180, 260, new float[]{0f,0.35f,1f},
            new Color[]{new Color(255,240,140,255), new Color(255,170,30,200), new Color(255,120,0,0)}));
        g2.fillOval(790, yLocal - 440, 520, 520);
    }

    void drawObjects3D(Graphics2D g2){
        java.util.List<Drawable> list = new java.util.ArrayList<>();
        for (SpaceObject o : allObjects(asteroids,comets,stars,crystals,powerUps,flares))
            list.add(new Drawable(o.centerX(), ()->o.draw(g2)));
        for (Explosion e:explosions) list.add(new Drawable(e.x, ()->e.draw(g2)));
        list.sort((a,b) -> Double.compare(b.depth, a.depth));
        for (Drawable d:list) d.paint.run();
    }

    void drawObjects3DP2(Graphics2D g2){
        java.util.List<Drawable> list = new java.util.ArrayList<>();
        for (SpaceObject o : allObjects(asteroidsP2,cometsP2,starsP2,crystalsP2,powerUpsP2,flaresP2))
            list.add(new Drawable(o.centerX(), ()->o.draw(g2)));
        list.sort((a,b) -> Double.compare(b.depth, a.depth));
        for (Drawable d:list) d.paint.run();
    }

    /** Merges several typed lists into one list of the common parent type. */
    @SafeVarargs
    static java.util.List<SpaceObject> allObjects(java.util.List<? extends SpaceObject>... lists){
        java.util.List<SpaceObject> out = new java.util.ArrayList<>();
        for (java.util.List<? extends SpaceObject> l : lists) out.addAll(l);
        return out;
    }
    @SafeVarargs
    static void removeOffscreen(java.util.List<? extends SpaceObject>... lists){
        for (java.util.List<? extends SpaceObject> l : lists) l.removeIf(SpaceObject::isOffscreen);
    }

    static class Drawable {
        double depth; Runnable paint;
        Drawable(double d, Runnable r){ depth=d; paint=r; }
    }

    void drawIntro(Graphics2D g2){
        g2.setColor(Color.BLACK); g2.fillRect(0,0,GW,GH);
        int cx=GW/2, cy=GH/2-20;
        double sp = warpSpeed();
        float glow = (float)Math.min(0.5, introFrame/300.0);
        g2.setPaint(new RadialGradientPaint(cx,cy,380,new float[]{0f,1f},
            new Color[]{new Color(40,90,200,(int)(glow*255)), new Color(0,0,0,0)}));
        g2.fillRect(0,0,GW,GH);
        for (int i=0;i<WC;i++){
            double d=wD[i], a=wA[i];
            double len=wS[i]*sp*(1+d/120.0)*5+2;
            double x1=cx+Math.cos(a)*d, y1=cy+Math.sin(a)*d;
            double x2=cx+Math.cos(a)*Math.max(0,d-len), y2=cy+Math.sin(a)*Math.max(0,d-len);
            int al=(int)Math.min(255,40+d*0.7);
            g2.setColor(new Color(160,210,255,al));
            g2.setStroke(new BasicStroke((float)Math.min(3.0,0.6+d/250.0)));
            g2.draw(new Line2D.Double(x2,y2,x1,y1));
        }
        g2.setStroke(new BasicStroke(1));
        if (introFrame<90){
            float a=(float)Math.min(1.0,introFrame/30.0);
            g2.setColor(new Color(150,220,255,(int)(a*255)));
            g2.setFont(new Font("Arial",Font.BOLD,20));
            drawCentered(g2,"ENTERING HYPERSPACE...",GH-120);
        }
        if (introFrame>60){
            double t=Math.min(1.0,(introFrame-60)/80.0);
            double ease=1-Math.pow(1-t,3);
            double scale=1+4*(1-ease);
            float alpha=(float)Math.min(1.0,t*1.4);
            Composite oc=g2.getComposite();
            AffineTransform ot=g2.getTransform();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,alpha));
            g2.translate(cx,cy); g2.scale(scale,scale);
            g2.setFont(new Font("Arial",Font.BOLD,100));
            FontMetrics fm=g2.getFontMetrics();
            String title="ASTRANUM";
            int w=fm.stringWidth(title);
            g2.setColor(new Color(0,190,255,28));
            for (int dx=-6;dx<=6;dx+=3) for (int dy=-6;dy<=6;dy+=3) g2.drawString(title,-w/2+dx,30+dy);
            g2.setPaint(new GradientPaint(0,-50,Color.WHITE,0,40,new Color(0,200,255)));
            g2.drawString(title,-w/2,30);
            g2.setTransform(ot); g2.setComposite(oc);
        }
        if (introFrame>170){
            double pr=Math.min(1.0,(introFrame-170)/150.0);
            int bx=GW/2-220, by=GH-110;
            g2.setColor(new Color(255,255,255,40));
            g2.fillRoundRect(bx,by,440,16,16,16);
            g2.setPaint(new GradientPaint(bx,by,new Color(0,200,255),bx+440,by,new Color(160,90,255)));
            g2.fillRoundRect(bx,by,(int)(440*pr),16,16,16);
            g2.setColor(Color.WHITE); g2.drawRoundRect(bx,by,440,16,16,16);
            String[] msgs={"Charging jetpack...","Calibrating math core...","Loading star maps...","Ready for launch!"};
            g2.setFont(new Font("Arial",Font.PLAIN,16));
            g2.setColor(new Color(190,220,255));
            drawCentered(g2,msgs[(int)(pr*3.99)],by-12);
        }
        if (introFrame>40 && (introFrame/30)%2==0){
            g2.setColor(new Color(255,255,255,120));
            g2.setFont(new Font("Arial",Font.PLAIN,13));
            g2.drawString("Press any key to skip",GW-160,GH-14);
        }
        if (introFrame>330){
            int a=Math.min(255,(introFrame-330)*255/35);
            g2.setColor(new Color(0,0,0,a)); g2.fillRect(0,0,GW,GH);
        }
        if (flashAlpha>0){
            g2.setColor(new Color(255,255,255,Math.min(255,flashAlpha)));
            g2.fillRect(0,0,GW,GH);
        }
    }

    void drawSpace(Graphics2D g2){
        boolean ms = menuScene();
        int th = ms ? 0 : level-1;
        th = Math.max(0,Math.min(MAX_LEVEL-1,th));
        g2.setPaint(new GradientPaint(0,0,ms?new Color(3,7,36):SKY_TOP[th],
                                      0,GH,ms?new Color(9,22,84):SKY_BOT[th]));
        g2.fillRect(0,0,GW,GH);
        for (Nebula n:nebulas){
            Color c = ms?new Color(60,70,200):SKY_TOP[th].brighter();
            g2.setPaint(new RadialGradientPaint((float)n.x,(float)n.y,n.r,new float[]{0f,1f},
                new Color[]{new Color(c.getRed(),c.getGreen(),c.getBlue(),50),
                            new Color(c.getRed(),c.getGreen(),c.getBlue(),0)}));
            g2.fillRect((int)(n.x-n.r),(int)(n.y-n.r),n.r*2,n.r*2);
        }
        for (BgStar s:bgStars){
            int a=90+s.size*55;
            if (s.size==1 && ((frameCount+(int)s.y)/25)%3==0) a=60;
            g2.setColor(new Color(255,255,255,Math.min(255,a)));
            g2.fillOval((int)s.x,(int)s.y,s.size,s.size);
        }
    }

    void drawSun(Graphics2D g2){
        if (menuScene()) return;
        int th = level-1;
        if (th>=4) return;
        g2.setPaint(new RadialGradientPaint(1050,40,260,new float[]{0f,0.35f,1f},
            new Color[]{new Color(255,240,140,255),new Color(255,170,30,200),new Color(255,120,0,0)}));
        g2.fillOval(790,-220,520,520);
    }

    void drawPlayer(Graphics2D g2, int px, int py, int who){
        if (who==1 && inv1>0 && (inv1/5)%2==0 && !sp1) return;
        if (who==2 && inv2>0 && (inv2/5)%2==0 && !sp2) return;
        Color suit = (who==1)?p1Suit:p2Suit;
        Color visor = (who==1)?p1Visor:p2Visor;
        double tilt = Math.max(-0.35, Math.min(0.35, ((who==1)?v1Y:v2Y)*0.04));
        AffineTransform old = g2.getTransform();
        g2.rotate(tilt, px+PW/2.0, py+PH/2.0);
        if (who==1) SpaceshipGarage.drawShip(g2, equippedShip, px+PW/2.0, py+PH/2.0, PW/250.0, frameCount/60.0);
        else drawSpaceship(g2, px, py, true, suit, visor);
        g2.setTransform(old);

        boolean spd = (who==1)?sp1:sp2;
        boolean shd = (who==1)?sh1:sh2;
        if (spd){
            g2.setColor(new Color(255,160,40,90));
            g2.fillOval(px-20,py-12,PW+40,PH+24);
        }

        if (shd){
            g2.setColor(new Color(80,220,255,60));
            g2.fillOval(px-12,py-12,PW+24,PH+24);
            g2.setColor(new Color(120,240,255,190));
            g2.setStroke(new BasicStroke(3));
            g2.drawOval(px-12,py-12,PW+24,PH+24);
            g2.setStroke(new BasicStroke(1));
        }
    }

    void refreshEquippedShip(){
        String username = account != null ? account.getUsername() : "guest";
        boolean guest = account == null || !account.canSaveProgress();
        setEquippedShip(SpaceshipGarage.getEquippedShipId(username, guest));
        tune1 = ShipTuning.fromStats(SpaceshipGarage.getEquippedStats(username, guest));
    }

    void setEquippedShip(String shipId){
        SpaceshipGarage.ShipDef ship = SpaceshipGarage.shipById(shipId);
        if (ship == null) throw new IllegalArgumentException("Unknown equipped ship: " + shipId);
        equippedShip = ship;
    }

    void drawAstronaut(Graphics2D g2,int px,int py,boolean flame,Color suit,Color visor){
        if (flame){
            int len=14+rnd.nextInt(12);
            g2.setColor(new Color(255,120,30));
            g2.fillPolygon(new int[]{px+4,px-len,px+4},new int[]{py+17,py+25,py+33},3);
            g2.setColor(new Color(255,235,120));
            g2.fillPolygon(new int[]{px+4,px-len/2,px+4},new int[]{py+20,py+25,py+30},3);
        }
        g2.setColor(new Color(150,155,170));
        g2.fillRoundRect(px+2,py+12,20,26,8,8);
        g2.setColor(new Color(100,105,120));
        g2.fillRect(px+2,py+28,20,4);
        g2.setColor(suit);
        g2.fillRoundRect(px+16,py+14,36,26,12,12);
        g2.setColor(suit.darker());
        g2.fillRoundRect(px+20,py+26,22,6,6,6);
        g2.setColor(suit.brighter());
        g2.fillRoundRect(px+34,py+24,22,10,10,10);
        g2.setColor(Color.WHITE);
        g2.fillOval(px+34,py,34,32);
        g2.setPaint(new GradientPaint(px+42,py+6,visor,px+62,py+24,visor.darker().darker()));
        g2.fillRoundRect(px+44,py+7,22,16,14,14);
        g2.setColor(new Color(255,255,255,150));
        g2.fillOval(px+48,py+9,7,4);
    }

    void drawSpaceship(Graphics2D g2,int px,int py,boolean flame,Color hull,Color canopy){
        if (flame){
            int len=12+rnd.nextInt(10);
            g2.setColor(new Color(255,120,30));
            g2.fillPolygon(new int[]{px+8,px-len,px+12},new int[]{py+14,py+21,py+28},3);
            g2.setColor(new Color(255,235,120));
            g2.fillPolygon(new int[]{px+9,px-len/2,px+13},new int[]{py+17,py+21,py+25},3);
        }
        g2.setColor(new Color(35,45,75));
        Polygon body = new Polygon(
            new int[]{px+3,px+23,px+52,px+PW,px+52,px+23},
            new int[]{py+21,py+11,py+14,py+21,py+28,py+31},6);
        g2.setPaint(new GradientPaint(px,py+10,hull.brighter(),px,py+32,hull.darker()));
        g2.fillPolygon(body);
        g2.setColor(Color.CYAN);
        g2.setStroke(new BasicStroke(2));
        g2.drawLine(px+18,py+21,px+59,py+21);
        g2.setStroke(new BasicStroke(1));
        g2.setColor(new Color(255,255,255,190));
        g2.fillRoundRect(px+34,py+14,22,14,10,10);
        g2.setPaint(new GradientPaint(px+38,py+15,canopy,px+56,py+28,canopy.darker().darker()));
        g2.fillRoundRect(px+38,py+16,16,10,8,8);
        g2.setColor(new Color(255,255,255,170));
        g2.fillOval(px+41,py+17,5,3);
        g2.setColor(new Color(35,45,75));
        g2.fillRect(px+8,py+18,7,6);
    }

    void drawBossHealth(Graphics2D g2){
        if (activeBoss==null) return;
        int x=GW-390, y=18, w=360;
        g2.setColor(new Color(0,0,0,190));
        g2.fillRoundRect(x-14,y-14,w+28,64,14,14);
        g2.setColor(new Color(210,255,230));
        g2.setFont(new Font("Arial",Font.BOLD,14));
        String title=(activeBoss.planet ? "PLANET BOSS: " : "CHECKPOINT GUARDIAN: ")+activeBoss.name;
        g2.drawString(title,x+(w-g2.getFontMetrics().stringWidth(title))/2,y+2);
        g2.setColor(new Color(255,255,255,55));
        g2.fillRoundRect(x,y+8,w,12,8,8);
        g2.setColor(activeBoss.planet ? new Color(255,90,120) : new Color(80,240,170));
        g2.fillRoundRect(x,y+8,w*activeBoss.hp/activeBoss.maxHp,12,8,8);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,11));
        String controls="SPACE TO FIRE"+(mode==Mode.COOP?"  /  ENTER FOR P2":"");
        g2.drawString(controls,x+(w-g2.getFontMetrics().stringWidth(controls))/2,y+38);
        if (bossBannerTimer>0){
            int elapsed=170-bossBannerTimer;
            int alpha=Math.max(0,Math.min(255,Math.min(elapsed*18,bossBannerTimer*10)));
            g2.setColor(new Color(120,0,10,Math.min(185,alpha)));
            g2.fillRect(0,GH/2-55,GW,110);
            g2.setColor(new Color(255,70,70,alpha));
            g2.setFont(new Font("Arial",Font.BOLD,46));
            drawCentered(g2,"WARNING: "+activeBoss.name,GH/2+15);
        }
    }

    void drawBossLayer(Graphics2D g2){
        if (activeBoss!=null){
            activeBoss.draw(g2);
            drawBossBeam(g2,activeBoss);
        }
        for (EnemyShot shot:enemyShots) shot.draw(g2);
        for (Bullet bullet:bullets) bullet.draw(g2);
    }

    void drawBossBeam(Graphics2D g2,Boss boss){
        if (boss.beamState==0) return;
        int x2=(int)(boss.x+40), y=(int)boss.beamY;
        if (boss.beamState==1){
            g2.setColor(new Color(255,60,60,190));
            g2.setStroke(new BasicStroke(2f,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER,10f,new float[]{12f,8f},frameCount%20));
            g2.drawLine(0,y,x2,y);
            g2.setStroke(new BasicStroke(1f));
            g2.setFont(new Font("Arial",Font.BOLD,20));
            g2.setColor(Color.WHITE);
            g2.drawString("!",24,y+8);
        } else {
            int height=28;
            g2.setColor(new Color(255,60,60,130));
            g2.fillRect(0,y-height,x2,height*2);
            g2.setColor(new Color(255,245,210,210));
            g2.fillRect(0,y-4,x2,8);
        }
    }

    void drawAlien(Graphics2D g2){
        if (alienTimer<=0) return;
        int ax = GW-140, ay = 90 + (int)(Math.sin(frameCount*0.05)*8);
        g2.setColor(new Color(80,255,180,60));
        g2.fillOval(ax-14,ay-14,80,80);
        g2.setColor(new Color(120,255,180));
        g2.fillOval(ax,ay,52,52);
        g2.setColor(new Color(80,220,150));
        g2.fillOval(ax+8,ay+34,36,20);
        g2.setColor(Color.BLACK);
        int blink = (alienBlink<4)?2:10;
        g2.fillOval(ax+12,ay+18,10,blink);
        g2.fillOval(ax+30,ay+18,10,blink);
        g2.setColor(Color.WHITE);
        g2.fillOval(ax+15,ay+20,3,3);
        g2.fillOval(ax+33,ay+20,3,3);
        g2.setColor(new Color(120,255,180));
        g2.setStroke(new BasicStroke(2));
        g2.drawLine(ax+26,ay,ax+20,ay-12);
        g2.drawLine(ax+26,ay,ax+32,ay-12);
        g2.setColor(Color.YELLOW);
        g2.fillOval(ax+17,ay-16,6,6);
        g2.fillOval(ax+29,ay-16,6,6);
        g2.setStroke(new BasicStroke(1));
        g2.setFont(new Font("Arial",Font.BOLD,14));
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(alienHint);
        int bw = tw+30;
        int bx = ax+60;
        int by = ay-10;
        if (bx+bw>GW-10) bx = ax-bw-10;
        g2.setColor(new Color(0,0,0,200));
        g2.fillRoundRect(bx,by,bw,36,14,14);
        g2.setColor(new Color(120,255,180));
        g2.drawRoundRect(bx,by,bw,36,14,14);
        g2.setColor(Color.WHITE);
        g2.drawString(alienHint, bx+15, by+23);
    }

    void drawHUD(Graphics2D g2){
        drawBossHealth(g2);
        g2.setColor(new Color(0,0,0,140));
        g2.fillRoundRect(10,8,380,86,18,18);

        for (int i=0;i<3;i++) drawHeart(g2,22+i*30,16,22,i<lives);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,13));
        g2.drawString(p1Name, 22, 56);

        if (mode==Mode.COOP){
            g2.setColor(new Color(0,0,0,140));
            g2.fillRoundRect(400,8,380,86,18,18);
            for (int i=0;i<3;i++) drawHeart(g2,412+i*30,16,22,i<lives2);
            g2.setColor(new Color(255,180,120));
            g2.setFont(new Font("Arial",Font.BOLD,13));
            g2.drawString(p2Name, 412, 56);
        }

        g2.setColor(new Color(200,220,255));
        g2.setFont(new Font("Arial",Font.PLAIN,12));
        g2.drawString("Progress: "+levelProgress+" / "+levelGoal+"   Stars: "+starsCollected+"   Crystals: "+crystalsCollected, 22, 74);

        double ratio = Math.min(1.0, levelProgress/(double)levelGoal);
        int barX = 22;
        int barW = (mode==Mode.COOP)?760:360;
        int barY = 80;
        g2.setColor(new Color(255,255,255,40));
        g2.fillRoundRect(barX,barY,barW,10,8,8);
        g2.setPaint(new GradientPaint(barX,0,new Color(0,210,255),barX+barW,0,new Color(255,215,0)));
        g2.fillRoundRect(barX,barY,(int)(barW*ratio),10,8,8);

        g2.setColor(new Color(200,220,255));
        g2.setFont(new Font("Arial",Font.BOLD,13));

        int y = 110;
        if (sh1) { drawPow(g2,"P1 SHIELD",y,sh1T/(double)sh1Max,powerColor("SHIELD")); y+=26; }
        if (mg1) { drawPow(g2,"P1 MAGNET",y,mg1T/600.0,powerColor("MAGNET")); y+=26; }
        if (sp1) { drawPow(g2,"P1 SPEED",y,sp1T/360.0,powerColor("SPEED")); y+=26; }
        if (db1) { drawPow(g2,"P1 2X",y,db1T/600.0,powerColor("DOUBLE")); y+=26; }
        if (mode==Mode.COOP){
            if (sh2) { drawPow(g2,"P2 SHIELD",y,sh2T/600.0,powerColor("SHIELD")); y+=26; }
            if (mg2) { drawPow(g2,"P2 MAGNET",y,mg2T/600.0,powerColor("MAGNET")); y+=26; }
            if (sp2) { drawPow(g2,"P2 SPEED",y,sp2T/360.0,powerColor("SPEED")); y+=26; }
            if (db2) { drawPow(g2,"P2 2X",y,db2T/600.0,powerColor("DOUBLE")); }
        }

        if (messageTimer>0 && state!=State.LEVEL_INTRO){
            g2.setFont(new Font("Arial",Font.BOLD,22));
            int tw = g2.getFontMetrics().stringWidth(message);
            g2.setColor(new Color(0,0,0,160));
            g2.drawString(message,(GW-tw)/2+2,GH-68);
            g2.setColor(Color.YELLOW);
            g2.drawString(message,(GW-tw)/2,GH-70);
        }
    }

    void drawVersusHUD(Graphics2D g2){
        int half = GH/2;

        g2.setColor(new Color(0,0,0,160));
        g2.fillRoundRect(10, 8, 360, 74, 16, 16);
        for (int i=0;i<3;i++) drawHeart(g2, 22+i*28, 16, 20, i<lives);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,15));
        g2.drawString(p1Name, 22, 56);
        g2.setColor(new Color(200,220,255));
        g2.setFont(new Font("Arial",Font.PLAIN,13));
        g2.drawString("Score: "+score+"   Stars: "+levelProgress+" / "+levelGoal, 120, 56);
        double r1 = Math.min(1.0, levelProgress/(double)levelGoal);
        g2.setColor(new Color(255,255,255,40));
        g2.fillRoundRect(22, 64, 340, 8, 6, 6);
        g2.setPaint(new GradientPaint(22,0,new Color(0,210,255),362,0,new Color(255,215,0)));
        g2.fillRoundRect(22, 64, (int)(340*r1), 8, 6, 6);

        g2.setColor(new Color(0,0,0,160));
        g2.fillRoundRect(10, half+8, 360, 74, 16, 16);
        for (int i=0;i<3;i++) drawHeart(g2, 22+i*28, half+16, 20, i<lives2);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,15));
        g2.drawString(p2Name, 22, half+56);
        g2.setColor(new Color(200,220,255));
        g2.setFont(new Font("Arial",Font.PLAIN,13));
        g2.drawString("Score: "+score2+"   Stars: "+levelProgress2+" / "+levelGoal, 120, half+56);
        double r2 = Math.min(1.0, levelProgress2/(double)levelGoal);
        g2.setColor(new Color(255,255,255,40));
        g2.fillRoundRect(22, half+64, 340, 8, 6, 6);
        g2.setPaint(new GradientPaint(22,0,new Color(0,210,255),362,0,new Color(255,215,0)));
        g2.fillRoundRect(22, half+64, (int)(340*r2), 8, 6, 6);

        g2.setColor(new Color(200,220,255));
        g2.setFont(new Font("Arial",Font.BOLD,13));

        if (messageTimer>0 && state!=State.LEVEL_INTRO){
            g2.setFont(new Font("Arial",Font.BOLD,20));
            int tw = g2.getFontMetrics().stringWidth(message);
            g2.setColor(new Color(0,0,0,180));
            g2.drawString(message,(GW-tw)/2+2, half-6);
            g2.setColor(Color.YELLOW);
            g2.drawString(message,(GW-tw)/2, half-8);
        }
    }

    void drawHeart(Graphics2D g,int x,int y,int s,boolean full){
        Path2D.Double p = new Path2D.Double();
        p.moveTo(x+s/2.0,y+s);
        p.curveTo(x-s*0.3,y+s*0.45,x+s*0.2,y-s*0.25,x+s/2.0,y+s*0.3);
        p.curveTo(x+s*0.8,y-s*0.25,x+s*1.3,y+s*0.45,x+s/2.0,y+s);
        g.setColor(full?new Color(255,70,100):new Color(80,40,60));
        g.fill(p);
        g.setColor(new Color(255,255,255,full?120:40));
        g.draw(p);
    }

    void drawPow(Graphics2D g2,String t,int y,double r,Color c){
        g2.setColor(new Color(0,0,0,150));
        g2.fillRoundRect(12,y-18,180,24,12,12);
        g2.setColor(c);
        g2.fillRoundRect(16,y+1,(int)(172*Math.max(0,Math.min(1,r))),3,3,3);
        g2.setFont(new Font("Arial",Font.BOLD,13));
        g2.drawString("* "+t,22,y-2);
    }

    void drawLevelBanner(Graphics2D g2){
        int t = levelIntroTimer;
        double ox=0; float a=1f;
        if (t<30){ double e=1-Math.pow(1-t/30.0,3); ox=-(1-e)*700; a=t/30f; }
        else if (t>140){ ox=(t-140)/30.0*700; a=Math.max(0f,(170-t)/30f); }
        a=Math.max(0f,Math.min(1f,a));
        Composite oc=g2.getComposite();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,a));
        g2.setColor(new Color(0,0,0,170));
        g2.fillRect(0,205,GW,190);
        g2.setColor(new Color(0,220,255));
        g2.fillRect(0,205,GW,3); g2.fillRect(0,392,GW,3);
        g2.translate(ox,0);
        g2.setColor(new Color(120,220,255));
        g2.setFont(new Font("Arial",Font.BOLD,28));
        drawCentered(g2,"LEVEL "+level,255);
        g2.setPaint(new GradientPaint(0,270,Color.WHITE,0,330,new Color(0,200,255)));
        g2.setFont(new Font("Arial",Font.BOLD,70));
        drawCentered(g2,PLANETS[level-1],332);
        g2.setColor(Color.LIGHT_GRAY);
        g2.setFont(new Font("Arial",Font.ITALIC,20));
        drawCentered(g2,TAGS[level-1],372);
        g2.translate(-ox,0);
        g2.setComposite(oc);
    }

    // ============ MENUS ============
    void drawMenu(Graphics2D g2){ menuArt.draw(g2); }

    void drawMenuLegacy(Graphics2D g2){
        double pulse = 1+Math.sin(frameCount*0.05)*0.025;
        AffineTransform old = g2.getTransform();
        g2.translate(GW/2.0,112); g2.scale(pulse,pulse);
        g2.setFont(new Font("Arial",Font.BOLD | Font.ITALIC,76));
        String title="ASTRANUM";
        int w=g2.getFontMetrics().stringWidth(title);
        Shape titleShape = new java.awt.font.TextLayout(title,g2.getFont(),g2.getFontRenderContext())
            .getOutline(AffineTransform.getTranslateInstance(-w/2.0,0));
        g2.setColor(new Color(0,175,255,45));
        g2.setStroke(new BasicStroke(8f));
        g2.draw(titleShape);
        g2.setPaint(new GradientPaint(0,-62,Color.WHITE,0,6,new Color(35,145,255)));
        g2.fill(titleShape);
        g2.setStroke(new BasicStroke(2.5f));
        g2.setColor(new Color(80,215,255,220));
        g2.draw(titleShape);
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(new Color(255,166,63,230));
        g2.draw(new Arc2D.Double(-w/2.0-42,-61,w+84,80,195,150,Arc2D.OPEN));
        g2.setColor(new Color(20,190,255,210));
        g2.draw(new Arc2D.Double(-w/2.0-62,-53,w+124,70,20,145,Arc2D.OPEN));
        g2.setTransform(old);

        g2.setFont(new Font("Arial",Font.BOLD,13));
        g2.setColor(new Color(165,225,255));
        drawCentered(g2,"S P A C E   A D V E N T U R E",143);

        g2.translate(132, 343+Math.sin(frameCount*0.04)*12);
        g2.scale(2.15,2.15);
        drawSpaceship(g2,0,0,true,p1Suit,p1Visor);
        g2.setTransform(old);

        String[] items = {"PLAY – SOLO","CO-OP & VERSUS","MY ACCOUNT","HOW TO PLAY","LOG OUT"};
        String[] details = {
            "Single-player adventure",
            "Play together or compete",
            "Manage your account",
            "Learn the basics",
            "Sign out of this pilot"
        };
        if (account != null){
            Rectangle pilot = new Rectangle(GW-247,12,228,38);
            g2.setColor(new Color(4,13,45,220));
            g2.fillRoundRect(pilot.x,pilot.y,pilot.width,pilot.height,22,22);
            g2.setColor(new Color(70,170,255,190));
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(pilot.x,pilot.y,pilot.width,pilot.height,22,22);
            g2.setStroke(new BasicStroke(1f));
            g2.setColor(new Color(100,220,255));
            g2.fillOval(pilot.x+10,pilot.y+9,20,20);
            g2.setColor(new Color(5,25,65));
            g2.fillRoundRect(pilot.x+13,pilot.y+15,14,8,7,7);
            g2.setFont(new Font("Arial",Font.BOLD,12));
            g2.setColor(Color.WHITE);
            String who = "PILOT: "+account.getDisplayName()+" ("+account.getRankTitle()+")";
            int maxWidth = pilot.width-42;
            while (g2.getFontMetrics().stringWidth(who)>maxWidth && who.length()>12)
                who = who.substring(0,who.length()-1);
            g2.drawString(who,pilot.x+37,pilot.y+24);
        }
        for (int i=0;i<items.length;i++) drawMenuButton(g2,menuRect(i),items[i],details[i],i==menuIndex,i);

        int footerY = GH-43;
        g2.setPaint(new GradientPaint(0,footerY, new Color(0,25,75,0),0,GH,new Color(0,10,42,235)));
        g2.fillRect(0,footerY,GW,GH-footerY);
        g2.setColor(new Color(30,170,255,210));
        g2.setStroke(new BasicStroke(3f));
        g2.drawLine(18,footerY+1,GW-18,footerY+1);
        g2.setStroke(new BasicStroke(1f));
        g2.setColor(new Color(255,210,55));
        g2.setFont(new Font("Arial",Font.BOLD,14));
        String footer = "BEST SCORE: "+highScore+"     |     LEVELS UNLOCKED: "+unlockedLevel+" / "+MAX_LEVEL;
        drawCentered(g2,footer,GH-16);
        g2.setColor(new Color(90,40,220,170));
        g2.setStroke(new BasicStroke(2f));
        g2.draw(new Arc2D.Double(GW-78,GH-59,48,30,10,320,Arc2D.OPEN));
        g2.draw(new Ellipse2D.Double(GW-67,GH-57,26,26));
        g2.setStroke(new BasicStroke(1f));
    }

    void drawMenuButton(Graphics2D g2,Rectangle r,String title,String detail,boolean selected,int index){
        Color accent = index==1 ? new Color(182,95,255) : new Color(20,205,255);
        Path2D.Double shape = new Path2D.Double();
        shape.moveTo(r.x+17,r.y); shape.lineTo(r.x+r.width-17,r.y);
        shape.lineTo(r.x+r.width,r.y+r.height/2); shape.lineTo(r.x+r.width-17,r.y+r.height);
        shape.lineTo(r.x+17,r.y+r.height); shape.lineTo(r.x,r.y+r.height/2); shape.closePath();

        if (selected){
            g2.setColor(new Color(accent.getRed(),accent.getGreen(),accent.getBlue(),55));
            g2.fillRoundRect(r.x-5,r.y-4,r.width+10,r.height+8,26,26);
        }
        g2.setPaint(new GradientPaint(r.x,r.y,selected?new Color(0,96,175,245):new Color(5,18,55,225),
            r.x,r.y+r.height,selected?new Color(3,30,105,245):new Color(8,12,42,225)));
        g2.fill(shape);
        g2.setColor(new Color(255,255,255,selected?35:18));
        g2.drawLine(r.x+22,r.y+4,r.x+r.width-22,r.y+4);
        g2.setStroke(new BasicStroke(selected?2.8f:1.5f));
        g2.setColor(selected?accent:new Color(55,135,205,210));
        g2.draw(shape);
        g2.setStroke(new BasicStroke(1f));

        int iconX = r.x+36, iconY = r.y+r.height/2;
        g2.setColor(new Color(accent.getRed(),accent.getGreen(),accent.getBlue(),selected?95:50));
        g2.fillOval(iconX-17,iconY-17,34,34);
        drawMenuIcon(g2,index,iconX,iconY,Color.WHITE);

        g2.setFont(new Font("Arial",Font.BOLD,15));
        g2.setColor(Color.WHITE);
        FontMetrics titleFm = g2.getFontMetrics();
        g2.drawString(title,r.x+69+(r.width-85-titleFm.stringWidth(title))/2,
            r.y+r.height/2-1);
        g2.setFont(new Font("Arial",Font.PLAIN,10));
        g2.setColor(new Color(185,225,255));
        FontMetrics detailFm = g2.getFontMetrics();
        g2.drawString(detail,r.x+69+(r.width-85-detailFm.stringWidth(detail))/2,
            r.y+r.height/2+13);
    }

    void drawMenuIcon(Graphics2D g2,int type,int cx,int cy,Color color){
        Graphics2D icon=(Graphics2D)g2.create();
        icon.translate(cx,cy);
        icon.setColor(color);
        icon.setStroke(new BasicStroke(2.2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        switch(type){
            case 0:
            case 3:
                icon.fillOval(-6,-12,12,12);
                icon.fillRoundRect(-11,1,22,13,10,10);
                break;
            case 1:
                icon.drawOval(-10,-10,20,20);
                icon.drawOval(-3,-3,6,6);
                for(int a=0;a<8;a++){
                    double angle=a*Math.PI/4;
                    icon.drawLine((int)(11*Math.cos(angle)),(int)(11*Math.sin(angle)),
                        (int)(15*Math.cos(angle)),(int)(15*Math.sin(angle)));
                }
                break;
            case 2:
                icon.drawLine(-8,8,7,-7);
                icon.drawLine(-11,11,-7,7);
                icon.drawLine(5,-9,9,-5);
                icon.drawLine(6,-10,10,-6);
                icon.drawLine(-9,-7,-9,-12);
                icon.drawLine(-11,-9,-6,-9);
                break;
            case 4:
                icon.drawLine(0,-10,0,10);
                icon.drawLine(-1,-8,-11,-11);
                icon.drawLine(-11,-11,-11,8);
                icon.drawLine(-11,8,-1,10);
                icon.drawLine(1,-8,11,-11);
                icon.drawLine(11,-11,11,8);
                icon.drawLine(11,8,1,10);
                break;
            case 5:
                icon.fillPolygon(new int[]{-11,-4,-4,4,4,-4,-4},new int[]{-6,-6,-10,-10,10,10,6},7);
                icon.drawArc(0,-10,19,20,-60,120);
                icon.drawArc(2,-14,26,28,-60,120);
                break;
            case 6:
            default:
                icon.drawRoundRect(-10,-11,13,22,2,2);
                icon.drawLine(-5,0,11,0);
                icon.drawLine(6,-5,11,0);
                icon.drawLine(6,5,11,0);
                break;
        }
        icon.dispose();
    }

    Rectangle menuRect(int i){ return menuArt.rect(i); }
    Rectangle modeRect(int i){ return new Rectangle(GW/2-200,180+i*90,400,70); }
    Rectangle levelRect(int i){ return new Rectangle(30+i*135,200,120,240); }
    Rectangle backRect(){ return new Rectangle(GW/2-110,545,220,50); }
    Rectangle howToBackRect(){ return new Rectangle(GW-240, GH-70, 200, 50); }
    void drawModeSelect(Graphics2D g2){
        g2.setColor(new Color(0,0,20,180));
        g2.fillRect(0,0,GW,GH);
        g2.setColor(Color.CYAN);
        g2.setFont(new Font("Arial",Font.BOLD,44));
        drawCentered(g2,"CO-OP & VERSUS",100);

        String[] names = {"CO-OP MODE","VERSUS MODE","CUSTOMIZE PROFILE"};
        String[] desc = {
            "Play together with another player toward a shared objective.",
            "Compete against another player on a split screen.",
            "Customize your pilot name, suit and cockpit glow before you launch."};
        for (int i=0;i<3;i++){
            Rectangle r = modeRect(i);
            boolean sel = i==menuIndex;
            g2.setPaint(new GradientPaint(r.x,r.y,sel?new Color(0,160,215):new Color(28,34,80),
                r.x,r.y+r.height,sel?new Color(0,80,150):new Color(14,14,45)));
            g2.fillRoundRect(r.x,r.y,r.width,r.height,26,26);
            g2.setStroke(new BasicStroke(sel?3f:1.5f));
            g2.setColor(sel?Color.CYAN:new Color(90,110,180));
            g2.drawRoundRect(r.x,r.y,r.width,r.height,26,26);
            g2.setStroke(new BasicStroke(1));
            g2.setFont(new Font("Arial",Font.BOLD,22));
            g2.setColor(Color.WHITE);
            g2.drawString(names[i], r.x+20, r.y+30);
            g2.setFont(new Font("Arial",Font.PLAIN,13));
            g2.setColor(new Color(200,220,255));
            g2.drawString(desc[i], r.x+20, r.y+54);
        }
        drawBtn(g2,backRect(),"BACK",false,true);
        g2.setColor(Color.LIGHT_GRAY);
        g2.setFont(new Font("Arial",Font.PLAIN,14));
        drawCentered(g2,"UP / DOWN + ENTER, or click.  Tip: customize your pilot first!",510);
    }

    static final String[] PLANET_BLURBS = {
        "The smallest planet, but full of challenges. A harsh world where only the strongest survive.",
        "A hot, cloud-wrapped world. Our original mission began here, chasing signals through the thick haze.",
        "Home: the blue world we left behind, and the reason every memory matters.",
        "A red desert with a dark past. The accident happened in its orbit, and the hazards are fiercer here.",
        "A giant of storms and gravity. A mysterious signal still echoes from beyond its moons.",
        "A ringed world with a shadowed heart. Your crew was lost somewhere in its rings.",
        "A pale, tilted world. This is where our course was changed, and where the truth begins.",
        "The farthest world, cold and deep blue. The final memory waits here."
    };

    Rectangle soloTileRect(int i){ return new Rectangle(40+i*348,76,323,74); }
    Rectangle hubCardRect(int i){ return new Rectangle(40+(i%4)*136,170+(i/4)*158,124,146); }
    Rectangle startRect(){ return new Rectangle(676,432,304,34); }
    Rectangle soloBackRect(){ return new Rectangle(GW/2-110,590,220,44); }

    /** Starts the highlighted planet if the pilot has reached it. */
    void startSelectedPlanet(){
        if (levelCursor<=unlockedLevel){
            mode = Mode.SOLO;
            updateTopPanelVisibility();
            startGame(levelCursor);
        } else SoundFX.play(SoundFX.wrong);
    }

    /** Draws a planet picture as a disc, cropped from its artwork. Locked planets are dimmed. */
    void drawPlanetDisc(Graphics2D g, int cx, int cy, int d, int index, boolean locked){
        java.awt.image.BufferedImage art = astranum.story.StoryArt.image(astranum.story.StoryPlanet.values()[index]);
        Shape oldClip = g.getClip();
        g.setClip(new Ellipse2D.Float(cx-d/2f, cy-d/2f, d, d));
        if (art != null){
            double k = art.getWidth()/944.0;
            int sx = (int)(572*k), sy = (int)(17*k), ss = (int)(236*k);
            g.drawImage(art.getSubimage(sx, sy, ss, ss), cx-d/2, cy-d/2, d, d, null);
        } else {
            g.setPaint(new GradientPaint(cx-d/2f, cy-d/2f, SKY_TOP[index].brighter(), cx+d/2f, cy+d/2f, SKY_BOT[index]));
            g.fillOval(cx-d/2, cy-d/2, d, d);
        }
        g.setClip(oldClip);
        if (locked){
            g.setColor(new Color(0,0,0,170));
            g.fillOval(cx-d/2, cy-d/2, d, d);
        }
        g.setColor(new Color(150,220,255,120));
        g.setStroke(new BasicStroke(2f));
        g.drawOval(cx-d/2, cy-d/2, d, d);
        g.setStroke(new BasicStroke(1));
    }

    static java.util.List<String> wrapText(String text, FontMetrics fm, int maxWidth){
        java.util.List<String> lines = new java.util.ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String word : text.split(" ")){
            String trial = cur.length()==0 ? word : cur + " " + word;
            if (fm.stringWidth(trial) > maxWidth && cur.length() > 0){
                lines.add(cur.toString());
                cur = new StringBuilder(word);
            } else cur = new StringBuilder(trial);
        }
        if (cur.length() > 0) lines.add(cur.toString());
        return lines;
    }

    void drawHubStars(Graphics2D g2){
        Random rnd = new Random(11);
        g2.setColor(new Color(220,235,255,150));
        for (int i=0;i<90;i++){
            int x = rnd.nextInt(GW), y = rnd.nextInt(GH);
            g2.fillOval(x, y, 2, 2);
        }
    }

    /** The Solo hub: planet selection, garage and story in one place. */
    void drawSoloLevels(Graphics2D g2){
        g2.setPaint(new GradientPaint(0,0,new Color(3,6,24),0,GH,new Color(8,18,52)));
        g2.fillRect(0,0,GW,GH);
        drawHubStars(g2);

        g2.setFont(new Font("Arial",Font.BOLD,34));
        g2.setColor(new Color(60,180,255,90));
        drawCentered(g2,"SOLO MODE",61);
        g2.setColor(new Color(150,235,255));
        drawCentered(g2,"SOLO MODE",58);

        String[] titles = {"PLANET SELECTION","SPACESHIP GARAGE","STORY COLLECTION"};
        String[] subs = {"(8 PLANETS)","(UPGRADES)","(MEMORY FRAGMENTS)"};
        for (int i=0;i<3;i++){
            Rectangle r = soloTileRect(i);
            boolean active = i==0;
            boolean story = i==2;
            g2.setPaint(new GradientPaint(r.x,r.y,new Color(16,30,70),r.x,r.y+r.height,new Color(8,14,40)));
            g2.fillRoundRect(r.x,r.y,r.width,r.height,18,18);
            g2.setStroke(new BasicStroke(active?3f:1.5f));
            g2.setColor(active ? new Color(70,220,255) : story ? new Color(255,205,60) : new Color(70,95,170));
            g2.drawRoundRect(r.x,r.y,r.width,r.height,18,18);
            g2.setStroke(new BasicStroke(1));
            g2.setFont(new Font("Arial",Font.BOLD,17));
            g2.setColor(Color.WHITE);
            g2.drawString(titles[i], r.x+22, r.y+34);
            g2.setFont(new Font("Arial",Font.PLAIN,13));
            g2.setColor(new Color(170,190,230));
            g2.drawString(subs[i], r.x+22, r.y+56);
        }

        for (int i=0;i<MAX_LEVEL;i++){
            Rectangle r = hubCardRect(i);
            boolean unlocked = (i+1) <= unlockedLevel;
            boolean sel = (i+1) == levelCursor;
            g2.setPaint(new GradientPaint(r.x,r.y,new Color(18,30,72),r.x,r.y+r.height,new Color(8,12,38)));
            g2.fillRoundRect(r.x,r.y,r.width,r.height,18,18);
            g2.setStroke(new BasicStroke(sel?3f:1.2f));
            g2.setColor(sel ? new Color(70,220,255) : new Color(60,80,150));
            g2.drawRoundRect(r.x,r.y,r.width,r.height,18,18);
            g2.setStroke(new BasicStroke(1));
            g2.setFont(new Font("Arial",Font.BOLD,13));
            g2.setColor(sel ? new Color(255,215,60) : Color.WHITE);
            int nw = g2.getFontMetrics().stringWidth(PLANETS[i]);
            g2.drawString(PLANETS[i], r.x+(r.width-nw)/2, r.y+22);
            drawPlanetDisc(g2, r.x+r.width/2, r.y+64, 84, i, !unlocked);
            String tag = unlocked ? (sel ? "SELECTED" : "GOAL " + GOALS[i]) : "LOCKED";
            g2.setFont(new Font("Arial",Font.BOLD,12));
            g2.setColor(sel && unlocked ? new Color(120,255,170) : unlocked ? new Color(255,215,60) : new Color(140,150,175));
            int tw = g2.getFontMetrics().stringWidth(tag);
            g2.drawString(tag, r.x+(r.width-tw)/2, r.y+r.height-14);
        }

        Rectangle d = new Rectangle(596,170,464,304);
        g2.setPaint(new GradientPaint(d.x,d.y,new Color(16,30,72),d.x,d.y+d.height,new Color(8,14,42)));
        g2.fillRoundRect(d.x,d.y,d.width,d.height,20,20);
        g2.setStroke(new BasicStroke(2f));
        g2.setColor(new Color(70,220,255));
        g2.drawRoundRect(d.x,d.y,d.width,d.height,20,20);
        g2.setStroke(new BasicStroke(1));
        int idx = levelCursor-1;
        boolean chosenUnlocked = levelCursor <= unlockedLevel;
        g2.setFont(new Font("Arial",Font.BOLD,22));
        g2.setColor(new Color(255,215,60));
        String name = PLANETS[idx].toUpperCase();
        int nameW = g2.getFontMetrics().stringWidth(name);
        g2.drawString(name, d.x+(d.width-nameW)/2, d.y+38);
        drawPlanetDisc(g2, d.x+d.width/2, d.y+118, 136, idx, !chosenUnlocked);
        g2.setFont(new Font("Arial",Font.PLAIN,14));
        g2.setColor(new Color(215,228,255));
        int ty = d.y+208;
        for (String line : wrapText(PLANET_BLURBS[idx], g2.getFontMetrics(), d.width-60)){
            int lw = g2.getFontMetrics().stringWidth(line);
            g2.drawString(line, d.x+(d.width-lw)/2, ty);
            ty += 19;
        }
        drawBtn(g2, startRect(), chosenUnlocked ? "START MISSION" : "LOCKED", true, chosenUnlocked);

        Rectangle n = new Rectangle(40,500,1020,70);
        g2.setPaint(new GradientPaint(n.x,n.y,new Color(40,26,110),n.x,n.y+n.height,new Color(12,14,50)));
        g2.fillRoundRect(n.x,n.y,n.width,n.height,18,18);
        g2.setStroke(new BasicStroke(2f));
        g2.setColor(new Color(150,110,255));
        g2.drawRoundRect(n.x,n.y,n.width,n.height,18,18);
        g2.setStroke(new BasicStroke(1));
        g2.setColor(new Color(90,220,255));
        g2.fillOval(n.x+22,n.y+20,26,26);
        g2.setFont(new Font("Arial",Font.BOLD,15));
        g2.setColor(new Color(255,215,60));
        g2.drawString("NOVA", n.x+64, n.y+30);
        g2.setFont(new Font("Arial",Font.PLAIN,15));
        g2.setColor(Color.WHITE);
        int ny = n.y+52;
        for (String line : wrapText(astranum.story.StoryCollectionPanel.objectiveText(storyProgress), g2.getFontMetrics(), n.width-100)){
            g2.drawString(line, n.x+64, ny);
            ny += 18;
        }

        drawBtn(g2, soloBackRect(), "BACK", false, true);
    }

    void drawLevelSelect(Graphics2D g2){ drawSoloLevels(g2); }

    Rectangle p1TabRect(){ return new Rectangle(120, 75, 200, 44); }
    Rectangle p2TabRect(){ return new Rectangle(460, 75, 200, 44); }
    Rectangle nameBtnRect(){ return new Rectangle(430, 390, 340, 55); }
    Rectangle suitSwatch(int i){ return new Rectangle(430+i*60, 180, 48, 48); }
    Rectangle visorSwatch(int i){ return new Rectangle(430+i*60, 295, 48, 48); }

    void drawProfile(Graphics2D g2){
        g2.setColor(new Color(0,0,20,210));
        g2.fillRect(0,0,GW,GH);
        g2.setColor(Color.CYAN);
        g2.setFont(new Font("Arial",Font.BOLD,36));
        drawCentered(g2,"CUSTOMIZE YOUR ASTRONAUT", 45);

        drawProfileTab(g2, p1TabRect(), p1Name, profileEditing==1, p1Suit);
        drawProfileTab(g2, p2TabRect(), p2Name, profileEditing==2, p2Suit);

        int pvX = 100, pvY = 160, pvW = 280, pvH = 300;
        g2.setColor(new Color(255,255,255,20));
        g2.fillRoundRect(pvX,pvY,pvW,pvH,20,20);
        g2.setColor(new Color(0,200,255));
        g2.setStroke(new BasicStroke(2));
        g2.drawRoundRect(pvX,pvY,pvW,pvH,20,20);
        g2.setStroke(new BasicStroke(1));

        Color suit  = (profileEditing==1)?p1Suit :p2Suit;
        Color visor = (profileEditing==1)?p1Visor:p2Visor;

        AffineTransform old = g2.getTransform();
        g2.translate(pvX + pvW/2.0 - 72*2.8/2, pvY + 70 + Math.sin(frameCount*0.05)*6);
        g2.scale(2.8, 2.8);
        drawSpaceship(g2, 0, 0, true, suit, visor);
        g2.setTransform(old);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,20));
        String who = (profileEditing==1?p1Name:p2Name);
        int wn = g2.getFontMetrics().stringWidth(who);
        g2.drawString(who, pvX + (pvW-wn)/2, pvY + pvH - 15);

        int rx = 430;
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,18));
        g2.drawString("PILOT SUIT COLOR  (click one)", rx, 165);
        for (int i=0;i<SUIT_COLORS.length;i++){
            Rectangle r = suitSwatch(i);
            boolean sel = (profileEditing==1) ? (SUIT_COLORS[i].equals(p1Suit)) : (SUIT_COLORS[i].equals(p2Suit));
            g2.setColor(SUIT_COLORS[i]);
            g2.fillRoundRect(r.x,r.y,r.width,r.height,10,10);
            g2.setColor(sel?Color.YELLOW:Color.WHITE);
            g2.setStroke(new BasicStroke(sel?4f:2f));
            g2.drawRoundRect(r.x,r.y,r.width,r.height,10,10);
            g2.setStroke(new BasicStroke(1));
        }

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,18));
        g2.drawString("COCKPIT GLOW  (click one)", rx, 280);
        for (int i=0;i<VISOR_COLORS.length;i++){
            Rectangle r = visorSwatch(i);
            boolean sel = (profileEditing==1) ? (VISOR_COLORS[i].equals(p1Visor)) : (VISOR_COLORS[i].equals(p2Visor));
            g2.setColor(VISOR_COLORS[i]);
            g2.fillRoundRect(r.x,r.y,r.width,r.height,10,10);
            g2.setColor(sel?Color.YELLOW:Color.WHITE);
            g2.setStroke(new BasicStroke(sel?4f:2f));
            g2.drawRoundRect(r.x,r.y,r.width,r.height,10,10);
            g2.setStroke(new BasicStroke(1));
        }

        Rectangle nameBtn = nameBtnRect();
        g2.setPaint(new GradientPaint(nameBtn.x,nameBtn.y,new Color(0,150,200),
            nameBtn.x,nameBtn.y+nameBtn.height,new Color(0,70,140)));
        g2.fillRoundRect(nameBtn.x,nameBtn.y,nameBtn.width,nameBtn.height,20,20);
        g2.setColor(Color.YELLOW);
        g2.setStroke(new BasicStroke(3));
        g2.drawRoundRect(nameBtn.x,nameBtn.y,nameBtn.width,nameBtn.height,20,20);
        g2.setStroke(new BasicStroke(1));
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,20));
        String nm = "CHANGE NAME";
        int nmW = g2.getFontMetrics().stringWidth(nm);
        g2.drawString(nm, nameBtn.x+(nameBtn.width-nmW)/2, nameBtn.y+36);

        g2.setColor(Color.LIGHT_GRAY);
        g2.setFont(new Font("Arial",Font.PLAIN,13));
        g2.drawString("Current name: "+(profileEditing==1?p1Name:p2Name), rx, 470);
        g2.setColor(new Color(180,220,255));
        g2.setFont(new Font("Arial",Font.PLAIN,12));
        g2.drawString("Any length allowed.", rx, 490);

        drawBtn(g2, profileOkRect(), "CONFIRM & CONTINUE", true, true);
    }

    void drawProfileTab(Graphics2D g2, Rectangle r, String name, boolean selected, Color suitColor){
        g2.setPaint(new GradientPaint(r.x,r.y,selected?new Color(0,150,210):new Color(25,30,70),
            r.x,r.y+r.height,selected?new Color(0,70,140):new Color(12,12,40)));
        g2.fillRoundRect(r.x,r.y,r.width,r.height,20,20);
        g2.setColor(selected?Color.YELLOW:new Color(90,110,180));
        g2.setStroke(new BasicStroke(selected?3f:1.5f));
        g2.drawRoundRect(r.x,r.y,r.width,r.height,20,20);
        g2.setStroke(new BasicStroke(1));
        g2.setColor(suitColor);
        g2.fillOval(r.x+10, r.y+r.height/2-9, 18, 18);
        g2.setColor(Color.WHITE);
        g2.drawOval(r.x+10, r.y+r.height/2-9, 18, 18);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,16));
        g2.drawString(name, r.x+38, r.y+r.height/2+6);
    }

    void drawBtn(Graphics2D g2,Rectangle r,String text,boolean sel,boolean en){
        g2.setPaint(new GradientPaint(r.x,r.y,sel?new Color(0,160,215):new Color(28,34,80),
            r.x,r.y+r.height,sel?new Color(0,80,150):new Color(14,14,45)));
        g2.fillRoundRect(r.x,r.y,r.width,r.height,26,26);
        g2.setStroke(new BasicStroke(sel?3f:1.5f));
        g2.setColor(sel?Color.CYAN:new Color(90,110,180));
        g2.drawRoundRect(r.x,r.y,r.width,r.height,26,26);
        g2.setStroke(new BasicStroke(1));
        g2.setFont(new Font("Arial",Font.BOLD,20));
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(en?Color.WHITE:Color.GRAY);
        g2.drawString(text, r.x+(r.width-fm.stringWidth(text))/2, r.y+(r.height+fm.getAscent())/2-3);
    }

    void drawHowTo(Graphics2D g2){
        g2.setColor(new Color(0,0,20,225));
        g2.fillRect(0,0,GW,GH);
        g2.setColor(Color.CYAN);
        g2.setFont(new Font("Arial",Font.BOLD,36));
        drawCentered(g2,"HOW TO PLAY", 44);

        int lx = 60, ly = 82;

        g2.setFont(new Font("Arial",Font.BOLD,17));
        g2.setColor(Color.YELLOW);
        g2.drawString("OBJECTIVE", lx, ly);
        g2.setFont(new Font("Arial",Font.PLAIN,14));
        g2.setColor(Color.WHITE);
        g2.drawString("- Travel through all 8 planets: Mercury, Venus, Earth, Mars, Jupiter, Saturn, Uranus, Neptune.", lx+20, ly+22);
        g2.drawString("- Collect stars and crystals to fill the mission goal.", lx+20, ly+42);
        g2.drawString("- At the checkpoint, defeat the alien with your ship's laser.", lx+20, ly+62);
        g2.drawString("- Fill the goal, then defeat the planet's alien boss to advance.", lx+20, ly+82);
        g2.drawString("- Avoid asteroids, comets, solar flares, and alien energy bolts.", lx+20, ly+102);

        ly = 190;
        g2.setFont(new Font("Arial",Font.BOLD,17));
        g2.setColor(Color.YELLOW);
        g2.drawString("CONTROLS", lx, ly);
        g2.setFont(new Font("Arial",Font.PLAIN,14));
        g2.setColor(Color.WHITE);
        g2.drawString("- SOLO:       W / UP = fly up         S / DOWN = fly down", lx+20, ly+22);
        g2.drawString("- CO-OP:      P1 uses W / S           P2 uses UP / DOWN", lx+20, ly+42);
        g2.drawString("- VERSUS:     Split-screen - P1 top (W / S), P2 bottom (UP / DOWN)", lx+20, ly+62);
        g2.drawString("- SPACE = P1 fire; ENTER = P2 fire (co-op); P = pause; M = sound", lx+20, ly+82);
        g2.drawString("- 1 / 2 / 3 / 4 = answer math revive questions", lx+20, ly+102);

        ly = 320;
        g2.setFont(new Font("Arial",Font.BOLD,17));
        g2.setColor(Color.YELLOW);
        g2.drawString("MATH REVIVE  (Solo & Co-op only)", lx, ly);
        g2.setFont(new Font("Arial",Font.PLAIN,14));
        g2.setColor(Color.WHITE);
        g2.drawString("- You start with 3 hearts.", lx+20, ly+22);
        g2.drawString("- Lose all hearts -> a random math question appears.", lx+20, ly+42);
        g2.drawString("- Answer correctly in 5 seconds to revive.", lx+20, ly+62);
        g2.drawString("- Wrong answer or timeout = GAME OVER for that player.", lx+20, ly+82);
        g2.drawString("- Questions get harder with each revive and each level.", lx+20, ly+102);
        g2.setColor(new Color(255,150,80));
        g2.drawString("- VERSUS MODE: no math revive. Lose all 3 hearts = eliminated.", lx+20, ly+122);

        ly = 475;
        g2.setFont(new Font("Arial",Font.BOLD,17));
        g2.setColor(Color.YELLOW);
        g2.drawString("UNLOCKS & PROGRESSION", lx, ly);
        g2.setFont(new Font("Arial",Font.PLAIN,14));
        g2.setColor(Color.WHITE);
        g2.drawString("- Solo: pick any unlocked planet from the SOLO - SELECT PLANET menu.", lx+20, ly+22);
        g2.drawString("- Beat a planet -> the next one unlocks and you advance automatically.", lx+20, ly+42);
        g2.drawString("- Co-op: if one player is eliminated, the survivor can still finish the level.", lx+20, ly+62);
        g2.drawString("- Collect stars and crystals to reach each planet's goal.", lx+20, ly+82);

        ly = 590;
        g2.setFont(new Font("Arial",Font.BOLD,17));
        g2.setColor(Color.YELLOW);
        g2.drawString("PROFILE", lx, ly);
        g2.setFont(new Font("Arial",Font.PLAIN,14));
        g2.setColor(Color.WHITE);
        g2.drawString("- Customize your pilot name, suit and cockpit glow in CO-OP & VERSUS > CUSTOMIZE PROFILE.", lx+20, ly+22);

        drawBtn(g2, howToBackRect(), "BACK", true, true);
    }

    void drawPause(Graphics2D g2){
        g2.setColor(new Color(0,0,0,160));
        g2.fillRect(0,0,GW,GH);
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,60));
        drawCentered(g2,"PAUSED",GH/2-10);
        g2.setFont(new Font("Arial",Font.PLAIN,20));
        drawCentered(g2,"Press P to continue   |   ESC for main menu",GH/2+35);
    }

    void drawLevelComplete(Graphics2D g2){
        g2.setColor(new Color(0,0,20,190));
        g2.fillRect(0,0,GW,GH);
        g2.setColor(new Color(90,255,140));
        g2.setFont(new Font("Arial",Font.BOLD,54));
        drawCentered(g2,"LEVEL "+level+" COMPLETE!",180);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,22));
        drawCentered(g2,"Planet bonus: +"+levelBonus,250);
        if (mode==Mode.SOLO){
            drawCentered(g2,"Score: "+score,290);
        } else if (mode==Mode.COOP){
            drawCentered(g2,"Team Score: "+score,290);
        } else {
            drawCentered(g2,p1Name+": "+score+"     "+p2Name+": "+score2,290);
        }
        drawCentered(g2,"Stars: "+starsCollected+"     Crystals: "+crystalsCollected,330);
        drawCentered(g2,"Revives used: "+reviveCount+"     Best combo: x"+bestCombo,370);

        g2.setColor(new Color(255,215,0));
        drawCentered(g2,"PORTAL OPENED -> NEXT: "+PLANETS[Math.min(level,MAX_LEVEL-1)],430);
        if ((frameCount/25)%2==0){
            g2.setColor(Color.CYAN);
            g2.setFont(new Font("Arial",Font.BOLD,22));
            drawCentered(g2,"Press ENTER or click to continue",500);
        }
    }

    void drawGameOver(Graphics2D g2){
        g2.setColor(new Color(0,0,0,205));
        g2.fillRect(0,0,GW,GH);
        g2.setColor(Color.RED);
        g2.setFont(new Font("Arial",Font.BOLD,60));
        drawCentered(g2,"GAME OVER",160);

        g2.setColor(Color.YELLOW);
        g2.setFont(new Font("Arial",Font.BOLD,22));
        drawCentered(g2,gameOverReason,210);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,24));
        if (mode==Mode.VERSUS){
            drawCentered(g2,p1Name+" Score: "+score,280);
            drawCentered(g2,p2Name+" Score: "+score2,315);
            String winner;
            if (!p1Alive && !p2Alive)     winner = (score>score2)?p1Name:(score2>score)?p2Name:"TIE";
            else if (!p1Alive)             winner = p2Name;
            else if (!p2Alive)             winner = p1Name;
            else                           winner = (score>score2)?p1Name:(score2>score)?p2Name:"TIE";
            g2.setColor(Color.YELLOW);
            g2.setFont(new Font("Arial",Font.BOLD,26));
            drawCentered(g2,"WINNER: "+winner,360);
            g2.setColor(Color.LIGHT_GRAY);
            g2.setFont(new Font("Arial",Font.BOLD,16));
            String status;
            if (!p1Alive && !p2Alive) status = "Both players were eliminated.";
            else if (!p1Alive)         status = p1Name + " was eliminated.";
            else if (!p2Alive)         status = p2Name + " was eliminated.";
            else                       status = "Match ended by score.";
            drawCentered(g2,status,400);
        } else {
            drawCentered(g2,"Score: "+score,280);
            drawCentered(g2,"High Score: "+highScore,320);
            drawCentered(g2,"Reached: Level "+level+" - "+PLANETS[level-1],360);
            drawCentered(g2,"Stars Collected: "+starsCollected,400);
            drawCentered(g2,"Best Math Combo: x"+bestCombo,440);
        }

        g2.setColor(Color.CYAN);
        g2.setFont(new Font("Arial",Font.BOLD,20));
        drawCentered(g2,"ENTER / click = retry      ESC = main menu",510);
    }

    void drawVictory(Graphics2D g2){
        g2.setColor(new Color(0,0,30,170));
        g2.fillRect(0,0,GW,GH);
        g2.setPaint(new GradientPaint(0,120,Color.YELLOW,0,200,new Color(255,120,0)));
        g2.setFont(new Font("Arial",Font.BOLD,62));
        drawCentered(g2,"MISSION COMPLETE!",190);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,24));
        drawCentered(g2,"You survived the entire solar system!",240);
        if (mode==Mode.VERSUS){
            drawCentered(g2,p1Name+": "+score+"     "+p2Name+": "+score2,300);
            String winner = (score>score2)?p1Name:(score2>score)?p2Name:"TIE";
            g2.setColor(Color.YELLOW);
            drawCentered(g2,"WINNER: "+winner,340);
        } else {
            drawCentered(g2,"Final Score: "+score,300);
            drawCentered(g2,"High Score: "+highScore,340);
        }
        drawCentered(g2,"Stars: "+starsCollected+"     Crystals: "+crystalsCollected,380);
        drawCentered(g2,"Revives: "+reviveCount+"     Best combo: x"+bestCombo,420);

        if ((frameCount/25)%2==0){
            g2.setColor(Color.CYAN);
            g2.setFont(new Font("Arial",Font.BOLD,22));
            drawCentered(g2,"Press ENTER to return to the menu",500);
        }
    }

    void drawCentered(Graphics2D g2,String t,int y){
        int w = g2.getFontMetrics().stringWidth(t);
        g2.drawString(t,(GW-w)/2,y);
    }

    void drawCentered2(Graphics2D g2,String t,int x,int w,int y){
        g2.drawString(t,x+(w-g2.getFontMetrics().stringWidth(t))/2,y);
    }

    static Path2D.Double poly(double... c){
        Path2D.Double p = new Path2D.Double();
        p.moveTo(c[0],c[1]);
        for (int i=2;i+1<c.length;i+=2) p.lineTo(c[i],c[i+1]);
        p.closePath();
        return p;
    }

    static Color blend(Color a,Color b,double t){
        return new Color((int)(a.getRed()+(b.getRed()-a.getRed())*t),
                         (int)(a.getGreen()+(b.getGreen()-a.getGreen())*t),
                         (int)(a.getBlue()+(b.getBlue()-a.getBlue())*t));
    }

    // ============================================================
    // INPUT
    // ============================================================
    @Override public void keyPressed(KeyEvent e){
        if (isFormState()){ handleFormKey(e); return; }
        int k = e.getKeyCode();
        if (astronautDialogue.isPlaying()){
            if (k != KeyEvent.VK_M) astronautDialogue.advance();
            return;
        }

        if (k==KeyEvent.VK_W) p1Up=true;
        if (k==KeyEvent.VK_S) p1Down=true;
        if (mode!=Mode.SOLO){
            if (k==KeyEvent.VK_UP) p2Up=true;
            if (k==KeyEvent.VK_DOWN) p2Down=true;
        } else {
            if (k==KeyEvent.VK_UP) p1Up=true;
            if (k==KeyEvent.VK_DOWN) p1Down=true;
        }

        if (k==KeyEvent.VK_M){ toggleSound(); return; }
        boolean confirm = (k==KeyEvent.VK_ENTER || k==KeyEvent.VK_SPACE);

        switch (state){
            case INTRO: goMenu(); break;
            case MENU:
                if (k==KeyEvent.VK_UP||k==KeyEvent.VK_W){ menuIndex=(menuIndex+MENU_ITEMS-1)%MENU_ITEMS; SoundFX.play(SoundFX.click); }
                else if (k==KeyEvent.VK_DOWN||k==KeyEvent.VK_S){ menuIndex=(menuIndex+1)%MENU_ITEMS; SoundFX.play(SoundFX.click); }
                else if (confirm) activateMenu(menuIndex);
                break;
            case MODE_SELECT:
                if (k==KeyEvent.VK_UP||k==KeyEvent.VK_W){ menuIndex=(menuIndex+2)%3; SoundFX.play(SoundFX.click); }
                else if (k==KeyEvent.VK_DOWN||k==KeyEvent.VK_S){ menuIndex=(menuIndex+1)%3; SoundFX.play(SoundFX.click); }
                else if (confirm) chooseMode();
                else if (k==KeyEvent.VK_ESCAPE){ state=State.MENU; menuIndex=1; SoundFX.play(SoundFX.click); }
                break;
            case STORY_COLLECTION:
                if (k==KeyEvent.VK_ESCAPE) closeStoryCollection();
                break;
            case SOLO_LEVELS:
                if (k==KeyEvent.VK_LEFT||k==KeyEvent.VK_A){ levelCursor=Math.max(1,levelCursor-1); SoundFX.play(SoundFX.click); }
                else if (k==KeyEvent.VK_RIGHT||k==KeyEvent.VK_D){ levelCursor=Math.min(MAX_LEVEL,levelCursor+1); SoundFX.play(SoundFX.click); }
                else if (k==KeyEvent.VK_UP||k==KeyEvent.VK_W){ levelCursor=Math.max(1,levelCursor-4); SoundFX.play(SoundFX.click); }
                else if (k==KeyEvent.VK_DOWN||k==KeyEvent.VK_S){ levelCursor=Math.min(MAX_LEVEL,levelCursor+4); SoundFX.play(SoundFX.click); }
                else if (confirm) startSelectedPlanet();
                else if (k==KeyEvent.VK_ESCAPE){ state=State.MENU; menuIndex=0; SoundFX.play(SoundFX.click); }
                break;
            case PROFILE:
                if (k==KeyEvent.VK_TAB){ profileEditing = (profileEditing==1)?2:1; SoundFX.play(SoundFX.click); }
                else if (k==KeyEvent.VK_ESCAPE||confirm) closeProfile();
                else if (k==KeyEvent.VK_N){ renameCurrentPlayer(); }
                break;
            case ACCOUNT:
                if (k==KeyEvent.VK_UP||k==KeyEvent.VK_W){ menuIndex=(menuIndex+ACCT_BTNS.length-1)%ACCT_BTNS.length; SoundFX.play(SoundFX.click); }
                else if (k==KeyEvent.VK_DOWN||k==KeyEvent.VK_S){ menuIndex=(menuIndex+1)%ACCT_BTNS.length; SoundFX.play(SoundFX.click); }
                else if (confirm) activateAccountButton(menuIndex);
                else if (k==KeyEvent.VK_ESCAPE){ state=State.MENU; menuIndex=2; SoundFX.play(SoundFX.click); }
                break;
            case HOWTO:
                if (confirm||k==KeyEvent.VK_ESCAPE){ state=State.MENU; menuIndex=3; SoundFX.play(SoundFX.click); }
                break;
            case GARAGE:
                if (k==KeyEvent.VK_ESCAPE) goSoloHub();
                break;
            case LEVELS:
                if (k==KeyEvent.VK_LEFT||k==KeyEvent.VK_A){ levelCursor=Math.max(1,levelCursor-1); SoundFX.play(SoundFX.click); }
                else if (k==KeyEvent.VK_RIGHT||k==KeyEvent.VK_D){ levelCursor=Math.min(MAX_LEVEL,levelCursor+1); SoundFX.play(SoundFX.click); }
                else if (confirm){ if (levelCursor<=unlockedLevel) startGame(levelCursor); else SoundFX.play(SoundFX.wrong); }
                else if (k==KeyEvent.VK_ESCAPE){ state=State.MENU; menuIndex=0; SoundFX.play(SoundFX.click); }
                break;
            case PLAYING:
                if (k==KeyEvent.VK_P||k==KeyEvent.VK_ESCAPE) togglePause();
                else if (k==KeyEvent.VK_SPACE) p1Firing=true;
                else if (mode==Mode.COOP && k==KeyEvent.VK_ENTER) p2Firing=true;
                break;
            case PAUSED:
                if (k==KeyEvent.VK_P) togglePause();
                else if (k==KeyEvent.VK_ESCAPE) goMenu();
                break;
            case REVIVE:
                if (k>=KeyEvent.VK_1 && k<=KeyEvent.VK_4) chooseAnswer(answerChoices[k-KeyEvent.VK_1]);
                break;
            case LEVEL_COMPLETE:
                if (confirm) startLevel(level+1);
                break;
            case GAME_OVER:
                if (confirm) startGame(level);
                else if (k==KeyEvent.VK_ESCAPE) goMenu();
                break;
            case VICTORY:
                if (confirm||k==KeyEvent.VK_ESCAPE) goMenu();
                break;
            default: break;
        }
    }

    @Override public void keyReleased(KeyEvent e){
        int k = e.getKeyCode();
        if (k==KeyEvent.VK_W) p1Up=false;
        if (k==KeyEvent.VK_S) p1Down=false;
        if (k==KeyEvent.VK_SPACE) p1Firing=false;
        if (k==KeyEvent.VK_ENTER) p2Firing=false;
        if (mode!=Mode.SOLO){
            if (k==KeyEvent.VK_UP) p2Up=false;
            if (k==KeyEvent.VK_DOWN) p2Down=false;
        } else {
            if (k==KeyEvent.VK_UP) p1Up=false;
            if (k==KeyEvent.VK_DOWN) p1Down=false;
        }
    }
    @Override public void keyTyped(KeyEvent e){
        if (!isFormState() || fields.isEmpty()) return;
        char c = e.getKeyChar();
        if (c < 32 || c == 127 || e.isControlDown()) return;
        typeChar(c);
    }

    void activateMenu(int idx){
        SoundFX.play(SoundFX.click);
        switch (idx){
            case 0:
                goSoloHub();
                break;
            case 1: menuIndex=0; state=State.MODE_SELECT; break;
            case 2: openAccount(); break;
            case 3: state=State.HOWTO; break;
            default: doLogout(); break;
        }
    }

    void chooseMode(){
        SoundFX.play(SoundFX.click);
        if (menuIndex==2){ profileEditing=1; state=State.PROFILE; return; }
        mode=(menuIndex==0)?Mode.COOP:Mode.VERSUS;
        updateTopPanelVisibility();
        startGame(1);
    }

    void renameCurrentPlayer(){
        String current = (profileEditing==1)?p1Name:p2Name;
        String input = JOptionPane.showInputDialog(frame, "Enter name (any length):", current);
        if (input != null){
            input = input.trim();
            if (input.isEmpty()) input = (profileEditing==1)?"PLAYER 1":"PLAYER 2";
            if (profileEditing==1) p1Name=input; else p2Name=input;
            save();
            SoundFX.play(SoundFX.click);
        }
        requestFocusInWindow();
    }

    // ============ MOUSE ============
    @Override public void mouseMoved(MouseEvent e){
        Point p = e.getPoint();
        if (state==State.AUTH) authArt.hover(p);
        else if (getCursor().getType()!=Cursor.DEFAULT_CURSOR) setCursor(Cursor.getDefaultCursor());
        if (state==State.MENU){
            for (int i=0;i<MENU_ITEMS;i++) if (menuRect(i).contains(p)) menuIndex=i;
        } else if (state==State.ACCOUNT){
            for (int i=0;i<ACCT_BTNS.length;i++) if (acctBtnRect(i).contains(p)) menuIndex=i;
        } else if (state==State.MODE_SELECT){
            for (int i=0;i<3;i++) if (modeRect(i).contains(p)) menuIndex=i;
        } else if (state==State.SOLO_LEVELS || state==State.LEVELS){
            for (int i=0;i<MAX_LEVEL;i++) if (hubCardRect(i).contains(p)) levelCursor=i+1;
        }
    }

    @Override public void mousePressed(MouseEvent e){
        requestFocusInWindow();
        Point p = e.getPoint();
        if (astronautDialogue.isPlaying()){
            astronautDialogue.advance();
            return;
        }
        switch (state){
            case INTRO: goMenu(); break;
            case AUTH: case ACCOUNT_FORM: formMouse(p); break;
            case ACCOUNT:
                for (int i=0;i<ACCT_BTNS.length;i++) if (acctBtnRect(i).contains(p)){ menuIndex=i; activateAccountButton(i); break; }
                break;
            case MENU:
                for (int i=0;i<MENU_ITEMS;i++) if (menuRect(i).contains(p)){ menuIndex=i; activateMenu(i); break; }
                break;
            case MODE_SELECT:
                if (backRect().contains(p)){ state=State.MENU; menuIndex=1; SoundFX.play(SoundFX.click); break; }
                for (int i=0;i<3;i++) if (modeRect(i).contains(p)){ menuIndex=i; chooseMode(); break; }
                break;
            case STORY_COLLECTION:
                if (backRect().contains(p)) closeStoryCollection();
                break;
            case SOLO_LEVELS:
                if (soloBackRect().contains(p)){ state=State.MENU; menuIndex=0; SoundFX.play(SoundFX.click); break; }
                if (soloTileRect(1).contains(p)){ openGarage(); break; }
                if (soloTileRect(2).contains(p)){ showStoryCollection(); break; }
                if (startRect().contains(p)){ startSelectedPlanet(); break; }
                for (int i=0;i<MAX_LEVEL;i++){
                    if (hubCardRect(i).contains(p)){ levelCursor=i+1; SoundFX.play(SoundFX.click); break; }
                }
                break;
            case PROFILE:
                if (profileOkRect().contains(p)){ closeProfile(); break; }
                if (p1TabRect().contains(p)){ profileEditing=1; SoundFX.play(SoundFX.click); break; }
                if (p2TabRect().contains(p)){ profileEditing=2; SoundFX.play(SoundFX.click); break; }
                if (nameBtnRect().contains(p)){ renameCurrentPlayer(); break; }
                for (int i=0;i<SUIT_COLORS.length;i++){
                    if (suitSwatch(i).contains(p)){
                        if (profileEditing==1) p1Suit = SUIT_COLORS[i];
                        else                   p2Suit = SUIT_COLORS[i];
                        save();
                        SoundFX.play(SoundFX.click);
                        break;
                    }
                }
                for (int i=0;i<VISOR_COLORS.length;i++){
                    if (visorSwatch(i).contains(p)){
                        if (profileEditing==1) p1Visor = VISOR_COLORS[i];
                        else                   p2Visor = VISOR_COLORS[i];
                        save();
                        SoundFX.play(SoundFX.click);
                        break;
                    }
                }
                break;
            case HOWTO:
                if (howToBackRect().contains(p)){ state=State.MENU; menuIndex=3; SoundFX.play(SoundFX.click); }
                break;
            case LEVELS:
                if (backRect().contains(p)){ state=State.MENU; menuIndex=0; SoundFX.play(SoundFX.click); break; }
                for (int i=0;i<MAX_LEVEL;i++){
                    if (levelRect(i).contains(p)){
                        if (i+1<=unlockedLevel) startGame(i+1);
                        else SoundFX.play(SoundFX.wrong);
                        break;
                    }
                }
                break;
            case LEVEL_COMPLETE: startLevel(level+1); break;
            case GAME_OVER: startGame(level); break;
            case VICTORY: goMenu(); break;
            default: break;
        }
    }
    @Override public void mouseDragged(MouseEvent e){}
    @Override public void mouseClicked(MouseEvent e){}
    @Override public void mouseReleased(MouseEvent e){}
    @Override public void mouseEntered(MouseEvent e){}
    @Override public void mouseExited(MouseEvent e){}

    // ============================================================
    // ACCOUNT SYSTEM  (login / register / profile / edit / delete)
    // ============================================================
    /** One text box on a form. */
    class InputField {
        final String label; final boolean secret, strict; final int max;
        final StringBuilder value = new StringBuilder();
        boolean visible;
        InputField(String label, boolean secret, boolean strict, int max){
            this.label=label; this.secret=secret; this.strict=strict; this.max=max;
        }
    }
    enum FormKind { EDIT_NAME, CHANGE_PASS, DELETE }

    final ArrayList<InputField> fields = new ArrayList<>();
    int fieldFocus = 0;
    boolean registerTab = false;
    String formError = "", formInfo = "", acctInfo = "";
    FormKind formKind = FormKind.EDIT_NAME;
    static final String[] ACCT_BTNS = {"EDIT DISPLAY NAME","CHANGE PASSWORD","DELETE ACCOUNT","LOG OUT","BACK"};

    boolean isFormState(){ return state==State.AUTH || state==State.ACCOUNT_FORM; }
    String fv(int i){ return fields.get(i).value.toString(); }

    // ---------- flow ----------
    void goAuth(){
        hideRevive();
        state = State.AUTH; level = 1; menuIndex = 0;
        p1Up=p1Down=p2Up=p2Down=false;
        clearObjects(); createBg(); createPlanets();
        buildAuthFields(); formError = "";
        updateTopPanelVisibility();
        SoundFX.playMusic("menu");
        requestFocusInWindow();
    }

    void buildAuthFields(){
        fields.clear(); fieldFocus = 0;
        fields.add(new InputField("USERNAME", false, true, 16));
        fields.add(new InputField("PASSWORD", true, false, 24));
        if (registerTab) fields.add(new InputField("CONFIRM PASSWORD", true, false, 24));
    }

    /** Connects the Story Collection to the signed-in account. Guests keep fragments in memory only. */
    void bindStory(){
        if (account == null){ storyProgress.unbind(); return; }
        final Account owner = account;
        storyProgress.bind(new StoryProgress.FragmentStore(){
            @Override public boolean has(int index){ return owner.hasStoryFragment(index); }
            @Override public boolean add(int index){ return owner.addStoryFragment(index); }
            @Override public void persist(){ accounts.save(); }
        });
    }

    /** One-time: the first registered pilot to sign in receives the old single-file story progress. */
    void migrateLegacyStory(){
        if (!(account instanceof PlayerAccount) || accounts.isLegacyStoryClaimed()) return;
        java.nio.file.Path legacy = StoryProgress.legacyFile();
        if (!java.nio.file.Files.exists(legacy)) return;
        if (accounts.claimLegacyStory(StoryProgress.readLegacyMask(legacy))) {
            StoryProgress.retireLegacy(legacy);
        }
    }

    /** Copies the account's saved data into the running game. */
    void applyAccount(){
        p1Name = account.getDisplayName();
        p1Suit = new Color(account.getSuitRGB(), true);
        p1Visor = new Color(account.getVisorRGB(), true);
        highScore = account.getHighScore();
        unlockedLevel = account.getUnlockedLevel();
        levelCursor = unlockedLevel;
        starsCollected = crystalsCollected = starsReported = 0;
        bindStory();
        // Every planet already passed must have its story fragment, even in older saves.
        for (int i = 0; i < unlockedLevel - 1 && i < StoryPlanet.values().length; i++) {
            storyProgress.restore(StoryPlanet.values()[i]);
        }
        if (!account.hasSeenIntro()) playIntroduction();
    }

    void authFail(String msg, int focus){
        formError = msg; formInfo = ""; fieldFocus = focus;
        SoundFX.play(SoundFX.wrong);
    }

    void submitAuth(){
        if (fv(0).trim().isEmpty()){ authFail("Please enter your username.", 0); return; }
        if (fv(1).isEmpty()){ authFail("Please enter your password.", 1); return; }
        if (registerTab){
            if (fv(2).isEmpty()){ authFail("Please confirm your password.", 2); return; }
            if (!fv(1).equals(fv(2))){ authFail("Passwords do not match.", 2); return; }
        }
        try {
            if (registerTab) accounts.register(fv(0), fv(0), fv(1), fv(2));   // display name defaults to the username
            else             accounts.login(fv(0), fv(1));
            account = accounts.getCurrent();
            applyAccount();
            migrateLegacyStory();
            formInfo = ""; formError = "";
            SoundFX.play(SoundFX.powerup);
            goMenu();
        } catch (AccountException ex){
            formError = ex.getMessage(); formInfo = "";
            SoundFX.play(SoundFX.wrong);
        }
    }

    void playAsGuest(){
        accounts.loginGuest();
        account = accounts.getCurrent();
        applyAccount();
        formInfo = "";
        SoundFX.play(SoundFX.click);
        goMenu();
    }

    void doLogout(){
        syncAccount();
        accounts.logout();
        account = null;
        bindStory();
        formInfo = "You have been logged out.";
        registerTab = false;
        SoundFX.play(SoundFX.click);
        goAuth();
    }

    void openAccount(){
        state = State.ACCOUNT;
        acctInfo = "";
        menuIndex = account.canSaveProgress() ? 0 : 3;
    }

    boolean acctBtnEnabled(int i){ return i >= 3 || account.canSaveProgress(); }

    void activateAccountButton(int i){
        if (!acctBtnEnabled(i)){ SoundFX.play(SoundFX.wrong); return; }
        SoundFX.play(SoundFX.click);
        switch (i){
            case 0: openForm(FormKind.EDIT_NAME); break;
            case 1: openForm(FormKind.CHANGE_PASS); break;
            case 2: openForm(FormKind.DELETE); break;
            case 3: doLogout(); break;
            default: state = State.MENU; menuIndex = 2; break;
        }
    }

    void openForm(FormKind k){
        formKind = k; fields.clear(); fieldFocus = 0; formError = "";
        switch (k){
            case EDIT_NAME: {
                InputField f = new InputField("NEW DISPLAY NAME", false, false, 16);
                f.value.append(account.getDisplayName());
                fields.add(f); break;
            }
            case CHANGE_PASS:
                fields.add(new InputField("CURRENT PASSWORD", true, false, 24));
                fields.add(new InputField("NEW PASSWORD", true, false, 24));
                fields.add(new InputField("CONFIRM NEW PASSWORD", true, false, 24));
                break;
            default:
                fields.add(new InputField("TYPE YOUR PASSWORD TO CONFIRM", true, false, 24));
        }
        state = State.ACCOUNT_FORM;
    }

    void submitForm(){
        try {
            switch (formKind){
                case EDIT_NAME:
                    accounts.updateDisplayName(fv(0));
                    p1Name = account.getDisplayName();
                    acctInfo = "Display name updated."; break;
                case CHANGE_PASS:
                    accounts.changePassword(fv(0), fv(1), fv(2));
                    acctInfo = "Password changed."; break;
                default:
                    accounts.deleteCurrent(fv(0));
                    account = null;
                    bindStory();
                    p1Name = "PLAYER 1"; p1Suit = SUIT_COLORS[0]; p1Visor = VISOR_COLORS[0];
                    highScore = 0; unlockedLevel = 1;
                    formInfo = "Your account was deleted."; registerTab = false;
                    SoundFX.play(SoundFX.gameOver);
                    goAuth();
                    return;
            }
            SoundFX.play(SoundFX.powerup);
            state = State.ACCOUNT; menuIndex = 0;
        } catch (AccountException ex){
            formError = ex.getMessage();
            SoundFX.play(SoundFX.wrong);
        }
    }

    void submitCurrentForm(){ if (state==State.AUTH) submitAuth(); else submitForm(); }

    // ---------- text input ----------
    void moveFocus(int d){
        if (fields.isEmpty()) return;
        fieldFocus = (fieldFocus + d + fields.size()) % fields.size();
        SoundFX.play(SoundFX.click);
    }

    void typeChar(char c){
        InputField f = fields.get(fieldFocus);
        if (f.value.length() >= f.max) return;
        if (f.strict && !((c < 128 && Character.isLetterOrDigit(c)) || c == '_')) return;
        f.value.append(c);
        formError = "";
    }

    void handleFormKey(KeyEvent e){
        int k = e.getKeyCode();
        if (fields.isEmpty()) return;
        if (k==KeyEvent.VK_TAB) moveFocus(e.isShiftDown() ? -1 : 1);
        else if (k==KeyEvent.VK_DOWN) moveFocus(1);
        else if (k==KeyEvent.VK_UP) moveFocus(-1);
        else if (k==KeyEvent.VK_ENTER){
            if (fieldFocus < fields.size()-1) moveFocus(1); else submitCurrentForm();
        }
        else if (k==KeyEvent.VK_BACK_SPACE){
            StringBuilder v = fields.get(fieldFocus).value;
            if (v.length() > 0) v.setLength(v.length()-1);
            formError = "";
        }
        else if (k==KeyEvent.VK_ESCAPE && state==State.ACCOUNT_FORM){
            state = State.ACCOUNT; SoundFX.play(SoundFX.click);
        }
        else if (k==KeyEvent.VK_ESCAPE && state==State.AUTH && registerTab){
            registerTab = false; buildAuthFields(); formError = ""; SoundFX.play(SoundFX.click);
        }
        else if (k==KeyEvent.VK_V && e.isControlDown()){
            try {
                String t = (String) Toolkit.getDefaultToolkit().getSystemClipboard()
                        .getData(java.awt.datatransfer.DataFlavor.stringFlavor);
                for (char c : t.replaceAll("[\\r\\n\\t]", "").toCharArray()) typeChar(c);
            } catch (Exception ignored) {}
        }
    }

    void formMouse(Point p){
        if (state==State.AUTH){
            for (int i=0;i<fields.size();i++){
                if (fields.get(i).secret && authArt.passwordToggleRect(i).contains(p)){
                    fields.get(i).visible = !fields.get(i).visible;
                    fieldFocus = i;
                    SoundFX.play(SoundFX.click);
                    return;
                }
            }
        }
        for (int i=0;i<fields.size();i++) if (fieldRect(i).contains(p)){ fieldFocus=i; SoundFX.play(SoundFX.click); return; }
        if (state==State.AUTH){
            if (authSubmitRect().contains(p)) submitAuth();
            else if (authGuestRect().contains(p)){
                if (registerTab){ registerTab=false; buildAuthFields(); formError=""; SoundFX.play(SoundFX.click); }
                else playAsGuest();
            }
            else if (!registerTab && authArt.linkRect().contains(p)){
                registerTab=true; buildAuthFields(); formError=""; SoundFX.play(SoundFX.click);
            }
        } else {
            if (formOkRect().contains(p)) submitForm();
            else if (formCancelRect().contains(p)){ state = State.ACCOUNT; SoundFX.play(SoundFX.click); }
        }
    }

    // ---------- layout ----------
    int fieldTop(){ return state==State.AUTH ? 180 : 230; }
    Rectangle fieldRect(int i){ return state==State.AUTH ? authArt.fieldRect(i) : new Rectangle(GW/2-210, fieldTop()+i*68, 420, 42); }
    Rectangle authSubmitRect(){ return authArt.primaryRect(); }
    Rectangle authGuestRect(){ return authArt.secondaryRect(); }
    Rectangle formOkRect(){ return new Rectangle(GW/2-210, fieldTop()+fields.size()*68+4, 200, 46); }
    Rectangle formCancelRect(){ return new Rectangle(GW/2+10, fieldTop()+fields.size()*68+4, 200, 46); }
    Rectangle acctBtnRect(int i){ return new Rectangle(640, 150+i*68, 360, 54); }

    // ---------- drawing ----------
    void drawField(Graphics2D g2, Rectangle r, InputField f, boolean focus){
        g2.setFont(new Font("Arial",Font.BOLD,13));
        g2.setColor(new Color(150,210,255));
        g2.drawString(f.label, r.x+4, r.y-7);
        g2.setColor(new Color(10,14,45,230));
        g2.fillRoundRect(r.x,r.y,r.width,r.height,16,16);
        g2.setStroke(new BasicStroke(focus?3f:1.5f));
        g2.setColor(focus ? Color.CYAN : new Color(90,110,180));
        g2.drawRoundRect(r.x,r.y,r.width,r.height,16,16);
        g2.setStroke(new BasicStroke(1));
        String t = f.secret ? "*".repeat(f.value.length()) : f.value.toString();
        g2.setFont(new Font("Arial",Font.PLAIN,20));
        g2.setColor(Color.WHITE);
        FontMetrics fm = g2.getFontMetrics();
        while (fm.stringWidth(t) > r.width-30 && t.length() > 1) t = t.substring(1);
        int tx = r.x+12, ty = r.y+(r.height+fm.getAscent())/2-3;
        g2.drawString(t, tx, ty);
        if (focus && (frameCount/30)%2==0) g2.fillRect(tx+fm.stringWidth(t)+2, r.y+9, 2, r.height-18);
    }

    void drawMessages(Graphics2D g2, int y){
        g2.setFont(new Font("Arial",Font.BOLD,15));
        if (!formError.isEmpty()){ g2.setColor(new Color(255,110,110)); drawCentered(g2, formError, y); }
        else if (!formInfo.isEmpty()){ g2.setColor(new Color(130,255,160)); drawCentered(g2, formInfo, y); }
    }

    void drawAuth(Graphics2D g2){ authArt.draw(g2); }

    void drawAccount(Graphics2D g2){
        g2.setColor(new Color(0,0,20,200));
        g2.fillRect(0,0,GW,GH);
        g2.setColor(Color.CYAN);
        g2.setFont(new Font("Arial",Font.BOLD,38));
        drawCentered(g2,"MY ACCOUNT",60);

        g2.setColor(new Color(255,255,255,18));
        g2.fillRoundRect(60,95,540,470,24,24);
        g2.setColor(new Color(0,200,255));
        g2.setStroke(new BasicStroke(2));
        g2.drawRoundRect(60,95,540,470,24,24);
        g2.setStroke(new BasicStroke(1));

        AffineTransform old = g2.getTransform();
        g2.translate(95, 140);
        g2.scale(2.0, 2.0);
        drawAstronaut(g2, 0, 0, true, new Color(account.getSuitRGB(), true), new Color(account.getVisorRGB(), true));
        g2.setTransform(old);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,28));
        g2.drawString(account.getDisplayName(), 280, 170);
        g2.setColor(new Color(255,215,0));
        g2.setFont(new Font("Arial",Font.BOLD,17));
        g2.drawString(account.getRankTitle().toUpperCase(), 280, 198);

        String[][] rows = {
            {"USERNAME", account.canSaveProgress() ? account.getUsername() : "-"},
            {"ACCOUNT TYPE", account.getRole()},
            {"MEMBER SINCE", account.canSaveProgress() ? account.getCreatedText() : "-"},
            {"LAST LOGIN", account.canSaveProgress() ? account.getLastLoginText() : "-"},
            {"BEST SCORE", "" + Math.max(highScore, account.getHighScore())},
            {"LEVELS UNLOCKED", Math.max(unlockedLevel, account.getUnlockedLevel()) + " / " + MAX_LEVEL},
            {"GAMES PLAYED", "" + account.getGamesPlayed()},
            {"STARS COLLECTED", "" + (account.getTotalStars() + Math.max(0, starsCollected - starsReported))}
        };
        for (int i=0;i<rows.length;i++){
            int y = 260 + i*32;
            g2.setFont(new Font("Arial",Font.BOLD,13));
            g2.setColor(new Color(150,210,255));
            g2.drawString(rows[i][0], 95, y);
            g2.setFont(new Font("Arial",Font.PLAIN,16));
            g2.setColor(Color.WHITE);
            g2.drawString(rows[i][1], 280, y);
        }

        for (int i=0;i<ACCT_BTNS.length;i++){
            String label = ACCT_BTNS[i];
            if (i==3 && !account.canSaveProgress()) label = "EXIT GUEST SESSION";
            Rectangle r = acctBtnRect(i);
            drawBtn(g2, r, label, i==menuIndex && acctBtnEnabled(i), acctBtnEnabled(i));
        }
        g2.setFont(new Font("Arial",Font.PLAIN,14));
        if (!account.canSaveProgress()){
            g2.setColor(new Color(255,200,120));
            g2.drawString("Guest progress is not saved.", 640, 520);
            g2.drawString("Log out and register to keep your scores.", 640, 540);
        } else if (!acctInfo.isEmpty()){
            g2.setColor(new Color(130,255,160));
            g2.setFont(new Font("Arial",Font.BOLD,15));
            g2.drawString(acctInfo, 640, 530);
        }
    }

    void drawAccountForm(Graphics2D g2){
        g2.setColor(new Color(0,0,20,215));
        g2.fillRect(0,0,GW,GH);
        boolean del = formKind==FormKind.DELETE;
        g2.setColor(del ? new Color(255,100,100) : Color.CYAN);
        g2.setFont(new Font("Arial",Font.BOLD,38));
        String[] titles = {"EDIT DISPLAY NAME","CHANGE PASSWORD","DELETE ACCOUNT"};
        drawCentered(g2, titles[formKind.ordinal()], 110);
        g2.setFont(new Font("Arial",Font.PLAIN,15));
        g2.setColor(Color.LIGHT_GRAY);
        String[] subs = {"This is the name shown in your HUD and account page.",
                         "Enter your current password, then a new one.",
                         "This permanently removes your account and all its progress."};
        drawCentered(g2, subs[formKind.ordinal()], 150);
        for (int i=0;i<fields.size();i++) drawField(g2, fieldRect(i), fields.get(i), i==fieldFocus);
        drawBtn(g2, formOkRect(), del ? "DELETE" : "SAVE", true, true);
        drawBtn(g2, formCancelRect(), "CANCEL", false, true);
        drawMessages(g2, 590);
        g2.setFont(new Font("Arial",Font.PLAIN,13));
        g2.setColor(Color.LIGHT_GRAY);
        drawCentered(g2, "ENTER to confirm  -  ESC to cancel", 620);
    }


    // ============================================================
    // OBJECT CLASSES
    // ============================================================
    class Asteroid extends SpaceObject {
        int size;
        Asteroid(int x,int y,int s){ super(x,y); this.size=s; }
        @Override boolean isHazard(){ return true; }
        @Override int centerX(){ return x+size/2; }
        @Override int offscreenX(){ return -100; }
        @Override Rectangle bounds(){ return new Rectangle(x+4,y+4,size-8,size-8); }
        @Override void draw(Graphics2D g){
            g.setPaint(new RadialGradientPaint(
                x+size*0.35f, y+size*0.35f, size*0.75f,
                new float[]{0f,0.6f,1f},
                new Color[]{new Color(180,180,185), new Color(120,120,125), new Color(60,60,65)}));
            g.fillOval(x,y,size,size);
            g.setColor(new Color(70,70,75,180));
            g.fillOval(x+size/5,y+size/5,size/4,size/5);
            g.fillOval(x+size/2,y+size/2,size/5,size/5);
            g.setColor(new Color(255,255,255,50));
            g.drawOval(x,y,size,size);
        }
    }

    class Comet extends SpaceObject {
        Comet(int x,int y){ super(x,y); }
        @Override boolean isHazard(){ return true; }
        @Override int centerX(){ return x+12; }
        @Override int offscreenX(){ return -150; }
        @Override int speedBonus(){ return 3; }
        @Override Rectangle bounds(){ return new Rectangle(x,y,25,25); }
        @Override void draw(Graphics2D g){
            g.setColor(new Color(255,220,120,80));
            g.fillOval(x-55,y+9,45,8);
            g.setColor(new Color(255,180,70,120));
            g.fillOval(x-28,y+5,38,15);
            g.setPaint(new RadialGradientPaint(x+12,y+12,14,
                new float[]{0f,0.5f,1f},
                new Color[]{new Color(255,255,220), new Color(255,180,60), new Color(200,80,20)}));
            g.fillOval(x,y,25,25);
        }
    }

    class Star extends SpaceObject {
        Star(int x,int y){ super(x,y); }
        @Override boolean isHazard(){ return false; }
        @Override int centerX(){ return x+12; }
        @Override int offscreenX(){ return -50; }
        @Override Rectangle bounds(){ return new Rectangle(x,y,24,24); }
        @Override void draw(Graphics2D g){
            g.setColor(new Color(255,255,0,50));
            g.fillOval(x-6,y-6,36,36);
            g.setColor(Color.YELLOW);
            int[] xs={x+12,x+16,x+24,x+18,x+20,x+12,x+4,x+6,x,x+8};
            int[] ys={y,y+8,y+9,y+14,y+23,y+18,y+23,y+14,y+9,y+8};
            g.fillPolygon(xs,ys,xs.length);
        }
    }

    class Crystal extends SpaceObject {
        Crystal(int x,int y){ super(x,y); }
        @Override boolean isHazard(){ return false; }
        @Override int centerX(){ return x+11; }
        @Override int offscreenX(){ return -50; }
        @Override Rectangle bounds(){ return new Rectangle(x,y,22,32); }
        @Override void draw(Graphics2D g){
            g.setColor(new Color(80,230,255,60));
            g.fillOval(x-8,y-6,38,44);
            g.setPaint(new GradientPaint(x,y,new Color(200,255,255),x+22,y+32,new Color(30,150,220)));
            int[] xs={x+11,x+22,x+16,x+6,x};
            int[] ys={y,y+12,y+32,y+25,y+10};
            g.fillPolygon(xs,ys,5);
            g.setColor(new Color(255,255,255,180));
            g.drawLine(x+11,y,x+11,y+28);
        }
    }

    class PowerUp extends SpaceObject {
        String type;
        PowerUp(int x,int y,String t){ super(x,y); this.type=t; }
        @Override boolean isHazard(){ return false; }
        @Override int centerX(){ return x+19; }
        @Override int offscreenX(){ return -80; }
        @Override Rectangle bounds(){ return new Rectangle(x,y,38,38); }
        @Override void draw(Graphics2D g){
            Color c = powerColor(type);
            g.setColor(new Color(c.getRed(),c.getGreen(),c.getBlue(),70));
            g.fillOval(x-7,y-7,52,52);
            g.setPaint(new RadialGradientPaint(x+14,y+14,24,
                new float[]{0f,0.6f,1f},
                new Color[]{c.brighter(), c, c.darker()}));
            g.fillOval(x,y,38,38);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2));
            g.drawOval(x,y,38,38);
            g.setStroke(new BasicStroke(1));
            g.setFont(new Font("Arial",Font.BOLD,14));
            String l;
            switch (type){
                case "SHIELD": l="S"; break;
                case "MAGNET": l="M"; break;
                case "SPEED": l=">>"; break;
                case "DOUBLE": l="2X"; break;
                default: l="+1"; break;
            }
            int w = g.getFontMetrics().stringWidth(l);
            g.drawString(l,x+(38-w)/2,y+24);
        }
    }

    class SolarFlare extends SpaceObject {
        SolarFlare(int x,int y){ super(x,y); }
        @Override boolean isHazard(){ return true; }
        @Override int centerX(){ return x+50; }
        @Override int offscreenX(){ return -200; }
        @Override int speedBonus(){ return 1; }
        @Override Rectangle bounds(){ return new Rectangle(x+12,y+18,76,134); }
        @Override void draw(Graphics2D g){
            g.setColor(new Color(255,120,20,130));
            g.fillOval(x,y,100,170);
            g.setColor(new Color(255,230,80,120));
            g.fillOval(x+20,y+20,60,130);
            g.setColor(new Color(255,255,220,160));
            g.fillOval(x+36,y+55,28,60);
        }
    }

    class Bullet {
        double x,y;
        final int owner;
        boolean dead;
        Bullet(double x,double y,int owner){ this.x=x; this.y=y; this.owner=owner; }
        void update(){ x+=16; }
        Rectangle bounds(){ return new Rectangle((int)x,(int)y-1,26,8); }
        void draw(Graphics2D g){
            Color c=Color.CYAN;
            g.setColor(new Color(c.getRed(),c.getGreen(),c.getBlue(),60));
            g.fillRoundRect((int)x-8,(int)y-5,42,18,8,8);
            g.setColor(c.brighter());
            g.fillRoundRect((int)x-2,(int)y,28,6,6,6);
            g.setColor(Color.WHITE);
            g.fillRoundRect((int)x+4,(int)y+1,17,4,4,4);
        }
    }

    class EnemyShot {
        double x,y,vx,vy;
        final int radius;
        final Color color;
        boolean dead;
        EnemyShot(double x,double y,double vx,double vy,int radius,Color color){
            this.x=x; this.y=y; this.vx=vx; this.vy=vy; this.radius=radius; this.color=color;
        }
        void update(){ x+=vx; y+=vy; }
        boolean off(){ return dead || x<-50 || x>GW+60 || y<-50 || y>GH+50; }
        Rectangle bounds(){ return new Rectangle((int)x-radius+3,(int)y-radius+3,2*radius-6,2*radius-6); }
        void draw(Graphics2D g){
            g.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),75));
            g.fillOval((int)x-radius,(int)y-radius,radius*2,radius*2);
            g.setPaint(new RadialGradientPaint((float)x,(float)y,radius*1.6f,new float[]{0f,0.5f,1f},
                new Color[]{Color.WHITE,color,new Color(color.getRed(),color.getGreen(),color.getBlue(),0)}));
            g.fillOval((int)(x-radius*1.6),(int)(y-radius*1.6),radius*3,radius*3);
        }
    }

    class Boss {
        final boolean planet;
        final int bossLevel,size,maxHp;
        final String name;
        final Color color;
        double x,y,targetX,centerY=GH/2.0,sway=rnd.nextDouble()*6,beamY=300;
        int hp,state=0,age,flash,attack=70,secondaryAttack=150,deathTimer,phaseBefore=1,volley;
        int chargeState,chargeTimer,chargeCooldown=380,beamState,beamTimer,beamCooldown=240;

        Boss(boolean planet,int bossLevel){
            this.planet=planet; this.bossLevel=bossLevel; size=planet?210:112;
            maxHp=hp=planet?(bossLevel==1?60:90+bossLevel*10):20+bossLevel*3;
            name=planet?PLANET_BOSSES[bossLevel-1]:CHECKPOINT_BOSSES[bossLevel-1];
            color=BOSS_COLORS[bossLevel-1];
            targetX=planet?GW-size-40:GW-size-90;
            x=GW+40; y=centerY-size/2.0;
        }

        int phase(){
            if (!planet) return 1;
            double ratio=hp/(double)maxHp;
            return ratio>0.66?1:ratio>0.33?2:3;
        }
        Rectangle bounds(){ int margin=planet?26:14; return new Rectangle((int)x+margin,(int)y+margin,size-2*margin,size-2*margin); }
        Rectangle beamBounds(){ return new Rectangle(0,(int)beamY-18,(int)x+60,36); }

        void hit(int damage){
            if (state!=1) return;
            hp-=damage; flash=4;
            if (age%4==0) SoundFX.play(SoundFX.crash);
            if (hp<=0){ hp=0; die(); }
        }
        void die(){
            state=2; deathTimer=0; chargeState=beamState=0; hitStop=12;
            bullets.clear(); enemyShots.clear(); shake=20; flashAlpha=90;
            SoundFX.play(SoundFX.boom);
            setMsg(planet?name+" DEFEATED!":"GUARDIAN DEFEATED!",150);
        }
        double[] target(){
            boolean second=mode==Mode.COOP && p2Alive;
            if (p1Alive && second && rnd.nextBoolean()) return new double[]{p2X+PW/2.0,p2Y+PH/2.0};
            if (p1Alive) return new double[]{p1X+PW/2.0,p1Y+PH/2.0};
            return new double[]{p2X+PW/2.0,p2Y+PH/2.0};
        }
        void aim(int count,double spread,double speed,int radius){
            double sx=x+24,sy=y+size/2.0;
            double[] target=target();
            double angle=Math.atan2(target[1]-sy,target[0]-sx);
            for(int i=0;i<count;i++){
                double shotAngle=angle+(i-(count-1)/2.0)*spread;
                enemyShots.add(new EnemyShot(sx,sy,Math.cos(shotAngle)*speed,Math.sin(shotAngle)*speed,radius,color));
            }
            SoundFX.play(SoundFX.alarm);
        }
        void fan(int count,double speed){
            double sx=x+30,sy=y+size/2.0,step=1.9/(count-1);
            for(int i=0;i<count;i++){
                double angle=Math.PI+(i-(count-1)/2.0)*step;
                enemyShots.add(new EnemyShot(sx,sy,Math.cos(angle)*speed,Math.sin(angle)*speed,10,color.brighter()));
            }
        }
        void update(){
            age++;
            if(flash>0) flash--;
            if(state==0){
                x-=2.6;
                y=centerY-size/2.0+Math.sin(age*0.05)*10;
                if(x<=targetX){ x=targetX; state=1; attack=70; setMsg("HOLD SPACE TO FIRE!",120); }
                return;
            }
            if(state==2){
                deathTimer++;
                y+=0.6;
                shake=Math.max(shake,6);
                if(deathTimer%5==0){
                    double ex=x+rnd.nextInt(size),ey=y+rnd.nextInt(size);
                    explosions.add(new Explosion((int)ex,(int)ey));
                    burst(ex,ey,new Color(255,170,60),10,5);
                    burst(ex,ey,color,7,4);
                }
                if(deathTimer>=(planet?100:55)) finish();
                return;
            }
            int currentPhase=phase();
            if(currentPhase!=phaseBefore){
                phaseBefore=currentPhase; flash=14; shake=16; flashAlpha=70; hitStop=6;
                SoundFX.play(SoundFX.boom);
                setMsg(name+(currentPhase==2?" IS ANGRY!":" IS ENRAGED!"),130);
            }
            if(chargeState==0){
                double speed=planet?0.020+currentPhase*0.006:0.032;
                y=centerY-size/2.0+Math.sin(age*speed+sway)*(planet?120:140);
                x=targetX+Math.sin(age*0.03)*10;
            }
            if(planet && currentPhase>=2){
                if(chargeState==0){
                    if(beamState==0 && --chargeCooldown<=0){
                        chargeState=1; chargeTimer=50; setMsg("INCOMING CHARGE!",60); SoundFX.play(SoundFX.alarm);
                    }
                } else if(chargeState==1){
                    x=targetX+rnd.nextInt(9)-4;
                    if(--chargeTimer<=0) chargeState=2;
                } else if(chargeState==2){
                    x-=15;
                    if(x<=70){ chargeState=3; shake=14; }
                } else {
                    x+=6;
                    if(x>=targetX){ x=targetX; chargeState=0; chargeCooldown=currentPhase==3?260:380; }
                }
                if(chargeState!=0) return;
            }
            if(planet && currentPhase>=3){
                if(beamState==0){
                    if(--beamCooldown<=0){ beamState=1; beamTimer=58; beamY=target()[1]; SoundFX.play(SoundFX.alarm); setMsg("LASER BEAM! MOVE!",70); }
                } else if(beamState==1){
                    if(beamTimer>26) beamY+=(target()[1]-beamY)*0.08;
                    if(--beamTimer<=0){ beamState=2; beamTimer=38; shake=12; SoundFX.play(SoundFX.boom); }
                } else if(--beamTimer<=0){ beamState=0; beamCooldown=330; }
            }
            if(beamState!=0) return;
            if(--attack<=0){
                if(!planet){
                    attack=Math.max(50,96-bossLevel*5);
                    double speed=3.4+bossLevel*0.22;
                    if(++volley%3==0) aim(3,0.30,speed,11); else aim(1,0,speed,12);
                } else {
                    attack=Math.max(34,80-bossLevel*2-(currentPhase-1)*16)+(bossLevel==1?30:0);
                    aim(currentPhase==3?5:3,0.20,4.0+bossLevel*0.2+currentPhase*0.3,13);
                }
            }
            if(planet && currentPhase>=2 && --secondaryAttack<=0){
                secondaryAttack=currentPhase==3?95:140;
                fan(currentPhase==3?13:9,3.2+bossLevel*0.12);
            }
        }
        void finish(){
            if(planet){
                planetBossDefeated=true;
                addScore1(1000+bossLevel*200);
                completeLevel();
            } else {
                checkpointBossDefeated=true; bossGap=150;
                int bonus=250+bossLevel*50;
                addScore1(bonus);
                if(lives<3) lives++;
                if(mode==Mode.COOP && lives2<3) lives2++;
                for(int i=0;i<6;i++){
                    int sy=(int)(y+size/2.0)+(int)(Math.sin(i*0.9)*40);
                    stars.add(new Star(GW+20+i*44,Math.max(80,Math.min(GH-130,sy))));
                }
                burst(x+size/2.0,y+size/2.0,Color.YELLOW,35,7);
                burst(x+size/2.0,y+size/2.0,color,25,6);
                setMsg("CHECKPOINT CLEARED!  +"+bonus+"   +1 HEART   STAR SHOWER!",200);
                SoundFX.play(SoundFX.levelUp);
                activeBoss=null;
                enemyShots.clear();
            }
        }
        void draw(Graphics2D g){
            int bx=(int)x,by=(int)y;
            if(planet){
                g.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),60));
                g.fillOval(bx-20,by-20,size+40,size+40);
                Planet3D body=new Planet3D(x,by,size,PLANETS[bossLevel-1],0.9);
                body.draw(g);
                int eyeY=by+size/3,eyeW=size/5;
                g.setColor(new Color(255,235,100));
                g.fillOval(bx+size/5,eyeY,eyeW,eyeW/2);
                g.fillOval(bx+size*3/5,eyeY,eyeW,eyeW/2);
                g.setColor(new Color(30,10,20));
                g.fillArc(bx+size/3,by+size*2/3,size/3,size/5,180,180);
            } else {
                int wiggle=(int)(Math.sin(age*0.12)*7);
                g.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),55));
                g.fillOval(bx-22,by-20,size+44,size+40);
                g.setStroke(new BasicStroke(7,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.setColor(color.darker());
                g.drawLine(bx+size/4,by+size*2/3,bx+8,by+size+wiggle);
                g.drawLine(bx+size*3/4,by+size*2/3,bx+size-8,by+size-wiggle);
                g.setStroke(new BasicStroke(1));
                g.setPaint(new RadialGradientPaint(bx+size*0.35f,by+size*0.3f,size*0.8f,
                    new float[]{0f,1f},new Color[]{color.brighter(),color.darker()}));
                g.fillOval(bx,by,size,size);
                g.setColor(new Color(255,245,210));
                g.fillOval(bx+size/7,by+size/3,size/4,size/4);
                g.fillOval(bx+size*4/7,by+size/3,size/4,size/4);
                g.setColor(new Color(40,25,55));
                g.fillOval(bx+size/7+size/6,by+size/3+size/12,size/12,size/8);
                g.fillOval(bx+size*4/7+size/6,by+size/3+size/12,size/12,size/8);
                g.setColor(new Color(45,35,65));
                g.fillRoundRect(bx+size/3,by+size*2/3,size/3,size/8,12,12);
            }
            if(flash>0){
                g.setColor(new Color(255,255,255,Math.min(190,flash*13)));
                g.fillOval(bx,by,size,size);
            }
        }
    }

    class Planet3D {
        double x; int y,size; String type; double spin;
        Planet3D(double x,int y,int s,String t,double spin){ this.x=x; this.y=y; this.size=s; this.type=t; this.spin=spin; }
        void draw(Graphics2D g){
            int px=(int)x; int s=size;
            Shape oldClip = g.getClip();
            if (type.equals("SATURN")){
                AffineTransform t = g.getTransform();
                g.rotate(-0.35, px+s/2.0, y+s/2.0);
                g.setColor(new Color(215,190,140,150));
                g.setStroke(new BasicStroke(Math.max(4,s/9f)));
                g.drawOval(px-s/2,y+s/4,s*2,s/2);
                g.setStroke(new BasicStroke(1));
                g.setTransform(t);
            }
            Color base;
            switch (type){
                case "MERCURY": base=new Color(160,150,140); break;
                case "VENUS": base=new Color(230,200,120); break;
                case "EARTH": base=new Color(50,120,220); break;
                case "MARS": base=new Color(190,90,60); break;
                case "JUPITER": base=new Color(205,165,120); break;
                case "SATURN": base=new Color(225,200,150); break;
                case "URANUS": base=new Color(150,220,230); break;
                default: base=new Color(50,80,200); break;
            }
            g.setPaint(new RadialGradientPaint(
                px+s*0.35f, y+s*0.35f, s*0.85f,
                new float[]{0f,0.55f,1f},
                new Color[]{base.brighter(), base, base.darker().darker()}));
            g.fillOval(px,y,s,s);

            g.clip(new Ellipse2D.Double(px,y,s,s));
            switch (type){
                case "MERCURY":
                    g.setColor(new Color(100,90,85,200));
                    g.fillOval(px+s/5,y+s/5,s/4,s/5);
                    g.fillOval(px+s/2,y+s/2,s/5,s/5);
                    break;
                case "VENUS":
                    g.setColor(new Color(200,150,80,200));
                    g.fillOval(px+s/5,y+s/4,s/3,s/4);
                    g.fillOval(px+s/2,y+s/2,s/4,s/5);
                    break;
                case "EARTH":
                    g.setColor(new Color(60,190,90,220));
                    g.fillOval(px+s/5,y+s/4,s/3,s/4);
                    g.fillOval(px+s/2,y+s/2,s/4,s/5);
                    g.setColor(new Color(255,255,255,150));
                    g.fillOval(px+s/8,y+s/2,s/2,s/10);
                    break;
                case "MARS":
                    g.setColor(new Color(130,60,50,200));
                    g.fillOval(px+s/5,y+s/5,s/4,s/6);
                    g.fillOval(px+s/2,y+s/2,s/4,s/5);
                    g.setColor(new Color(255,255,255,190));
                    g.fillOval(px+s/3,y-s/12,s/3,s/5);
                    break;
                case "JUPITER":
                case "SATURN":
                    for (int i=0;i<6;i++){
                        g.setColor(i%2==0?new Color(170,120,80,150):new Color(240,220,180,130));
                        g.fillRect(px,y+i*s/6,s,s/9);
                    }
                    if (type.equals("JUPITER")){
                        g.setColor(new Color(190,70,50,200));
                        g.fillOval(px+s/2,y+s/2,s/4,s/7);
                    }
                    break;
                case "URANUS":
                    g.setColor(new Color(100,180,200,140));
                    g.fillRect(px,y+s/4,s,s/10);
                    g.fillRect(px,y+s/2,s,s/8);
                    break;
                default:
                    g.setColor(new Color(110,150,255,140));
                    g.fillRect(px,y+s/4,s,s/10);
                    g.fillRect(px,y+s/2,s,s/8);
                    break;
            }
            g.setPaint(new GradientPaint(px+s*0.6f, y+s*0.6f, new Color(0,0,0,0),
                px+s, y+s, new Color(0,0,0,150)));
            g.fillOval(px,y,s,s);
            g.setClip(oldClip);
        }
    }

    class Explosion {
        int x,y,life=30;
        Explosion(int x,int y){ this.x=x; this.y=y; }
        void draw(Graphics2D g){
            int s=(30-life)*5;
            g.setPaint(new RadialGradientPaint(x,y,Math.max(1,s/2f),
                new float[]{0f,0.5f,1f},
                new Color[]{new Color(255,255,200,Math.max(20,life*7)),
                            new Color(255,150,30,Math.max(15,life*6)),
                            new Color(120,30,0,0)}));
            g.fillOval(x-s/2,y-s/2,s,s);
        }
    }

    class Particle {
        double x,y,vx,vy,ay; int life,maxLife,size; Color color;
        Particle(double x,double y,double vx,double vy,double ay,int life,Color c,int s){
            this.x=x; this.y=y; this.vx=vx; this.vy=vy; this.ay=ay;
            this.life=life; this.maxLife=life; this.color=c; this.size=s;
        }
        void update(){ x+=vx; y+=vy; vy+=ay; life--; }
        void draw(Graphics2D g){
            int a=Math.max(0,Math.min(255,255*life/maxLife));
            g.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),a));
            g.fillOval((int)x,(int)y,size,size);
        }
    }

    class BgStar {
        double x; int y,size; double layer, twinkle;
        BgStar(double x,int y,int s,double l,double tw){ this.x=x; this.y=y; this.size=s; this.layer=l; this.twinkle=tw; }
    }

    class Nebula {
        double x,y; int r;
        Nebula(double x,double y,int r){ this.x=x; this.y=y; this.r=r; }
    }

    // ============================================================
    // SOUND ENGINE
    // ============================================================
    static class SoundFX {
        static boolean enabled = true;
        static final float RATE = 22050f;
        static final AudioFormat FMT = new AudioFormat(RATE, 16, 1, true, false);
        static final Random RNG = new Random();

        static byte[] click, collect, crystal, powerup, crash, alarm, tick, revive, wrong, gameOver, levelUp, swoosh, boom;
        static byte[] menuMusic, gameMusic;
        static Clip musicClip;
        static String currentTrack = "menu";

        static void init(){
            try {
                click    = bytes(sine(720, 900, 0.05, 0.22, 0.5));
                collect  = bytes(concat(chime(523, 0.06, 0.28), chime(784, 0.11, 0.28)));
                crystal  = bytes(concat(chime(784, 0.05, 0.22), chime(988, 0.05, 0.22), chime(1319, 0.14, 0.26)));
                powerup  = bytes(concat(chime(523, 0.07, 0.25), chime(659, 0.07, 0.25), chime(784, 0.07, 0.25), chime(1047, 0.18, 0.28)));
                crash    = bytes(mix(sine(140, 55, 0.42, 0.55, 1.6), noiseBurst(0.20, 0.18, 0.08)));
                alarm    = bytes(concat(chime(740, 0.16, 0.30), chime(587, 0.22, 0.30)));
                tick     = bytes(sine(1100, 1100, 0.05, 0.28, 0.6));
                revive   = bytes(mix(sweep(220, 1320, 0.55, 0.30, 1.2),
                                     concat(chime(659, 0.05, 0.18), chime(988, 0.05, 0.18), chime(1319, 0.22, 0.22))));
                wrong    = bytes(concat(chime(440, 0.16, 0.30), chime(330, 0.30, 0.30)));
                gameOver = bytes(concat(chime(440, 0.22, 0.28), chime(349, 0.22, 0.28),
                                        chime(311, 0.22, 0.28), chime(262, 0.55, 0.30)));
                levelUp  = bytes(concat(chime(523, 0.09, 0.25), chime(659, 0.09, 0.25),
                                        chime(784, 0.09, 0.25), chime(1047, 0.16, 0.28),
                                        chime(1319, 0.32, 0.28)));
                swoosh   = bytes(makeSwoosh(1.6, 0.55));
                boom     = bytes(mix(sine(80, 35, 0.75, 0.55, 1.8), noiseBurst(0.60, 0.30, 0.15)));
                menuMusic = bytes(buildMenuMusic());
                gameMusic = bytes(buildGameMusic());
            } catch (Throwable t){ enabled = false; }
        }

        static float[] sine(double f0, double f1, double dur, double vol, double decay){
            int n = (int)(dur * RATE);
            float[] b = new float[n];
            double phase = 0;
            for (int i = 0; i < n; i++){
                double t = i / (double)RATE;
                double p = i / (double)n;
                double f = f0 + (f1 - f0) * p;
                phase += 2 * Math.PI * f / RATE;
                double attack = Math.min(1.0, t / 0.008);
                double release = Math.pow(1 - p, decay);
                b[i] = (float)(Math.sin(phase) * attack * release * vol);
            }
            return b;
        }

        static float[] chime(double freq, double dur, double vol){
            int n = (int)(dur * RATE);
            float[] b = new float[n];
            for (int i = 0; i < n; i++){
                double t = i / (double)RATE;
                double p = i / (double)n;
                double attack = Math.min(1.0, t / 0.006);
                double release = Math.pow(1 - p, 1.8);
                double s =
                    1.00 * Math.sin(2 * Math.PI * freq       * t) +
                    0.28 * Math.sin(2 * Math.PI * freq * 2.0 * t) +
                    0.08 * Math.sin(2 * Math.PI * freq * 3.0 * t);
                b[i] = (float)(s * attack * release * vol);
            }
            return b;
        }

        static float[] sweep(double f0, double f1, double dur, double vol, double decay){
            int n = (int)(dur * RATE);
            float[] b = new float[n];
            double phase = 0;
            for (int i = 0; i < n; i++){
                double t = i / (double)RATE;
                double p = i / (double)n;
                double f = f0 + (f1 - f0) * (1 - Math.pow(1 - p, 2));
                phase += 2 * Math.PI * f / RATE;
                double env = Math.min(1.0, t / 0.01) * Math.pow(1 - p, decay);
                b[i] = (float)(Math.sin(phase) * env * vol);
            }
            return b;
        }

        static float[] noiseBurst(double dur, double vol, double cutoff){
            int n = (int)(dur * RATE);
            float[] b = new float[n];
            double lp = 0;
            double alpha = Math.max(0.01, Math.min(0.9, cutoff * 4));
            for (int i = 0; i < n; i++){
                double p = i / (double)n;
                double raw = RNG.nextDouble() * 2 - 1;
                lp += alpha * (raw - lp);
                double env = Math.pow(1 - p, 2.2) * Math.min(1.0, i / (RATE * 0.005));
                b[i] = (float)(lp * env * vol);
            }
            return b;
        }

        static float[] makeSwoosh(double dur, double vol){
            int n = (int)(dur * RATE);
            float[] b = new float[n];
            double phase = 0;
            double lp = 0;
            for (int i = 0; i < n; i++){
                double p = i / (double)n;
                double f = 90 + p * p * 700;
                phase += 2 * Math.PI * f / RATE;
                double raw = RNG.nextDouble() * 2 - 1;
                lp += 0.06 * (raw - lp);
                double env = Math.sin(Math.PI * p) * Math.pow(1 - p, 0.4);
                b[i] = (float)((Math.sin(phase) * 0.55 + lp * 2.4) * env * vol);
            }
            return b;
        }

        static float[] reverb(float[] src, double delaySec, double decay){
            int delay = (int)(delaySec * RATE);
            float[] out = Arrays.copyOf(src, src.length + delay * 3);
            for (int i = 0; i < src.length; i++){
                double d1 = src[i] * decay;
                double d2 = src[i] * decay * decay;
                double d3 = src[i] * decay * decay * decay;
                if (i + delay     < out.length) out[i + delay]     += (float)d1;
                if (i + delay * 2 < out.length) out[i + delay * 2] += (float)d2;
                if (i + delay * 3 < out.length) out[i + delay * 3] += (float)d3;
            }
            float peak = 0.0001f;
            for (float v : out) if (Math.abs(v) > peak) peak = Math.abs(v);
            if (peak > 0.9f){
                float k = 0.9f / peak;
                for (int i = 0; i < out.length; i++) out[i] *= k;
            }
            return out;
        }

        static float[] concat(float[]... parts){
            int total = 0;
            for (float[] p : parts) total += p.length;
            float[] out = new float[total];
            int pos = 0;
            for (float[] p : parts){ System.arraycopy(p, 0, out, pos, p.length); pos += p.length; }
            return out;
        }

        static float[] mix(float[] a, float[] b){
            float[] out = new float[Math.max(a.length, b.length)];
            for (int i = 0; i < a.length; i++) out[i] += a[i];
            for (int i = 0; i < b.length; i++) out[i] += b[i];
            return out;
        }

        static void addAt(float[] dst, float[] src, int off){
            for (int i = 0; i < src.length && off + i < dst.length; i++) dst[off + i] += src[i];
        }

        static byte[] bytes(float[] s){
            byte[] out = new byte[s.length * 2];
            for (int i = 0; i < s.length; i++){
                float v = Math.max(-1f, Math.min(1f, s[i]));
                short sh = (short)(v * 32000);
                out[i*2]     = (byte)(sh & 0xFF);
                out[i*2 + 1] = (byte)((sh >> 8) & 0xFF);
            }
            return out;
        }

        static double freq(int midi){ return 440.0 * Math.pow(2, (midi - 69) / 12.0); }

        static float[] buildMenuMusic(){
            double bpm = 66;
            double beat = 60.0 / bpm;
            int beatSamples = (int)(beat * RATE);
            int bars = 4;
            int samplesPerBar = beatSamples * 4;
            float[] track = new float[samplesPerBar * bars];

            int[][] chords = {
                {57, 60, 64, 69},
                {53, 57, 60, 65},
                {60, 64, 67, 72},
                {55, 59, 62, 67}
            };
            int[] arpPattern = {0, 2, 3, 2, 1, 2, 3, 2};

            for (int bar = 0; bar < bars; bar++){
                int[] chord = chords[bar];
                int barStart = bar * samplesPerBar;

                for (int note : chord){
                    float[] p1 = pad(freq(note), samplesPerBar / (double)RATE, 0.05);
                    addAt(track, p1, barStart);
                    float[] p2 = pad(freq(note) * 1.003, samplesPerBar / (double)RATE, 0.04);
                    addAt(track, p2, barStart);
                }

                double eighth = beat / 2.0;
                int eighthSamples = (int)(eighth * RATE);
                for (int step = 0; step < 8; step++){
                    int midi = chord[arpPattern[step]] + 12;
                    int start = barStart + step * eighthSamples;
                    float[] note = chime(freq(midi), eighth * 1.1, 0.10);
                    addAt(track, note, start);
                }

                float[] bass = sine(freq(chord[0] - 12), freq(chord[0] - 12),
                    samplesPerBar / (double)RATE, 0.10, 0.6);
                addAt(track, bass, barStart);
            }
            return reverb(track, 0.28, 0.28);
        }

        static float[] buildGameMusic(){
            double bpm = 118;
            double beat = 60.0 / bpm;
            int beatSamples = (int)(beat * RATE);
            int bars = 4;
            int samplesPerBar = beatSamples * 4;
            float[] track = new float[samplesPerBar * bars];

            int[][] chords = {
                {57, 60, 64, 69},
                {53, 57, 60, 65},
                {60, 64, 67, 72},
                {55, 59, 62, 67}
            };
            int[] arpPattern = {0, 2, 3, 2, 1, 2, 3, 2};

            for (int bar = 0; bar < bars; bar++){
                int[] chord = chords[bar];
                int barStart = bar * samplesPerBar;

                double eighth = beat / 2.0;
                int eighthSamples = (int)(eighth * RATE);
                for (int step = 0; step < 8; step++){
                    int midi = chord[arpPattern[step]] + 12;
                    int start = barStart + step * eighthSamples;
                    float[] note = chime(freq(midi), eighth * 0.9, 0.09);
                    addAt(track, note, start);
                }

                float[] b1 = sine(freq(chord[0] - 12), freq(chord[0] - 12), beat * 1.7, 0.18, 1.4);
                addAt(track, b1, barStart);
                float[] b2 = sine(freq(chord[0] - 5), freq(chord[0] - 5), beat * 1.7, 0.14, 1.4);
                addAt(track, b2, barStart + beatSamples * 2);

                addAt(track, kick(0.18), barStart);
                addAt(track, kick(0.14), barStart + beatSamples * 2);

                for (int b = 0; b < 4; b++){
                    addAt(track, hat(0.04), barStart + b * beatSamples);
                }
            }
            return reverb(track, 0.18, 0.18);
        }

        static float[] pad(double freq, double dur, double vol){
            int n = (int)(dur * RATE);
            float[] b = new float[n];
            for (int i = 0; i < n; i++){
                double t = i / (double)RATE;
                double p = i / (double)n;
                double attack = Math.min(1.0, t / 0.25);
                double release = Math.min(1.0, (1 - p) / 0.25);
                double env = attack * release;
                double s =
                    1.00 * Math.sin(2 * Math.PI * freq       * t) +
                    0.35 * Math.sin(2 * Math.PI * freq * 2.0 * t) +
                    0.15 * Math.sin(2 * Math.PI * freq * 3.0 * t);
                b[i] = (float)(s * env * vol);
            }
            return b;
        }

        static float[] kick(double vol){
            int n = (int)(0.14 * RATE);
            float[] b = new float[n];
            double phase = 0;
            for (int i = 0; i < n; i++){
                double p = i / (double)n;
                double f = 90 + 70 * Math.pow(1 - p, 3);
                phase += 2 * Math.PI * f / RATE;
                double env = Math.pow(1 - p, 2.4);
                b[i] = (float)(Math.sin(phase) * env * vol);
            }
            return b;
        }

        static float[] hat(double vol){
            int n = (int)(0.045 * RATE);
            float[] b = new float[n];
            double lp = 0;
            for (int i = 0; i < n; i++){
                double p = i / (double)n;
                double raw = RNG.nextDouble() * 2 - 1;
                lp += 0.5 * (raw - lp);
                double env = Math.pow(1 - p, 2.5);
                b[i] = (float)(lp * env * vol);
            }
            return b;
        }

        static void play(final byte[] data){
            if (!enabled || data == null) return;
            Thread t = new Thread(() -> {
                try {
                    Clip c = AudioSystem.getClip();
                    c.open(FMT, data, 0, data.length);
                    c.addLineListener(ev -> { if (ev.getType() == LineEvent.Type.STOP) c.close(); });
                    c.start();
                } catch (Throwable ignored){}
            });
            t.setDaemon(true);
            t.start();
        }

        static synchronized void playMusic(String track){
            currentTrack = track;
            if (!enabled) return;
            stopMusic();
            byte[] data = track.equals("game") ? gameMusic : menuMusic;
            if (data == null) return;
            try {
                musicClip = AudioSystem.getClip();
                musicClip.open(FMT, data, 0, data.length);
                try {
                    FloatControl g = (FloatControl)musicClip.getControl(FloatControl.Type.MASTER_GAIN);
                    g.setValue(Math.max(g.getMinimum(), -9f));
                } catch (Throwable ignored){}
                musicClip.loop(Clip.LOOP_CONTINUOUSLY);
            } catch (Throwable t){ musicClip = null; }
        }

        static synchronized void stopMusic(){
            if (musicClip != null){
                try { musicClip.stop(); musicClip.close(); } catch (Throwable ignored){}
                musicClip = null;
            }
        }

        static void setEnabled(boolean on){
            enabled = on;
            if (!on) stopMusic();
            else playMusic(currentTrack);
        }
    }

    // ============================================================
    // MAIN
    // ============================================================
    public static void main(String[] args){
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
            catch (Exception ignored){}

            JFrame f = new JFrame("ASTRANUM - Space  Adventure");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.setLayout(new BorderLayout());

            ASTRANUM game = new ASTRANUM(f);
            f.add(game.topPanel, BorderLayout.NORTH);
            f.add(game.bottomPanel, BorderLayout.SOUTH);

            JLayeredPane lp = new JLayeredPane();
            lp.setPreferredSize(new Dimension(GW,GH));
            game.setBounds(0,0,GW,GH);
            lp.add(game, JLayeredPane.DEFAULT_LAYER);

            JPanel revive = game.createRevivePanel();
            revive.setBounds(150,70,800,500);
            revive.setVisible(false);
            lp.add(revive, JLayeredPane.PALETTE_LAYER);

            game.storyCollection.setBounds(0,0,GW,GH);
            game.storyCollection.setVisible(false);
            lp.add(game.storyCollection, JLayeredPane.PALETTE_LAYER + 2);

            game.astronautDialogue.setBounds(190,440,720,190);
            game.astronautDialogue.setVisible(false);
            lp.add(game.astronautDialogue, JLayeredPane.POPUP_LAYER);

            game.garagePanel.setBounds(0,0,GW,GH);
            game.garagePanel.setVisible(false);
            lp.add(game.garagePanel, JLayeredPane.PALETTE_LAYER + 1);

            JPanel viewport = new JPanel(new GridBagLayout());
            viewport.setBackground(Color.BLACK);
            viewport.add(lp);
            f.add(viewport, BorderLayout.CENTER);
            f.pack();
            f.setLocationRelativeTo(null);
            f.setResizable(false);
            f.setVisible(true);
            game.requestFocusInWindow();
        });
    }
}
