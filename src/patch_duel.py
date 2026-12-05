#!/usr/bin/env python3
"""
ASTRANUM - Versus SPACE DUEL patch.
Best of 3 rounds, no bosses, 3 hearts per round, 1.5 s invulnerability,
four power-ups, countdown, round-winner and galactic-champion screens.
Solo and Co-op behaviour is unchanged.

Usage (run from the folder that contains ASTRANUM.java):
    python patch_duel.py
    python patch_duel.py path/to/ASTRANUM.java
"""
import re, sys, shutil

PATH = sys.argv[1] if len(sys.argv) > 1 else "ASTRANUM.java"


def fail(msg):
    sys.exit("PATCH FAILED: " + msg + "\nNothing was written.")


raw = open(PATH, "rb").read()
try:
    text, enc = raw.decode("utf-8"), "utf-8"
except UnicodeDecodeError:
    text, enc = raw.decode("cp1252"), "cp1252"
crlf = "\r\n" in text
src = text.replace("\r\n", "\n")

if "VS_BEST_OF" in src:
    fail("this file already contains the duel patch")
brace_before = src.count("{") - src.count("}")


# ---------------------------------------------------------------- helpers
def sub(old, new):
    """Whitespace-tolerant replace. The old text must occur exactly once."""
    global src
    pat = r"\s+".join(re.escape(t) for t in old.split())
    found = list(re.finditer(pat, src))
    if len(found) != 1:
        fail("expected 1 match, found %d for:\n%s" % (len(found), old[:160]))
    m = found[0]
    src = src[:m.start()] + new + src[m.end():]


def method_span(sig):
    key = sig.strip()
    if src.count(key) != 1:
        fail("method signature not unique or missing: " + key)
    i = src.index(key)
    start = src.rfind("\n", 0, i) + 1
    j = src.index("{", i)
    depth = 0
    while True:
        c = src[j]
        if c == "{":
            depth += 1
        elif c == "}":
            depth -= 1
            if depth == 0:
                break
        j += 1
    end = j + 1
    if end < len(src) and src[end] == "\n":
        end += 1
    return start, end


def replace_method(sig, new):
    global src
    s, e = method_span(sig)
    src = src[:s] + new.strip("\n") + "\n\n" + src[e:]


# ================================================================ CONSTANTS + FIELDS
sub("static final int VS_TOP = 92, VS_SPEED = 6, VS_COOLDOWN = 18;",
    r'''static final int VS_TOP = 92, VS_SPEED = 6, VS_COOLDOWN = 18;
    static final int VS_HEARTS = 3, VS_BEST_OF = 3, VS_WIN_ROUNDS = 2;
    static final int VS_INVULN = 94;      // about 1.5 s at roughly 62 frames per second
    static final int VS_KO_FRAMES = 90;   // knockout freeze before the round-winner screen
    static final int VS_COUNTDOWN = 220;  // 3, 2, 1, GO!
    static final int VS_BULLET = 16;
    static final String[] VS_PU = {"SHIELD", "SPEED", "DOUBLE", "STAR"};''')

sub("int vsWinner, vsBossKiller, vsRounds1, vsRounds2;",
    r'''int vsWinner, vsBossKiller, vsRounds1, vsRounds2;
    int vsRound, vsRoundWinner, vsKO, vsMatchFrames, vsPuCursor, vsPups1, vsPups2;
    final int[] vsPlanetOrder = new int[VS_BEST_OF];''')

# ================================================================ FLOW
sub("startLevel(fromLevel);",
    "if (mode==Mode.VERSUS) startVersusMatch(); else startLevel(fromLevel);")

sub("applyRepairKit();",
    "if (mode != Mode.VERSUS) applyRepairKit();")

sub("void advanceLevelComplete(){\n        if (astronautDialogue.isPlaying()) return;",
    "void advanceLevelComplete(){\n        if (astronautDialogue.isPlaying()) return;\n"
    "        if (mode==Mode.VERSUS){ vsAdvance(); return; }")

sub("void advanceVictory(){\n        if (astronautDialogue.isPlaying()) return;",
    "void advanceVictory(){\n        if (astronautDialogue.isPlaying()) return;\n"
    "        if (mode==Mode.VERSUS){ startGame(1); return; }   // ENTER on the champion screen = rematch")

sub("void drawLevelComplete(Graphics2D g2){",
    "void drawLevelComplete(Graphics2D g2){\n"
    "        if (mode==Mode.VERSUS){ drawVersusRoundWinner(g2); return; }")

sub("case LEVEL_INTRO: if (!astronautDialogue.isPlaying()) drawLevelBanner(g2); break;",
    "case LEVEL_INTRO:\n"
    "                if (!astronautDialogue.isPlaying()){\n"
    "                    if (mode==Mode.VERSUS) drawVersusCountdown(g2); else drawLevelBanner(g2);\n"
    "                }\n"
    "                break;")

sub("void updateGame(){",
    "void updateGame(){\n        if (mode==Mode.VERSUS){ updateVersusFrame(); return; }")

sub("levelIntroTimer++;\n        updateBackdrop(3.0);",
    "if (mode==Mode.VERSUS){ updateVersusCountdown(); return; }\n"
    "        levelIntroTimer++;\n        updateBackdrop(3.0);")

# ================================================================ MOVEMENT (Versus horizontal speed)
sub("if (mode==Mode.VERSUS) p1X = Math.max(12, Math.min(GW-PW-12, p1X + (p1Right?VS_SPEED:0) - (p1Left?VS_SPEED:0)));",
    "if (mode==Mode.VERSUS) p1X = vsClampX(p1X + ((p1Right?1:0)-(p1Left?1:0))*vsSpeed(1));")
sub("if (mode==Mode.VERSUS) p2X = Math.max(12, Math.min(GW-PW-12, p2X + (p2Right?VS_SPEED:0) - (p2Left?VS_SPEED:0)));",
    "if (mode==Mode.VERSUS) p2X = vsClampX(p2X + ((p2Right?1:0)-(p2Left?1:0))*vsSpeed(2));")

# ================================================================ SPAWNING / POWER-UPS
sub("int aDelay = level==1 ? 95 : Math.max(20, 68-level*7);",
    "int aDelay = mode==Mode.VERSUS ? 75 : (level==1 ? 95 : Math.max(20, 68-level*7));")

sub("String t = types[rnd.nextInt(types.length)];",
    "String t = mode==Mode.VERSUS ? VS_PU[vsPuCursor++ % VS_PU.length] : types[rnd.nextInt(types.length)];")

sub("case \"DOUBLE\": return new Color(255,215,0);",
    "case \"DOUBLE\": return new Color(255,215,0);\n"
    "            case \"STAR\": return new Color(255,240,140);")

sub("case \"DOUBLE\": l=\"2X\"; break;",
    "case \"DOUBLE\": l=\"2X\"; break;\n                case \"STAR\": l=\"+\"; break;")

sub("void activatePowerUp(int who, String type){\n        SoundFX.play(SoundFX.powerup);",
    "void activatePowerUp(int who, String type){\n        SoundFX.play(SoundFX.powerup);\n"
    "        if (mode==Mode.VERSUS){ vsActivatePowerUp(who, type); return; }")

# ================================================================ COLLISIONS / SCORING
sub("boolean speedBoost = (who==1)?sp1:sp2;",
    "boolean speedBoost = mode!=Mode.VERSUS && ((who==1)?sp1:sp2);   // Versus speed boost is movement only")

sub("if (who==1){ addScore1(50); levelProgress++; vsStars1++; }\n"
    "                    else { addScore2(50); levelProgress2++; vsStars2++; }",
    "if (who==1){ addScore1(50); vsStars1++; }\n"
    "                    else { addScore2(50); vsStars2++; }")

sub("if (who==1){ addScore1(150); levelProgress+=3; vsCrystals1++; }\n"
    "                    else { addScore2(150); levelProgress2+=3; vsCrystals2++; }",
    "if (who==1){ addScore1(150); vsCrystals1++; }\n"
    "                    else { addScore2(150); vsCrystals2++; }")

sub("void addScore1(int a){ if (db1) a*=2; score+=a; if (score>highScore) highScore=score; }",
    "void addScore1(int a){ if (db1 && mode!=Mode.VERSUS) a*=2; score+=a; if (score>highScore) highScore=score; }")
sub("void addScore2(int a){ if (db2) a*=2; score2+=a; }",
    "void addScore2(int a){ if (db2 && mode!=Mode.VERSUS) a*=2; score2+=a; }")

sub("if (sh1T>0) sh1T--; else sh1=false;",
    "if (sh1T>0) sh1T--; else sh1=false;")  # anchor check only; no change

sub("if (activeBoss!=null) return;",
    "if (mode==Mode.VERSUS) return;             // Versus has no bosses\n        if (activeBoss!=null) return;")

sub("void crash(int who){\n        if (state != State.PLAYING) return;",
    "void crash(int who){\n        if (state != State.PLAYING) return;\n"
    "        if (mode==Mode.VERSUS){ vsHazardHit(who); return; }")

# ================================================================ MODE SELECT TEXT
sub("Same planets and bosses, but you can shoot each other!",
    "Best of 3 space duel: shoot your rival, grab power-ups, win 2 rounds.")

# ================================================================ REPLACED VERSUS METHODS
replace_method("void shootVersus(int who){", r'''
    void shootVersus(int who){
        int px = who==1 ? p1X : p2X, py = who==1 ? p1Y : p2Y;
        int rx = who==1 ? p2X : p1X, ry = who==1 ? p2Y : p1Y;
        double cx = px + PW/2.0, cy = py + PH/2.0;
        double tx = rx + PW/2.0, ty = ry + PH/2.0;
        double dx = tx - cx, dy = ty - cy, dist = Math.hypot(dx, dy);
        // Always aim at the rival so shots connect regardless of positions.
        double ux = dist > 1 ? dx/dist : 1, uy = dist > 1 ? dy/dist : 0;
        boolean dbl = who==1 ? db1 : db2;
        int count = dbl ? 2 : 1;
        for (int i = 0; i < count; i++){
            double side = count == 1 ? 0 : (i == 0 ? -9 : 9);   // Double Laser: two parallel shots
            double ox = -uy * side, oy = ux * side;
            double sx = cx + ux*34 + ox - 13, sy = cy + uy*34 + oy - 3;
            bullets.add(new Bullet(sx, sy, who, ux*VS_BULLET, uy*VS_BULLET, vsColor(who)));
        }
        if (who==1){ fireCooldown1 = VS_COOLDOWN; vsShots1 += count; }
        else       { fireCooldown2 = VS_COOLDOWN; vsShots2 += count; }
        if ((shotCount++ & 1) == 0) SoundFX.play(SoundFX.laser);
    }
''')

replace_method("void versusHit(int attacker,int victim,double hx,double hy){", r'''
    void versusHit(int attacker,int victim,double hx,double hy){
        if (state != State.PLAYING || vsKO > 0) return;
        burst(hx, hy, vsColor(attacker), 14, 5);
        burst(hx, hy, Color.WHITE, 5, 3);
        int inv = victim==1 ? inv1 : inv2;
        if (inv > 0){ SoundFX.play(SoundFX.hit); return; }   // invulnerable: no double damage
        double vx = (victim==1 ? p1X : p2X) + PW/2.0, vy = (victim==1 ? p1Y : p2Y) + PH/2.0;
        if (vsShieldAbsorb(victim, vx, vy)) return;
        vsLoseHeart(victim, attacker, vx, vy, "-1 HEART");
    }
''')

replace_method("void resetVersusStats(){", r'''
    void resetVersusStats(){
        vsWinner = vsBossKiller = vsRounds1 = vsRounds2 = 0;
        vsRound = vsRoundWinner = vsKO = vsMatchFrames = vsPups1 = vsPups2 = 0;
        vsDmg1 = vsDmg2 = vsBoss1 = vsBoss2 = vsShots1 = vsShots2 = vsHits1 = vsHits2 = 0;
        vsStars1 = vsStars2 = vsCrystals1 = vsCrystals2 = vsFlash1 = vsFlash2 = 0;
        vsFx.clear();
    }
''')

replace_method("void drawVersusHUD(Graphics2D g2){", r'''
    void drawVersusHUD(Graphics2D g2){
        drawVersusPanel(g2, 10, 1);
        drawVersusPanel(g2, GW-370, 2);
        drawVersusCenter(g2);
        if (vsKO > 0){
            g2.setFont(new Font("Arial",Font.BOLD,64));
            g2.setColor(new Color(255,70,70));
            drawCentered(g2, "KNOCKOUT!", 150);
        }
        if (messageTimer>0 && state!=State.LEVEL_INTRO){
            g2.setFont(new Font("Arial",Font.BOLD,20));
            int tw = g2.getFontMetrics().stringWidth(message);
            g2.setColor(new Color(0,0,0,180));
            g2.drawString(message,(GW-tw)/2+2, GH-28);
            g2.setColor(Color.YELLOW);
            g2.drawString(message,(GW-tw)/2, GH-30);
        }
    }
''')

replace_method("void drawVersusPanel(Graphics2D g2,int x,int who){", r'''
    void drawVersusPanel(Graphics2D g2,int x,int who){
        int y=8, w=360, h=74;
        Color c = vsColor(who);
        hudPanel(g2,x,y,w,h);
        g2.setColor(new Color(c.getRed(),c.getGreen(),c.getBlue(),235));
        g2.setStroke(new BasicStroke(3f));
        g2.drawRoundRect(x,y,w,h,18,18);
        g2.setStroke(new BasicStroke(1f));

        int hearts = who==1 ? lives : lives2;
        boolean alive = who==1 ? p1Alive : p2Alive;
        for (int i=0;i<VS_HEARTS;i++) drawHeart(g2, x+14+i*28, y+8, 20, alive && i<hearts);
        drawVersusPowerChips(g2, x+112, y+9, who);

        int wins = who==1 ? vsRounds1 : vsRounds2;
        for (int i=0;i<VS_WIN_ROUNDS;i++){
            int px = x+w-14-(VS_WIN_ROUNDS-i)*16;
            g2.setColor(i<wins ? c : new Color(255,255,255,40));
            g2.fillOval(px, y+10, 12, 12);
        }

        g2.setFont(new Font("Arial",Font.BOLD,15));
        g2.setColor(c);
        g2.drawString(vsFit(g2, who==1 ? p1Name : p2Name, 200), x+14, y+50);
        g2.setFont(new Font("Arial",Font.PLAIN,13));
        g2.setColor(new Color(200,220,255));
        int pts = who==1 ? score : score2;
        g2.drawString("Points: "+pts, x+14, y+66);
    }
''')

replace_method("void drawVersusPowerChips(Graphics2D g2,int x,int y,int who){", r'''
    void drawVersusPowerChips(Graphics2D g2,int x,int y,int who){
        String[] names = {"S", ">>", "2L"};
        boolean[] on = who==1 ? new boolean[]{sh1, sp1, db1} : new boolean[]{sh2, sp2, db2};
        Color[] col = {powerColor("SHIELD"), powerColor("SPEED"), powerColor("DOUBLE")};
        g2.setFont(new Font("Arial",Font.BOLD,11));
        FontMetrics fm = g2.getFontMetrics();
        int cx = x;
        for (int i=0;i<names.length;i++){
            if (!on[i]) continue;
            g2.setColor(new Color(col[i].getRed(),col[i].getGreen(),col[i].getBlue(),210));
            g2.fillRoundRect(cx,y,30,18,8,8);
            g2.setColor(Color.WHITE);
            g2.drawString(names[i], cx+(30-fm.stringWidth(names[i]))/2, y+13);
            cx += 34;
        }
    }
''')

replace_method("void drawVersusMarks(Graphics2D g2){", r'''
    void drawVersusMarks(Graphics2D g2){
        for (int who=1; who<=2; who++){
            boolean alive = who==1 ? p1Alive : p2Alive;
            if (!alive) continue;
            int px = who==1 ? p1X : p2X, py = who==1 ? p1Y : p2Y;
            int inv = who==1 ? inv1 : inv2;
            Color c = vsColor(who);

            g2.setColor(new Color(c.getRed(),c.getGreen(),c.getBlue(),110));
            g2.setStroke(new BasicStroke(2f));
            g2.drawOval(px-10,py-8,PW+20,PH+16);
            g2.setStroke(new BasicStroke(1f));

            if (inv > 0){                     // invulnerability: pulsing energy bubble
                double pulse = 0.5 + 0.5*Math.sin(frameCount*0.4);
                g2.setColor(new Color(120,240,255,60+(int)(60*pulse)));
                g2.fillOval(px-16,py-14,PW+32,PH+28);
                g2.setColor(new Color(160,250,255,150+(int)(90*pulse)));
                g2.setStroke(new BasicStroke(3f));
                g2.drawOval(px-16,py-14,PW+32,PH+28);
                g2.setStroke(new BasicStroke(1f));
            }

            int flash = who==1 ? vsFlash1 : vsFlash2;
            if (flash>0){
                g2.setColor(new Color(255,50,50,Math.min(150,flash*7)));
                g2.fillOval(px-14,py-12,PW+28,PH+24);
            }

            g2.setFont(new Font("Arial",Font.BOLD,12));
            String tag = vsFit(g2, who==1 ? p1Name : p2Name, 90);
            int tw = g2.getFontMetrics().stringWidth(tag);
            int cx = px+PW/2, ty = py+PH+12;
            g2.setColor(c);
            g2.fillPolygon(new int[]{cx-5,cx+5,cx}, new int[]{ty-1,ty-1,ty-8}, 3);
            g2.setColor(new Color(0,0,20,175));
            g2.fillRoundRect(cx-tw/2-8,ty,tw+16,18,12,12);
            g2.setColor(c);
            g2.drawRoundRect(cx-tw/2-8,ty,tw+16,18,12,12);
            g2.drawString(tag, cx-tw/2, ty+13);
        }
        for (VsFx f : vsFx) f.draw(g2);
    }
''')

replace_method("void drawVersusVictory(Graphics2D g2){", r'''
    void drawVersusVictory(Graphics2D g2){
        int cx = GW/2, c1 = cx-260, c2 = cx+260;
        Color wc = vsColor(vsWinner);
        g2.setColor(new Color(0,0,30,215));
        g2.fillRect(0,0,GW,GH);
        g2.setPaint(new GradientPaint(0,70,new Color(255,245,190),0,130,new Color(255,170,40)));
        g2.setFont(new Font("Arial",Font.BOLD,58));
        drawCentered(g2, "GALACTIC CHAMPION", 118);
        g2.setFont(new Font("Arial",Font.BOLD,34));
        g2.setColor(wc);
        drawCentered(g2, vsFit(g2, vsName(vsWinner), 700), 170);
        g2.setFont(new Font("Arial",Font.PLAIN,18));
        g2.setColor(new Color(200,220,255));
        drawCentered(g2, "Best-of-" + VS_BEST_OF + " match:  " + vsRounds1 + " - " + vsRounds2, 205);

        g2.setFont(new Font("Arial",Font.BOLD,22));
        g2.setColor(VS_C1);
        drawCentered2(g2, vsFit(g2, p1Name, 230), c1-120, 240, 266);
        g2.setColor(VS_C2);
        drawCentered2(g2, vsFit(g2, p2Name, 230), c2-120, 240, 266);

        g2.setColor(new Color(10,20,60,200));
        g2.fillRoundRect(cx-430,278,860,240,20,20);
        g2.setColor(new Color(90,215,255,200));
        g2.drawRoundRect(cx-430,278,860,240,20,20);

        String[] labels = {"Rounds won","Points","Shots hit","Accuracy","Stars","Crystals","Power-ups"};
        String[] a = {""+vsRounds1, ""+score, ""+vsHits1,
                      vsShots1>0 ? (100*vsHits1/vsShots1)+"%" : "-",
                      ""+vsStars1, ""+vsCrystals1, ""+vsPups1};
        String[] b = {""+vsRounds2, ""+score2, ""+vsHits2,
                      vsShots2>0 ? (100*vsHits2/vsShots2)+"%" : "-",
                      ""+vsStars2, ""+vsCrystals2, ""+vsPups2};
        for (int i=0;i<labels.length;i++){
            int y = 306 + i*30;
            g2.setFont(new Font("Arial",Font.PLAIN,16));
            g2.setColor(new Color(185,205,240));
            drawCentered(g2, labels[i], y);
            g2.setFont(new Font("Arial",Font.BOLD,22));
            g2.setColor(VS_C1);
            drawCentered2(g2, a[i], c1-120, 240, y);
            g2.setColor(VS_C2);
            drawCentered2(g2, b[i], c2-120, 240, y);
        }
        g2.setFont(new Font("Arial",Font.PLAIN,16));
        g2.setColor(new Color(185,205,240));
        drawCentered(g2, "Match time " + vsFormatTime(vsMatchFrames), 548);
        g2.setColor(Color.CYAN);
        g2.setFont(new Font("Arial",Font.BOLD,20));
        drawCentered(g2, "ENTER = rematch      ESC = main menu", 585);
    }
''')

# ================================================================ NEW VERSUS ENGINE (inserted before COLLISIONS)
NEW_BLOCK = r'''// ============================================================
    // VERSUS SPACE DUEL  (best of 3, pilot vs pilot, no bosses, no story)
    // ============================================================
    int vsSpeed(int who){ boolean boost = who==1 ? sp1 : sp2; return boost ? VS_SPEED + 4 : VS_SPEED; }
    int vsClampX(int x){ return Math.max(12, Math.min(GW-PW-12, x)); }
    String vsFormatTime(long frames){
        long sec = frames * 16L / 1000L;
        return String.format("%02d:%02d", sec/60, sec%60);
    }

    void startVersusMatch(){
        resetVersusStats();
        vsRound = 0; vsRounds1 = 0; vsRounds2 = 0; vsWinner = 0;
        vsPuCursor = rnd.nextInt(VS_PU.length);
        ArrayList<Integer> order = new ArrayList<>();
        for (int i = 1; i <= MAX_LEVEL; i++) order.add(i);
        Collections.shuffle(order, rnd);
        for (int i = 0; i < VS_BEST_OF; i++) vsPlanetOrder[i] = order.get(i);
        score = 0; score2 = 0;
        startVersusRound();
    }

    void startVersusRound(){
        vsRound++;
        vsKO = 0;
        startLevel(vsPlanetOrder[vsRound-1]);          // planet background for this round
        lives = VS_HEARTS; lives2 = VS_HEARTS;          // every round starts with full hearts
        p1Alive = true; p2Alive = true;
        inv1 = 0; inv2 = 0;
        sh1 = mg1 = sp1 = db1 = sh2 = mg2 = sp2 = db2 = false;
        sh1T = mg1T = sp1T = db1T = sh2T = mg2T = sp2T = db2T = 0;
        p1Firing = false; p2Firing = false;
        bullets.clear(); vsFx.clear();
    }

    void updateVersusCountdown(){
        levelIntroTimer++;
        updateBackdrop(1.0);
        p1X = 140; p1Y = GH/2 - 60;
        p2X = GW - 200; p2Y = GH/2 + 20;
        v1Y = 0; v2Y = 0;
        int t = levelIntroTimer;
        if (t == 1 || t == 60 || t == 120) SoundFX.play(SoundFX.tick);
        if (t == 180) SoundFX.play(SoundFX.levelUp);
        if (t >= VS_COUNTDOWN){
            state = State.PLAYING;
            setMsg("GO! SPACE / ENTER to fire", 120);
        }
    }

    void updateVersusFrame(){
        if (vsKO > 0){                      // knockout freeze: explosion plays, then the round is decided
            vsKO--;
            updateBackdrop(1.5);
            updateParticles();
            for (Explosion ex : explosions) ex.life--;
            explosions.removeIf(ex -> ex.life <= 0);
            for (VsFx f : vsFx) f.life--;
            vsFx.removeIf(f -> f.life <= 0);
            if (vsKO == 0) vsFinishRound();
            return;
        }
        vsMatchFrames++;
        updatePlayer();
        updateObjects();
        spawnObjects();
        updateVersusCombat();
        if (state != State.PLAYING || vsKO > 0) return;
        checkCollisions();
        if (state != State.PLAYING || vsKO > 0) return;
        updateTimers();
        if (inv1 > 0) inv1--;
        if (inv2 > 0) inv2--;
        if (frameCount % 2 == 0){ addTrail(p1X,p1Y,1); if (p2Alive) addTrail(p2X,p2Y,2); }
        updateParticles();
        for (VsFx f : vsFx) f.life--;
        vsFx.removeIf(f -> f.life <= 0);
        if (vsFlash1 > 0) vsFlash1--;
        if (vsFlash2 > 0) vsFlash2--;
    }

    void updateVersusCombat(){
        if (fireCooldown1 > 0) fireCooldown1--;
        if (fireCooldown2 > 0) fireCooldown2--;
        if (p1Firing && p1Alive && fireCooldown1 <= 0) shootVersus(1);
        if (p2Firing && p2Alive && fireCooldown2 <= 0) shootVersus(2);
        for (int i = bullets.size() - 1; i >= 0; i--){
            if (i >= bullets.size()) continue;
            Bullet b = bullets.get(i);
            b.update();
            Rectangle bounds = b.bounds();
            if (bulletHitsRival(b, bounds)){ bullets.remove(i); continue; }
            boolean spent = false;
            for (int a = asteroids.size() - 1; a >= 0; a--){
                Asteroid as = asteroids.get(a);
                if (!bounds.intersects(as.bounds())) continue;
                burst(as.x + as.size/2.0, as.y + as.size/2.0, new Color(255,190,80), 12, 4);
                asteroids.remove(a);
                SoundFX.play(SoundFX.pop);
                addScoreFor(b.owner, 25);
                spent = true;
                break;
            }
            if (spent || b.x > GW+40 || b.x < -60 || b.y < -40 || b.y > GH+40) bullets.remove(i);
        }
    }

    void vsLoseHeart(int victim, int attacker, double x, double y, String label){
        Color ac = attacker == 0 ? Color.WHITE : vsColor(attacker);
        if (victim==1) lives = Math.max(0, lives-1); else lives2 = Math.max(0, lives2-1);
        int remaining = victim==1 ? lives : lives2;
        if (attacker == 1) vsDmg1++; else if (attacker == 2) vsDmg2++;
        if (attacker != 0) addScoreFor(attacker, 100);
        if (victim==1) vsFlash1 = 24; else vsFlash2 = 24;
        explosions.add(new Explosion((int)x, (int)y));
        vsFx.add(new VsFx(x, y, ac, label));
        shake = Math.max(shake, 10);
        SoundFX.play(SoundFX.crash);
        if (remaining <= 0){ vsKnockout(victim); return; }
        if (victim==1) inv1 = VS_INVULN; else inv2 = VS_INVULN;
        setMsg(vsName(victim) + ": " + remaining + " HEART" + (remaining==1 ? "" : "S") + " LEFT", 100);
    }

    boolean vsShieldAbsorb(int victim, double x, double y){
        boolean on = victim==1 ? sh1 : sh2;
        if (!on) return false;
        if (victim==1){ sh1 = false; sh1T = 0; inv1 = VS_INVULN; }
        else          { sh2 = false; sh2T = 0; inv2 = VS_INVULN; }
        vsFx.add(new VsFx(x, y, new Color(120,240,255), "SHIELD!"));
        burst(x, y, new Color(120,240,255), 18, 6);
        setMsg(vsName(victim) + "'S SHIELD BLOCKED IT!", 80);
        SoundFX.play(SoundFX.hit);
        return true;
    }

    void vsHazardHit(int who){
        if (state != State.PLAYING || vsKO > 0) return;
        int cx = (who==1 ? p1X : p2X) + PW/2, cy = (who==1 ? p1Y : p2Y) + PH/2;
        vsClearNear(who);
        if (vsShieldAbsorb(who, cx, cy)) return;
        vsLoseHeart(who, 0, cx, cy, "-1 HEART");
    }

    void vsClearNear(int who){
        final int px = who==1 ? p1X : p2X, py = who==1 ? p1Y : p2Y;
        asteroids.removeIf(a -> Math.abs(a.x - px) < 200 && Math.abs(a.y - py) < 120);
        comets.removeIf(c -> Math.abs(c.x - px) < 200 && Math.abs(c.y - py) < 120);
    }

    void vsKnockout(int loser){
        if (vsKO > 0) return;
        vsRoundWinner = loser == 1 ? 2 : 1;
        if (loser == 1) p1Alive = false; else p2Alive = false;
        int lx = (loser==1 ? p1X : p2X) + PW/2, ly = (loser==1 ? p1Y : p2Y) + PH/2;
        for (int i = 0; i < 4; i++) explosions.add(new Explosion(lx + rnd.nextInt(60) - 30, ly + rnd.nextInt(40) - 20));
        burst(lx, ly, vsColor(vsRoundWinner), 60, 9);
        burst(lx, ly, Color.WHITE, 30, 6);
        shake = 22;
        flashAlpha = 120;
        SoundFX.play(SoundFX.gameOver);
        setMsg(vsName(vsRoundWinner) + " WINS THE ROUND!", VS_KO_FRAMES);
        vsKO = VS_KO_FRAMES;
    }

    void vsFinishRound(){
        if (vsRoundWinner == 1){ vsRounds1++; awardCoins(COINS_PER_LEVEL); }
        else                   { vsRounds2++; }
        clearObjects();
        pendingStory = null;
        levelAnnounce = false;
        resultFrame = 0;
        state = State.LEVEL_COMPLETE;
        SoundFX.playMusic("celebrate");
    }

    void vsAdvance(){
        if (vsRounds1 >= VS_WIN_ROUNDS || vsRounds2 >= VS_WIN_ROUNDS || vsRound >= VS_BEST_OF){
            vsWinner = vsRounds1 > vsRounds2 ? 1 : (vsRounds2 > vsRounds1 ? 2 : vsRoundWinner);
            resultFrame = 0;
            state = State.VICTORY;
            SoundFX.playMusic("victory");
            return;
        }
        startVersusRound();
    }

    void vsActivatePowerUp(int who, String type){
        if (who==1) vsPups1++; else vsPups2++;
        String name = vsName(who);
        switch (type){
            case "SHIELD":
                if (who==1){ sh1 = true; sh1T = 600; } else { sh2 = true; sh2T = 600; }
                setMsg(name + ": ENERGY SHIELD READY", 90);
                break;
            case "SPEED":
                if (who==1){ sp1 = true; sp1T = 360; } else { sp2 = true; sp2T = 360; }
                setMsg(name + ": SPEED BOOST!", 90);
                break;
            case "DOUBLE":
                if (who==1){ db1 = true; db1T = 420; } else { db2 = true; db2T = 420; }
                setMsg(name + ": DOUBLE LASER!", 90);
                break;
            case "STAR":
                addScoreFor(who, 300);
                setMsg(name + ": STAR BONUS +300 POINTS", 90);
                break;
            default: break;
        }
    }

    void drawVersusCenter(Graphics2D g2){
        int w = 260, h = 74, x = (GW-w)/2, y = 8;
        hudPanel(g2, x, y, w, h);
        g2.setFont(new Font("Arial",Font.BOLD,12));
        g2.setColor(new Color(255,215,0));
        drawCentered2(g2, "ROUND " + vsRound + " OF " + VS_BEST_OF, x, w, y+20);
        g2.setFont(new Font("Arial",Font.BOLD,26));
        g2.setColor(VS_C1);
        g2.drawString("" + vsRounds1, x + w/2 - 60, y+50);
        g2.setColor(Color.WHITE);
        drawCentered2(g2, "-", x, w, y+50);
        g2.setColor(VS_C2);
        g2.drawString("" + vsRounds2, x + w/2 + 46, y+50);
        g2.setFont(new Font("Arial",Font.PLAIN,12));
        g2.setColor(new Color(200,220,255));
        drawCentered2(g2, vsFormatTime(vsMatchFrames), x, w, y+68);
    }

    void drawVersusCountdown(Graphics2D g2){
        int t = levelIntroTimer;
        String big = t < 60 ? "3" : t < 120 ? "2" : t < 180 ? "1" : "GO!";
        float a = t >= 180 ? 1f : Math.max(0.2f, 1f - (t % 60) / 70f);
        g2.setColor(new Color(0,0,20,120));
        g2.fillRect(0, GH/2-120, GW, 240);
        Composite old = g2.getComposite();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1f, a)));
        g2.setFont(new Font("Arial",Font.BOLD,140));
        g2.setColor(big.equals("GO!") ? new Color(120,255,160) : Color.WHITE);
        drawCentered(g2, big, GH/2+40);
        g2.setComposite(old);
        g2.setFont(new Font("Arial",Font.BOLD,22));
        g2.setColor(new Color(255,215,0));
        drawCentered(g2, "ROUND " + vsRound + " OF " + VS_BEST_OF + "  -  " + PLANETS[level-1], GH/2-70);
        g2.setFont(new Font("Arial",Font.PLAIN,16));
        g2.setColor(new Color(200,220,255));
        drawCentered(g2, "P1: W/S/A/D + SPACE        P2: ARROWS + ENTER", GH/2+110);
    }

    void drawVersusRoundWinner(Graphics2D g2){
        float alpha = Math.min(1f, resultFrame / 25f);
        Composite old = g2.getComposite();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g2.setColor(new Color(0,0,30,200));
        g2.fillRect(0,0,GW,GH);
        Color wc = vsColor(vsRoundWinner);
        g2.setFont(new Font("Arial",Font.BOLD,22));
        g2.setColor(new Color(200,220,255));
        drawCentered(g2, "ROUND " + vsRound + " COMPLETE", 150);
        g2.setPaint(new GradientPaint(0,190,Color.WHITE,0,260,wc));
        g2.setFont(new Font("Arial",Font.BOLD,64));
        drawCentered(g2, "ROUND WINNER", 255);
        g2.setFont(new Font("Arial",Font.BOLD,40));
        g2.setColor(wc);
        drawCentered(g2, vsFit(g2, vsName(vsRoundWinner), 800), 320);
        g2.setFont(new Font("Arial",Font.BOLD,30));
        g2.setColor(Color.WHITE);
        drawCentered(g2, "ROUNDS   " + vsRounds1 + "  -  " + vsRounds2, 390);
        boolean over = vsRounds1 >= VS_WIN_ROUNDS || vsRounds2 >= VS_WIN_ROUNDS || vsRound >= VS_BEST_OF;
        g2.setFont(new Font("Arial",Font.PLAIN,18));
        g2.setColor(new Color(185,205,240));
        drawCentered(g2, over ? "Match decided"
                : "Next: Round " + (vsRound+1) + " on " + PLANETS[vsPlanetOrder[vsRound]-1], 440);
        g2.setColor(Color.CYAN);
        g2.setFont(new Font("Arial",Font.BOLD,20));
        drawCentered(g2, over ? "ENTER / click = GALACTIC CHAMPION" : "ENTER / click = continue", 520);
        g2.setComposite(old);
    }

    // ============================================================
    // COLLISIONS ============
'''

sub("// ============ COLLISIONS ============",
    NEW_BLOCK.replace("    // ============================================================\n    // COLLISIONS ============\n", "")
    + "\n    // ============ COLLISIONS ============")

# ================================================================ WRITE
brace_after = src.count("{") - src.count("}")
if brace_after != brace_before:
    fail("brace balance changed (%d -> %d); aborting" % (brace_before, brace_after))

shutil.copyfile(PATH, PATH + ".bak_duel")
out = src.replace("\n", "\r\n") if crlf else src
open(PATH, "wb").write(out.encode(enc))
print("Duel patch applied. Backup: " + PATH + ".bak_duel")