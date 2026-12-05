#!/usr/bin/env python3
"""
ASTRANUM - Versus Mode patch.

Usage (run from the folder that contains ASTRANUM.java):
    python patch_versus.py              # patches ./ASTRANUM.java
    python patch_versus.py path/to/ASTRANUM.java

* Makes a backup first (ASTRANUM.java.bak_versus).
* Every edit must match exactly once, otherwise nothing is written.
* Only Versus-specific code and the few shared methods Versus needs are touched.
  Solo and Co-op behaviour is unchanged.
"""
import re, sys, shutil, os

PATH = sys.argv[1] if len(sys.argv) > 1 else "ASTRANUM.java"


def fail(msg):
    print("PATCH FAILED: " + msg)
    print("Nothing was written.")
    sys.exit(1)


raw = open(PATH, "rb").read()
try:
    text, enc = raw.decode("utf-8"), "utf-8"
except UnicodeDecodeError:
    text, enc = raw.decode("cp1252"), "cp1252"
crlf = "\r\n" in text
src = text.replace("\r\n", "\n")
if "VS_COOLDOWN" in src:
    fail("this file already contains the Versus patch")
brace_before = src.count("{") - src.count("}")


# ---------------------------------------------------------------- helpers
def sub(old, new):
    """Whitespace-tolerant replace; the old text must occur exactly once."""
    global src
    pat = r"\s+".join(re.escape(t) for t in old.split())
    found = list(re.finditer(pat, src))
    if len(found) != 1:
        fail("expected 1 match, found %d for:\n%s" % (len(found), old[:200]))
    m = found[0]
    src = src[:m.start()] + new + src[m.end():]


def unique(key):
    i = src.find(key)
    if i < 0 or src.find(key, i + 1) >= 0:
        fail("anchor not found exactly once: " + key)
    return i


def method_span(sig):
    key = sig.strip()
    i = unique(key)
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
    src = src[:s] + new.strip("\n") + "\n" + src[e:]


def delete_method(sig):
    global src
    s, e = method_span(sig)
    if src[e:e + 1] == "\n":
        e += 1
    src = src[:s] + src[e:]


def replace_lines(anchor, end_text, new, open_text=None):
    """Replace whole lines from the line holding `anchor` (or the nearest
    `open_text` before it) up to, not including, the line holding `end_text`."""
    global src
    i = unique(anchor)
    s0 = src.rfind(open_text, 0, i + 1) if open_text else i
    if s0 < 0:
        fail("open text not found for " + anchor)
    s = src.rfind("\n", 0, s0) + 1
    e0 = src.find(end_text, i + 1)
    if e0 < 0:
        fail("end text not found for " + anchor)
    e = src.rfind("\n", 0, e0) + 1
    src = src[:s] + new + src[e:]


# ================================================================ FIELDS
sub("boolean p1Up, p1Down, p2Up, p2Down;",
    "boolean p1Up, p1Down, p2Up, p2Down;\n"
    "    boolean p1Left, p1Right, p2Left, p2Right;   // Versus only: free horizontal flight")

# remove the separate player-2 world (split screen is gone)
replace_lines("ArrayList<Asteroid> asteroidsP2 = new ArrayList<>();",
              "int spawnC=0, starC=0, puC=0, evC=0;", "")

sub("int spawnC2=0, starC2=0, puC2=0, evC2=0;", r'''// ============ VERSUS ============
    static final int VS_TOP = 92, VS_SPEED = 6, VS_COOLDOWN = 18;
    static final Color VS_C1 = new Color(0,220,255), VS_C2 = new Color(255,150,60);
    int vsWinner, vsBossKiller, vsRounds1, vsRounds2;
    int vsDmg1, vsDmg2, vsBoss1, vsBoss2, vsShots1, vsShots2, vsHits1, vsHits2;
    int vsStars1, vsStars2, vsCrystals1, vsCrystals2, vsFlash1, vsFlash2;
    final ArrayList<VsFx> vsFx = new ArrayList<>();''')

# ================================================================ SWING LABELS
sub("boolean show2 = (mode==Mode.COOP);",
    "boolean show2 = (mode==Mode.COOP || mode==Mode.VERSUS);")
sub('if (mode==Mode.COOP) setLbl(score2Label, p2Name+": "+score2);',
    'if (mode==Mode.COOP || mode==Mode.VERSUS) setLbl(score2Label, p2Name+": "+score2);')

# ================================================================ FLOW
sub("state = State.MENU; level = 1; menuIndex = 0;\n        p1Up=p1Down=p2Up=p2Down=false;",
    "state = State.MENU; level = 1; menuIndex = 0;\n"
    "        p1Up=p1Down=p2Up=p2Down=false;\n"
    "        p1Left=p1Right=p2Left=p2Right=false;")

sub("reviveCount = 0; mathCombo = 0; bestCombo = 0;",
    "reviveCount = 0; mathCombo = 0; bestCombo = 0;\n        resetVersusStats();")

replace_lines("spawnC2=starC2=puC2=evC2=0;", "v1Y = v2Y = 0;", r'''        p1X = -120; p1Y = GH/2 - 40;
        p2X = -120; p2Y = GH/2 + 60;
        p1Left = p1Right = p2Left = p2Right = false;
        vsBossKiller = 0; vsFlash1 = vsFlash2 = 0;
''')

sub("asteroidsP2.clear(); cometsP2.clear(); starsP2.clear();\n"
    "        crystalsP2.clear(); powerUpsP2.clear(); flaresP2.clear();\n"
    "        bullets.clear(); enemyShots.clear(); activeBoss = null;",
    "bullets.clear(); enemyShots.clear(); vsFx.clear(); activeBoss = null;")

# round winner = player who lands the final blow on the planet boss
sub(r'''boolean player1Won = mode != Mode.VERSUS || levelProgress >= levelGoal;
        if (mode==Mode.VERSUS){
            if (levelProgress >= levelGoal) score += levelBonus;
            else                            score2 += levelBonus;
        } else {''',
    r'''boolean player1Won = mode != Mode.VERSUS || vsBossKiller != 2;
        if (mode==Mode.VERSUS){
            if (vsBossKiller == 2){ score2 += levelBonus; vsRounds2++; }
            else                   { score  += levelBonus; vsRounds1++; }
        } else {''')

sub("state = (level >= MAX_LEVEL) ? State.VICTORY : State.LEVEL_COMPLETE;",
    "state = (level >= MAX_LEVEL) ? State.VICTORY : State.LEVEL_COMPLETE;\n"
    "        if (mode==Mode.VERSUS && state==State.VICTORY) vsWinner = vsMatchLeader();")

# ================================================================ LEVEL INTRO
sub(r'''if (mode==Mode.VERSUS){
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
        }''',
    r'''p1X = (int)(-120+270*ease);
        p1Y = GH/2 - 40 + (int)(Math.sin(levelIntroTimer*0.08)*10);
        if (mode!=Mode.SOLO){
            p2X = (int)(-180+270*ease);
            p2Y = GH/2 + 60 + (int)(Math.cos(levelIntroTimer*0.09)*10);
        }''')

sub("p1X = 150;\n            if (mode==Mode.VERSUS){ p1Y = GH/4 - PH/2; p2Y = 3*GH/4 - PH/2; }",
    "p1X = 150;")

# ================================================================ UPDATE LOOP
replace_lines("evC2++;", "int scrollSpeed(){", r'''        if (mode==Mode.VERSUS){
            for (VsFx f : vsFx) f.life--;
            vsFx.removeIf(f -> f.life <= 0);
            if (vsFlash1 > 0) vsFlash1--;
            if (vsFlash2 > 0) vsFlash2--;
        }
    }

''', open_text="if (mode==Mode.VERSUS){")

# movement: same arena for both pilots, plus free horizontal flight in Versus
sub(r'''int top = 70;
            int bot = (mode==Mode.VERSUS) ? (GH/2 - PH - 10) : (GH-100-PH);
            if (p1Y < top){ p1Y=top; v1Y=1; }
            if (p1Y > bot){ p1Y=bot; v1Y=-1; }''',
    r'''int top = (mode==Mode.VERSUS) ? VS_TOP : 70;
            int bot = GH-100-PH;
            if (p1Y < top){ p1Y=top; v1Y=1; }
            if (p1Y > bot){ p1Y=bot; v1Y=-1; }
            if (mode==Mode.VERSUS) p1X = Math.max(12, Math.min(GW-PW-12, p1X + (p1Right?VS_SPEED:0) - (p1Left?VS_SPEED:0)));''')

sub(r'''int top = (mode==Mode.VERSUS) ? (GH/2 + 10) : 70;
            int bot = GH-100-PH;
            if (p2Y < top){ p2Y=top; v2Y=1; }
            if (p2Y > bot){ p2Y=bot; v2Y=-1; }''',
    r'''int top = (mode==Mode.VERSUS) ? VS_TOP : 70;
            int bot = GH-100-PH;
            if (p2Y < top){ p2Y=top; v2Y=1; }
            if (p2Y > bot){ p2Y=bot; v2Y=-1; }
            if (mode==Mode.VERSUS) p2X = Math.max(12, Math.min(GW-PW-12, p2X + (p2Right?VS_SPEED:0) - (p2Left?VS_SPEED:0)));''')

sub("if (mg1 && p1Alive){ int dx=p1X-s.x, dy=p1Y-s.y; if (Math.abs(dx)<260&&Math.abs(dy)<260){ s.x+=dx/7; s.y+=dy/7; } }",
    "if (mg1 && p1Alive){ int dx=p1X-s.x, dy=p1Y-s.y; if (Math.abs(dx)<260&&Math.abs(dy)<260){ s.x+=dx/7; s.y+=dy/7; } }\n"
    "            if (mode==Mode.VERSUS && mg2 && p2Alive){ int dx=p2X-s.x, dy=p2Y-s.y; if (Math.abs(dx)<260&&Math.abs(dy)<260){ s.x+=dx/7; s.y+=dy/7; } }")

replace_lines("for (SpaceObject o : allObjects(asteroidsP2,cometsP2,starsP2,crystalsP2,powerUpsP2,flaresP2)) o.update(sp);",
              "for (Explosion ex:explosions) ex.life--;", "",
              open_text="if (mode==Mode.VERSUS){")

# ================================================================ SPAWNING (one shared world)
sub("int p1YMin = 70;", "int p1YMin = (mode==Mode.VERSUS) ? VS_TOP : 70;")
sub("int p1YMax = (mode==Mode.VERSUS) ? (GH/2 - 60) : (GH - 100);", "int p1YMax = GH - 100;")
sub("int sMin = (mode==Mode.VERSUS) ? (GH/4 - 30) : 130;", "int sMin = 130;")
sub("int sMax = (mode==Mode.VERSUS) ? (GH/2 - 80) : (GH - 170);", "int sMax = GH - 170;")
sub('if (t.equals("LIFE") && lives>=3) t="SHIELD";',
    'if (t.equals("LIFE") && lives>=3 && (mode!=Mode.VERSUS || lives2>=3)) t="SHIELD";')
replace_lines("spawnC2++; starC2++; puC2++;", "// ============ COLLISIONS ============",
              "    }\n\n", open_text="if (mode==Mode.VERSUS){")

# ================================================================ COLLISIONS / BOSS TRIGGERS
replace_method("void checkCollisions(){", r'''
    void checkCollisions(){
        Rectangle r1 = p1Bounds();
        Rectangle r2 = p2Bounds();

        if (p1Alive)
            collideWith(r1, 1, asteroids, comets, stars, crystals, powerUps, flares);

        // Co-op and Versus share one world: both ships collide with the same objects.
        if (state == State.PLAYING && (mode==Mode.COOP || mode==Mode.VERSUS) && p2Alive)
            collideWith(r2, 2, asteroids, comets, stars, crystals, powerUps, flares);

        if (state != State.PLAYING) return;

        checkBossTriggers();
    }
''')

sub("boolean weaponsOnline(){ return activeBoss!=null && activeBoss.state==1 && mode!=Mode.VERSUS; }",
    "boolean weaponsOnline(){ return mode==Mode.VERSUS || (activeBoss!=null && activeBoss.state==1); }")

replace_method("void checkBossTriggers(){", r'''
    void checkBossTriggers(){
        if (activeBoss!=null) return;
        if (bossGap>0){ bossGap--; return; }
        // Versus: whoever is ahead on the star goal calls the boss for both pilots.
        int lead = mode==Mode.VERSUS ? Math.max(levelProgress, levelProgress2) : levelProgress;
        if (lead>=levelGoal){
            if (planetBossDefeated) completeLevel();
            else startBoss(true);
        } else if (!checkpointBossDefeated && lead>=levelGoal/2){
            startBoss(false);
        }
    }
''')

sub('(mode==Mode.COOP?" (P2: ENTER)":"")',
    '(mode==Mode.COOP||mode==Mode.VERSUS?" (P2: ENTER)":"")')

sub("if (who==2 && mode!=Mode.COOP) break;",
    "if (who==2 && mode!=Mode.COOP && mode!=Mode.VERSUS) break;")

sub("if (speedBoost){ smash(a.x+a.size/2,a.y+a.size/2); ast.remove(i); }",
    "if (speedBoost){ smash(a.x+a.size/2,a.y+a.size/2, mode==Mode.VERSUS?who:1); ast.remove(i); }")
sub("if (speedBoost){ smash(c.x+12,c.y+12); com.remove(i); }",
    "if (speedBoost){ smash(c.x+12,c.y+12, mode==Mode.VERSUS?who:1); com.remove(i); }")
sub("if (who==1){ addScore1(50); levelProgress++; }",
    "if (who==1){ addScore1(50); levelProgress++; vsStars1++; }")
sub("else { addScore2(50); levelProgress2++; }",
    "else { addScore2(50); levelProgress2++; vsStars2++; }")
sub("if (who==1){ addScore1(150); levelProgress+=3; }",
    "if (who==1){ addScore1(150); levelProgress+=3; vsCrystals1++; }")
sub("else { addScore2(150); levelProgress2+=3; }",
    "else { addScore2(150); levelProgress2+=3; vsCrystals2++; }")

replace_method("void smash(int x,int y){", r'''
    void smash(int x,int y){ smash(x,y,1); }

    void smash(int x,int y,int who){
        burst(x,y,new Color(255,190,80),14,5);
        addScoreFor(who,25); SoundFX.play(SoundFX.pop);
        shake = Math.max(shake,5);
    }
''')

# elimination in Versus now goes through one place
replace_lines("if (remaining <= 0){",
              "if (who==1) inv1=tune1.hitInvulnerability(120); else inv2=tune2.hitInvulnerability(120);",
              "            if (remaining <= 0){ versusEliminated(who); return; }\n")

replace_method("void clearHazards(int who, int range){", r'''
    void clearHazards(int who, int range){
        enemyShots.removeIf(e -> e.x < (who==1?p1X:p2X) + range);
        asteroids.removeIf(a->a.x<p1X+range && a.x>p1X-150);
        comets.removeIf(c->c.x<p1X+range+50 && c.x>p1X-150);
        flares.removeIf(f->f.x<p1X+range+150 && f.x>p1X-150);
    }
''')

# ================================================================ BOSS (shared Co-op boss, Versus aware)
sub("boolean second=mode==Mode.COOP && p2Alive;",
    "boolean second=(mode==Mode.COOP || mode==Mode.VERSUS) && p2Alive;")
sub("addScore1(1000+bossLevel*200);",
    "addScoreFor(mode==Mode.VERSUS?vsBossKiller:1,1000+bossLevel*200);")
sub(r'''int bonus=250+bossLevel*50;
                addScore1(bonus);
                if(p1Alive && lives<3) lives++;
                if(mode==Mode.COOP && p2Alive && lives2<3) lives2++;''',
    r'''int bonus=250+bossLevel*50;
                if(mode==Mode.VERSUS){
                    // Versus: the pilot who lands the final blow takes the bonus and the heart.
                    addScoreFor(vsBossKiller,bonus);
                    if(vsBossKiller==2){ if(p2Alive && lives2<3) lives2++; }
                    else if(p1Alive && lives<3) lives++;
                } else {
                    addScore1(bonus);
                    if(p1Alive && lives<3) lives++;
                    if(mode==Mode.COOP && p2Alive && lives2<3) lives2++;
                }''')

# ================================================================ PAINT: one shared battlefield
sub("if (mode==Mode.VERSUS && inGame){\n            drawVersusSplit(g2);\n        } else {",
    "// One shared battlefield for every mode (Versus no longer uses a split screen).\n        {")
sub("if (mode==Mode.COOP && p2Alive) drawPlayer(g2, p2X, p2Y, 2);",
    "if ((mode==Mode.COOP || mode==Mode.VERSUS) && p2Alive) drawPlayer(g2, p2X, p2Y, 2);\n"
    "                    if (mode==Mode.VERSUS) drawVersusMarks(g2);")

delete_method("void drawVersusSplit(Graphics2D g2){")
delete_method("void drawSpaceLocal(Graphics2D g2, int theme, int yLocal, int h){")
delete_method("void drawSunLocal(Graphics2D g2, int theme, int yLocal){")
delete_method("void drawObjects3DP2(Graphics2D g2){")

# ================================================================ INPUT
sub("if (k==KeyEvent.VK_M){ toggleSound(); return; }", r'''if (mode==Mode.VERSUS){          // Versus: free horizontal flight
            if (k==KeyEvent.VK_A) p1Left=true;
            if (k==KeyEvent.VK_D) p1Right=true;
            if (k==KeyEvent.VK_LEFT) p2Left=true;
            if (k==KeyEvent.VK_RIGHT) p2Right=true;
        }
        if (k==KeyEvent.VK_M){ toggleSound(); return; }''')
sub("else if (mode==Mode.COOP && k==KeyEvent.VK_ENTER) p2Firing=true;",
    "else if ((mode==Mode.COOP || mode==Mode.VERSUS) && k==KeyEvent.VK_ENTER) p2Firing=true;")
sub("if (k==KeyEvent.VK_ENTER) p2Firing=false;", r'''if (k==KeyEvent.VK_ENTER) p2Firing=false;
        if (k==KeyEvent.VK_A) p1Left=false;
        if (k==KeyEvent.VK_D) p1Right=false;
        if (k==KeyEvent.VK_LEFT) p2Left=false;
        if (k==KeyEvent.VK_RIGHT) p2Right=false;''')

# ================================================================ TEXTS
sub('"- VERSUS:     Split-screen - P1 top (W / S), P2 bottom (UP / DOWN)"',
    '"- VERSUS:     Shared battlefield - P1: W/S/A/D + SPACE   P2: ARROW KEYS + ENTER"')
sub("P2 fire (co-op); P = pause;", "P2 fire (co-op & versus); P = pause;")
sub('"Compete against another player on a split screen."',
    '"Same planets and bosses, but you can shoot each other!"')
sub('r.scoreLabel = "Scores"; r.scoreValue = p1Name + " " + score + "  |  " + p2Name + " " + score2;',
    'r.scoreLabel = vsName(vsBossKiller==2?2:1) + " wins the round";\n'
    '            r.scoreValue = p1Name + " " + score + "  |  " + p2Name + " " + score2;\n'
    '            r.stars = vsStars1 + vsStars2; r.crystals = vsCrystals1 + vsCrystals2;')

# ================================================================ COMBAT
replace_method("void updateCombat(){", r'''
    void updateCombat(){
        if (bossBannerTimer>0) bossBannerTimer--;
        if (fireCooldown1 > 0) fireCooldown1--;
        if (fireCooldown2 > 0) fireCooldown2--;
        if (activeBoss==null && mode!=Mode.VERSUS) return;   // Versus weapons are always live (pilot vs pilot)
        if (activeBoss!=null) activeBoss.update();
        if (state!=State.PLAYING) return;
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
                if (mode==Mode.VERSUS){            // track boss contribution; the last hit decides the round
                    vsBossKiller = bullet.owner;
                    if (bullet.owner==1) vsBoss1++; else vsBoss2++;
                }
                activeBoss.hit(1);
                continue;
            }
            if (mode==Mode.VERSUS && bulletHitsRival(bullet, bounds)){
                bullets.remove(i);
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
                    SoundFX.play(SoundFX.pop);
                    if(bullet.owner==1) addScore1(25); else addScore2(25);
                    bullets.remove(i);
                    break;
                }
            }
            if (i<bullets.size() && bullets.get(i)==bullet
                    && (bullet.x>GW+40 || bullet.x<-60 || bullet.y<-40 || bullet.y>GH+40)) bullets.remove(i);
        }
        enemyShots.removeIf(shot->shot.dead);
        checkBossCollisions();
    }
''')

replace_method("void shoot(int who){", r'''
    void shoot(int who){
        if (mode==Mode.VERSUS){ shootVersus(who); return; }
        int px=who==1?p1X:p2X, py=who==1?p1Y:p2Y;
        bullets.add(new Bullet(px+PW-4,py+PH/2-3,who));
        if (who==1) fireCooldown1=12; else fireCooldown2=12;
        if ((shotCount++&1)==0) SoundFX.play(SoundFX.laser);
    }

    // ============================================================
    // VERSUS  (shared battlefield, pilot vs pilot)
    // ============================================================
    Color vsColor(int who){ return who==1 ? VS_C1 : VS_C2; }
    String vsName(int who){ return who==1 ? p1Name : who==2 ? p2Name : "NOBODY"; }

    void resetVersusStats(){
        vsWinner = vsBossKiller = vsRounds1 = vsRounds2 = 0;
        vsDmg1 = vsDmg2 = vsBoss1 = vsBoss2 = vsShots1 = vsShots2 = vsHits1 = vsHits2 = 0;
        vsStars1 = vsStars2 = vsCrystals1 = vsCrystals2 = vsFlash1 = vsFlash2 = 0;
        vsFx.clear();
    }

    void addScoreFor(int who,int a){ if (who==2) addScore2(a); else addScore1(a); }

    /** Winner of a full 8-planet match: most planets won, then highest score. 0 = draw. */
    int vsMatchLeader(){
        if (vsRounds1 != vsRounds2) return vsRounds1 > vsRounds2 ? 1 : 2;
        return score == score2 ? 0 : (score > score2 ? 1 : 2);
    }

    /** Fires a laser. A rival inside the firing cone is targeted; otherwise the shot flies straight ahead at the enemies. */
    void shootVersus(int who){
        int px = who==1 ? p1X : p2X, py = who==1 ? p1Y : p2Y;
        double cx = px+PW/2.0, cy = py+PH/2.0, ux = 1, uy = 0, off = 45;
        boolean rivalAlive = who==1 ? p2Alive : p1Alive;
        if (rivalAlive){
            double dx = (who==1 ? p2X : p1X) + PW/2.0 - cx;
            double dy = (who==1 ? p2Y : p1Y) + PH/2.0 - cy;
            double dist = Math.hypot(dx, dy);
            if (dist > 1 && Math.abs(dy) <= Math.max(60, Math.abs(dx)*0.45)){
                ux = dx/dist; uy = dy/dist;
                off = Math.min(45, Math.max(0, dist-40));
            }
        }
        bullets.add(new Bullet(cx+ux*off-13, cy+uy*off-3, who, ux*16, uy*16, vsColor(who)));
        if (who==1){ fireCooldown1 = VS_COOLDOWN; vsShots1++; } else { fireCooldown2 = VS_COOLDOWN; vsShots2++; }
        if ((shotCount++&1)==0) SoundFX.play(SoundFX.laser);
    }

    /** True when the shot struck the opposing ship. A shot can never hurt the ship that fired it. */
    boolean bulletHitsRival(Bullet bullet, Rectangle bounds){
        int victim = bullet.owner==1 ? 2 : 1;
        if (victim==1 ? !p1Alive : !p2Alive) return false;
        Rectangle target = victim==1 ? p1Bounds() : p2Bounds();
        target.grow(6,6);
        if (!bounds.intersects(target)) return false;
        if (bullet.owner==1) vsHits1++; else vsHits2++;
        versusHit(bullet.owner, victim, bullet.x+13, bullet.y+3);
        return true;
    }

    void versusHit(int attacker,int victim,double hx,double hy){
        if (state != State.PLAYING) return;
        Color ac = vsColor(attacker);
        double vx = (victim==1 ? p1X : p2X) + PW/2.0, vy = (victim==1 ? p1Y : p2Y) + PH/2.0;
        burst(hx,hy,ac,14,5);
        burst(hx,hy,Color.WHITE,5,3);

        int inv = victim==1 ? inv1 : inv2;
        boolean speed = victim==1 ? sp1 : sp2;
        if (inv>0 || speed){ SoundFX.play(SoundFX.hit); return; }      // absorbed: invulnerable or hyper speed

        boolean shield = victim==1 ? sh1 : sh2;
        if (shield){
            if (victim==1){ sh1=false; sh1T=0; inv1=60; } else { sh2=false; sh2T=0; inv2=60; }
            vsFx.add(new VsFx(vx,vy,new Color(120,240,255),"SHIELD!"));
            setMsg(vsName(victim)+"'S SHIELD BLOCKED THE SHOT!",80);
            SoundFX.play(SoundFX.hit);
            return;
        }

        if (victim==1) lives--; else lives2--;
        if (attacker==1) vsDmg1++; else vsDmg2++;
        addScoreFor(attacker,100);
        if (victim==1) vsFlash1 = 24; else vsFlash2 = 24;
        explosions.add(new Explosion((int)vx,(int)vy));
        vsFx.add(new VsFx(vx,vy,ac,"-1 HEART"));
        shake = Math.max(shake,10);
        SoundFX.play(SoundFX.crash);

        int remaining = victim==1 ? lives : lives2;
        if (remaining<=0){ versusEliminated(victim); return; }
        if (victim==1) inv1=tune1.hitInvulnerability(120); else inv2=tune2.hitInvulnerability(120);
        setMsg(vsName(attacker)+" HIT "+vsName(victim)+"!  "+remaining+" HEART"+(remaining==1?"":"S")+" LEFT",100);
    }

    /** One place for "a pilot lost every heart": the other pilot wins immediately. */
    void versusEliminated(int loser){
        if (loser==1) p1Alive=false; else p2Alive=false;
        vsWinner = loser==1 ? 2 : 1;
        SoundFX.play(SoundFX.gameOver);
        endGame(vsName(vsWinner)+" WINS!  "+vsName(loser)+" was eliminated.");
    }
''')

# ================================================================ VERSUS HUD / MARKS / VICTORY
replace_method("void drawVersusHUD(Graphics2D g2){", r'''
    // ---------------- Versus drawing ----------------
    String vsFit(Graphics2D g2,String s,int maxW){
        FontMetrics fm = g2.getFontMetrics();
        if (fm.stringWidth(s)<=maxW) return s;
        while (s.length()>1 && fm.stringWidth(s+"..")>maxW) s=s.substring(0,s.length()-1);
        return s+"..";
    }

    /** P1 HUD upper left, P2 HUD upper right, boss bar between them. Nothing else sits in the play area. */
    void drawVersusHUD(Graphics2D g2){
        drawVersusPanel(g2, 10, 1);
        drawVersusPanel(g2, GW-370, 2);
        drawVersusBossBar(g2);
        if (messageTimer>0 && state!=State.LEVEL_INTRO){
            g2.setFont(new Font("Arial",Font.BOLD,20));
            int tw = g2.getFontMetrics().stringWidth(message);
            g2.setColor(new Color(0,0,0,180));
            g2.drawString(message,(GW-tw)/2+2, GH-28);
            g2.setColor(Color.YELLOW);
            g2.drawString(message,(GW-tw)/2, GH-30);
        }
    }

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
        for (int i=0;i<3;i++) drawHeart(g2, x+14+i*28, y+8, 20, alive && i<hearts);
        drawVersusPowerChips(g2, x+112, y+9, who);

        g2.setFont(new Font("Arial",Font.BOLD,12));
        g2.setColor(c);
        String wins = "WINS: " + (who==1 ? vsRounds1 : vsRounds2);
        g2.drawString(wins, x+w-14-g2.getFontMetrics().stringWidth(wins), y+22);

        g2.setFont(new Font("Arial",Font.BOLD,15));
        g2.setColor(c);
        g2.drawString(vsFit(g2, who==1 ? p1Name : p2Name, 92), x+14, y+50);
        int progress = who==1 ? levelProgress : levelProgress2;
        int pts = who==1 ? score : score2;
        g2.setColor(new Color(200,220,255));
        g2.setFont(new Font("Arial",Font.PLAIN,13));
        g2.drawString("Score: "+pts+"   Stars: "+progress+" / "+levelGoal, x+112, y+50);
        double ratio = Math.min(1.0, progress/(double)levelGoal);
        g2.setColor(new Color(255,255,255,40));
        g2.fillRoundRect(x+14, y+58, w-28, 8, 6, 6);
        g2.setPaint(new GradientPaint(x+14,0,c,x+w-14,0,new Color(255,215,0)));
        g2.fillRoundRect(x+14, y+58, (int)((w-28)*ratio), 8, 6, 6);
    }

    void drawVersusPowerChips(Graphics2D g2,int x,int y,int who){
        String[] names = {"S","M",">>","2X"};
        boolean[] on = who==1 ? new boolean[]{sh1,mg1,sp1,db1} : new boolean[]{sh2,mg2,sp2,db2};
        Color[] col = {powerColor("SHIELD"),powerColor("MAGNET"),powerColor("SPEED"),powerColor("DOUBLE")};
        g2.setFont(new Font("Arial",Font.BOLD,11));
        FontMetrics fm = g2.getFontMetrics();
        int cx = x;
        for (int i=0;i<4;i++){
            if (!on[i]) continue;
            g2.setColor(new Color(col[i].getRed(),col[i].getGreen(),col[i].getBlue(),210));
            g2.fillRoundRect(cx,y,30,18,8,8);
            g2.setColor(Color.WHITE);
            g2.drawString(names[i], cx+(30-fm.stringWidth(names[i]))/2, y+13);
            cx += 34;
        }
    }

    void drawVersusBossBar(Graphics2D g2){
        if (activeBoss==null) return;
        int w=320, x=(GW-w)/2, y=14;
        hudPanel(g2,x-10,y-6,w+20,58);
        g2.setFont(new Font("Arial",Font.BOLD,12));
        g2.setColor(new Color(210,255,230));
        String title=(activeBoss.planet ? "PLANET BOSS: " : "GUARDIAN: ")+activeBoss.name;
        g2.drawString(title,x+(w-g2.getFontMetrics().stringWidth(title))/2,y+8);
        g2.setColor(new Color(255,255,255,55));
        g2.fillRoundRect(x,y+14,w,12,8,8);
        g2.setColor(activeBoss.planet ? new Color(255,90,120) : new Color(80,240,170));
        g2.fillRoundRect(x,y+14,w*activeBoss.hp/Math.max(1,activeBoss.maxHp),12,8,8);
        g2.setFont(new Font("Arial",Font.BOLD,11));
        g2.setColor(VS_C1);
        g2.drawString("P1 hits: "+vsBoss1, x, y+42);
        g2.setColor(VS_C2);
        String r = "P2 hits: "+vsBoss2;
        g2.drawString(r, x+w-g2.getFontMetrics().stringWidth(r), y+42);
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

    /** Colour ring + name tag for each ship, red flash when hit, and the hit effects. */
    void drawVersusMarks(Graphics2D g2){
        for (int who=1; who<=2; who++){
            if (who==1 ? !p1Alive : !p2Alive) continue;
            int px = who==1 ? p1X : p2X, py = who==1 ? p1Y : p2Y;
            Color c = vsColor(who);
            g2.setColor(new Color(c.getRed(),c.getGreen(),c.getBlue(),110));
            g2.setStroke(new BasicStroke(2f));
            g2.drawOval(px-10,py-8,PW+20,PH+16);
            g2.setStroke(new BasicStroke(1f));
            int flash = who==1 ? vsFlash1 : vsFlash2;
            if (flash>0){
                g2.setColor(new Color(255,50,50,Math.min(150,flash*7)));
                g2.fillOval(px-14,py-12,PW+28,PH+24);
            }
            // The tag sits under the ship because the top of the screen belongs to the HUD.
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

    /** VERSUS VICTORY: shown when a pilot is eliminated, or after the last planet. */
    void drawVersusVictory(Graphics2D g2){
        boolean whole = state==State.VICTORY;
        g2.setColor(new Color(0,0,30,215));
        g2.fillRect(0,0,GW,GH);
        Color wc = vsWinner==0 ? Color.WHITE : vsColor(vsWinner);
        g2.setPaint(new GradientPaint(0,70,Color.WHITE,0,130,wc));
        g2.setFont(new Font("Arial",Font.BOLD,58));
        drawCentered(g2, vsWinner==0 ? "IT'S A DRAW!" : "VERSUS VICTORY", 118);
        g2.setFont(new Font("Arial",Font.BOLD,32));
        g2.setColor(wc);
        g2.setFont(new Font("Arial",Font.BOLD,32));
        drawCentered(g2, vsWinner==0 ? "Both pilots finished level" : "WINNER: "+vsFit(g2,vsName(vsWinner),520), 170);
        g2.setFont(new Font("Arial",Font.PLAIN,18));
        g2.setColor(new Color(200,220,255));
        drawCentered(g2, whole ? "Most planets won across all 8 worlds" : gameOverReason, 205);

        int cx = GW/2, c1 = cx-260, c2 = cx+260;
        g2.setFont(new Font("Arial",Font.BOLD,22));
        g2.setColor(VS_C1);
        drawCentered2(g2, vsFit(g2,p1Name,230), c1-120, 240, 266);
        g2.setColor(VS_C2);
        drawCentered2(g2, vsFit(g2,p2Name,230), c2-120, 240, 266);

        g2.setColor(new Color(10,20,60,200));
        g2.fillRoundRect(cx-430,278,860,252,20,20);
        g2.setColor(new Color(90,215,255,200));
        g2.drawRoundRect(cx-430,278,860,252,20,20);
        String[] labels = {"Score","Planets won","Stars","Crystals","Hearts taken from rival","Boss damage","Accuracy vs rival"};
        String[] a = {""+score, ""+vsRounds1, ""+vsStars1, ""+vsCrystals1, ""+vsDmg1, ""+vsBoss1,
                      vsShots1>0 ? (100*vsHits1/vsShots1)+"%" : "-"};
        String[] b = {""+score2, ""+vsRounds2, ""+vsStars2, ""+vsCrystals2, ""+vsDmg2, ""+vsBoss2,
                      vsShots2>0 ? (100*vsHits2/vsShots2)+"%" : "-"};
        for (int i=0;i<labels.length;i++){
            int y = 306 + i*34;
            g2.setFont(new Font("Arial",Font.PLAIN,16));
            g2.setColor(new Color(185,205,240));
            drawCentered(g2, labels[i], y);
            g2.setFont(new Font("Arial",Font.BOLD,24));
            g2.setColor(VS_C1);
            drawCentered2(g2, a[i], c1-120, 240, y);
            g2.setColor(VS_C2);
            drawCentered2(g2, b[i], c2-120, 240, y);
        }
        g2.setColor(Color.CYAN);
        g2.setFont(new Font("Arial",Font.BOLD,20));
        drawCentered(g2, whole ? "Press ENTER to continue" : "ENTER / click = rematch      ESC = main menu", 585);
    }
''')

replace_method("void drawGameOver(Graphics2D g2){", r'''
    void drawGameOver(Graphics2D g2){
        if (mode==Mode.VERSUS){ drawVersusVictory(g2); return; }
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
        drawCentered(g2,"Score: "+score,280);
        drawCentered(g2,"High Score: "+highScore,320);
        drawCentered(g2,"Reached: Level "+level+" - "+PLANETS[level-1],360);
        drawCentered(g2,"Stars Collected: "+starsCollected,400);
        drawCentered(g2,"Best Math Combo: x"+bestCombo,440);

        g2.setColor(Color.CYAN);
        g2.setFont(new Font("Arial",Font.BOLD,20));
        drawCentered(g2,"ENTER / click = retry      ESC = main menu",510);
    }
''')

replace_method("void drawVictory(Graphics2D g2){", r'''
    void drawVictory(Graphics2D g2){
        if (mode==Mode.VERSUS){ drawVersusVictory(g2); return; }
        g2.setColor(new Color(0,0,30,170));
        g2.fillRect(0,0,GW,GH);
        g2.setPaint(new GradientPaint(0,120,Color.YELLOW,0,200,new Color(255,120,0)));
        g2.setFont(new Font("Arial",Font.BOLD,62));
        drawCentered(g2,"MISSION COMPLETE!",190);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Arial",Font.BOLD,24));
        drawCentered(g2,"You survived the entire solar system!",240);
        drawCentered(g2,"Final Score: "+score,300);
        drawCentered(g2,"High Score: "+highScore,340);
        drawCentered(g2,"Stars: "+starsCollected+"     Crystals: "+crystalsCollected,380);
        drawCentered(g2,"Revives: "+reviveCount+"     Best combo: x"+bestCombo,420);

        if ((frameCount/25)%2==0){
            g2.setColor(Color.CYAN);
            g2.setFont(new Font("Arial",Font.BOLD,22));
            drawCentered(g2,"Press ENTER to return to the menu",500);
        }
    }
''')

# ================================================================ BULLET (+ hit effect)
replace_method("class Bullet {", r'''
    class Bullet {
        double x,y,vx=16,vy=0;
        final int owner;
        Color color = Color.CYAN;
        boolean dead;
        Bullet(double x,double y,int owner){ this.x=x; this.y=y; this.owner=owner; }
        /** Versus shot: flies along its own heading and carries its pilot's colour. */
        Bullet(double x,double y,int owner,double vx,double vy,Color color){
            this(x,y,owner); this.vx=vx; this.vy=vy; this.color=color;
        }
        boolean straight(){ return vy==0 && vx>0; }
        void update(){ x+=vx; y+=vy; }
        Rectangle bounds(){
            return straight() ? new Rectangle((int)x,(int)y-1,26,8) : new Rectangle((int)x+3,(int)y-7,20,20);
        }
        void draw(Graphics2D g){
            AffineTransform saved = g.getTransform();
            if (!straight()) g.rotate(Math.atan2(vy,vx), x+13, y+3);
            g.setColor(new Color(8,6,24,140));
            g.fillRoundRect((int)x-4,(int)y-4,36,14,10,10);
            Color c=color;
            g.setColor(new Color(10,20,70,115)); g.fillRoundRect((int)x-3,(int)y-3,34,12,10,10);
            g.setColor(new Color(c.getRed(),c.getGreen(),c.getBlue(),60));
            g.fillRoundRect((int)x-8,(int)y-5,42,18,8,8);
            g.setColor(c.brighter());
            g.fillRoundRect((int)x-2,(int)y,28,6,6,6);
            g.setColor(Color.WHITE);
            g.fillRoundRect((int)x+4,(int)y+1,17,4,4,4);
            g.setTransform(saved);
        }
    }

    /** Expanding impact ring with a floating damage label (Versus). */
    class VsFx {
        final double x,y; final Color color; final String text;
        final int maxLife = 30; int life = 30;
        VsFx(double x,double y,Color c,String t){ this.x=x; this.y=y; this.color=c; this.text=t; }
        void draw(Graphics2D g){
            double p = 1.0 - life/(double)maxLife;
            int a = Math.max(0,Math.min(255,(int)(255*(1-p))));
            int r = (int)(12+54*p);
            g.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),a));
            g.setStroke(new BasicStroke((float)(4*(1-p)+1)));
            g.drawOval((int)x-r,(int)y-r,r*2,r*2);
            g.setColor(new Color(255,255,255,a/2));
            g.drawOval((int)x-r/2,(int)y-r/2,r,r);
            g.setStroke(new BasicStroke(1f));
            if (text!=null){
                g.setFont(new Font("Arial",Font.BOLD,20));
                int tw = g.getFontMetrics().stringWidth(text);
                int ty = (int)(y-30-p*28);
                g.setColor(new Color(0,0,0,a/2));
                g.drawString(text,(int)x-tw/2+1,ty+1);
                g.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),a));
                g.drawString(text,(int)x-tw/2,ty);
            }
        }
    }
''')

# ================================================================ WRITE
brace_after = src.count("{") - src.count("}")
if brace_after != brace_before:
    fail("brace balance changed (%d -> %d); aborting" % (brace_before, brace_after))

shutil.copyfile(PATH, PATH + ".bak_versus")
out = src.replace("\n", "\r\n") if crlf else src
open(PATH, "wb").write(out.encode(enc))
print("Versus patch applied. Backup: " + PATH + ".bak_versus")

left = [k for k in ("asteroidsP2", "cometsP2", "starsP2", "crystalsP2", "powerUpsP2", "flaresP2",
                    "spawnC2", "starC2", "puC2", "evC2", "drawVersusSplit", "drawSpaceLocal",
                    "drawSunLocal", "drawObjects3DP2") if k in src]
if left:
    print("Note: these old split-screen names still appear and should be checked: " + ", ".join(left))
