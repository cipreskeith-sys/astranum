#!/usr/bin/env python3
"""
ASTRANUM - Versus health bar addendum.
Replaces the three Versus hearts with a 100-point health bar per pilot.
Run AFTER patch_duel.py. Solo and Co-op are unchanged.

Usage (run from the folder that contains ASTRANUM.java):
    python patch_health_bar.py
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

if "VS_MAX_HP" in src:
    fail("this file already contains the health bar patch")
if "VS_BEST_OF" not in src:
    fail("run patch_duel.py first")
brace_before = src.count("{") - src.count("}")


def sub(old, new):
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


# ---------------------------------------------------------------- constants and fields
sub('static final String[] VS_PU = {"SHIELD", "SPEED", "DOUBLE", "STAR"};',
    r'''static final String[] VS_PU = {"SHIELD", "SPEED", "DOUBLE", "STAR"};
    static final int VS_MAX_HP = 100;   // health bar per pilot per round
    static final int VS_HIT = 20;       // damage from a laser
    static final int VS_HAZARD = 15;    // damage from an asteroid or comet''')

sub("final int[] vsPlanetOrder = new int[VS_BEST_OF];",
    "final int[] vsPlanetOrder = new int[VS_BEST_OF];\n    int vsHp1, vsHp2;")

# ---------------------------------------------------------------- round start refills bars
sub("lives = VS_HEARTS; lives2 = VS_HEARTS;",
    "vsHp1 = VS_MAX_HP; vsHp2 = VS_MAX_HP;")

# ---------------------------------------------------------------- damage
replace_method("void vsLoseHeart(int victim, int attacker, double x, double y, String label){", r'''
    void vsLoseHeart(int victim, int attacker, double x, double y, String label){
        Color ac = attacker == 0 ? Color.WHITE : vsColor(attacker);
        int dmg = attacker == 0 ? VS_HAZARD : VS_HIT;
        if (victim==1) vsHp1 = Math.max(0, vsHp1 - dmg); else vsHp2 = Math.max(0, vsHp2 - dmg);
        int remaining = victim==1 ? vsHp1 : vsHp2;
        if (attacker == 1) vsDmg1 += dmg; else if (attacker == 2) vsDmg2 += dmg;
        if (attacker != 0) addScoreFor(attacker, 100);
        if (victim==1) vsFlash1 = 24; else vsFlash2 = 24;
        explosions.add(new Explosion((int)x, (int)y));
        vsFx.add(new VsFx(x, y, ac, "-" + dmg));
        shake = Math.max(shake, 10);
        SoundFX.play(SoundFX.crash);
        if (remaining <= 0){ vsKnockout(victim); return; }
        if (victim==1) inv1 = VS_INVULN; else inv2 = VS_INVULN;
        setMsg(vsName(victim) + ": " + remaining + " / " + VS_MAX_HP + " HEALTH LEFT", 100);
    }
''')

# ---------------------------------------------------------------- HUD bar
replace_method("void drawVersusPanel(Graphics2D g2,int x,int who){", r'''
    void drawVersusPanel(Graphics2D g2,int x,int who){
        int y=8, w=360, h=74;
        Color c = vsColor(who);
        hudPanel(g2,x,y,w,h);
        g2.setColor(new Color(c.getRed(),c.getGreen(),c.getBlue(),235));
        g2.setStroke(new BasicStroke(3f));
        g2.drawRoundRect(x,y,w,h,18,18);
        g2.setStroke(new BasicStroke(1f));

        int hp = who==1 ? vsHp1 : vsHp2;
        double ratio = Math.max(0, Math.min(1.0, hp / (double) VS_MAX_HP));
        Color barColor = ratio > 0.5 ? new Color(60,220,100)
                       : ratio > 0.25 ? new Color(255,200,40) : new Color(255,60,60);
        g2.setFont(new Font("Arial",Font.BOLD,11));
        g2.setColor(Color.WHITE);
        g2.drawString("HEALTH", x+14, y+18);
        g2.drawString(hp + " / " + VS_MAX_HP, x+w-14-g2.getFontMetrics().stringWidth(hp + " / " + VS_MAX_HP), y+18);
        g2.setColor(new Color(255,255,255,40));
        g2.fillRoundRect(x+14, y+22, w-28, 14, 8, 8);
        g2.setColor(barColor);
        g2.fillRoundRect(x+14, y+22, (int)((w-28)*ratio), 14, 8, 8);

        drawVersusPowerChips(g2, x+14, y+42, who);

        int wins = who==1 ? vsRounds1 : vsRounds2;
        for (int i=0;i<VS_WIN_ROUNDS;i++){
            int px = x+w-14-(VS_WIN_ROUNDS-i)*16;
            g2.setColor(i<wins ? c : new Color(255,255,255,40));
            g2.fillOval(px, y+44, 12, 12);
        }
        g2.setFont(new Font("Arial",Font.BOLD,13));
        g2.setColor(c);
        g2.drawString(vsFit(g2, who==1 ? p1Name : p2Name, 170), x+14, y+70);
        g2.setFont(new Font("Arial",Font.PLAIN,12));
        g2.setColor(new Color(200,220,255));
        int pts = who==1 ? score : score2;
        String ps = "Points: " + pts;
        g2.drawString(ps, x+w-14-g2.getFontMetrics().stringWidth(ps), y+70);
    }
''')

# ---------------------------------------------------------------- knockout check reads bars
sub("if (vsKO > 0){                      // knockout freeze",
    "if (vsKO > 0){                      // knockout freeze")  # anchor check only

# ---------------------------------------------------------------- write
brace_after = src.count("{") - src.count("}")
if brace_after != brace_before:
    fail("brace balance changed (%d -> %d); aborting" % (brace_before, brace_after))

shutil.copyfile(PATH, PATH + ".bak_healthbar")
out = src.replace("\n", "\r\n") if crlf else src
open(PATH, "wb").write(out.encode(enc))
print("Health bar applied. Backup: " + PATH + ".bak_healthbar")
