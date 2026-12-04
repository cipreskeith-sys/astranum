#!/usr/bin/env python3
"""Usage:  python patch_astranum_v2.py ASTRANUM.java
Needs BossArt.java and CosmosArt.java in the same folder as ASTRANUM.java.
Safe to run whether or not the first patch was applied. Backup: ASTRANUM.java.bak2"""
import re, sys, shutil, os

if len(sys.argv) < 2: sys.exit("Usage: python patch_astranum_v2.py path/to/ASTRANUM.java")
path = sys.argv[1]
raw = open(path, encoding="utf-8", newline="").read()
crlf = "\r\n" in raw
t = raw.replace("\r\n", "\n")
if "CosmosArt.draw" in t: sys.exit("Already patched with v2. Nothing to do.")
folder = os.path.dirname(os.path.abspath(path))
for f in ("BossArt.java", "CosmosArt.java"):
    if not os.path.exists(os.path.join(folder, f)): print("WARNING:", f, "is not in the same folder.")
shutil.copyfile(path, path + ".bak2")
ok, bad = [], []
def done(n, s): (ok if s else bad).append(n)
def sub(name, pat, new, count=1, flags=0):
    global t
    t, n = re.subn(pat, lambda m: new if isinstance(new, str) else new(m), t, count=count, flags=flags)
    done(name, n >= 1); return n
def seg_replace(name, start, end, new):
    global t
    a = t.find(start); b = t.find(end, a + 1)
    if a < 0 or b < 0: done(name, False); return
    t = t[:a] + new + t[b:]; done(name, True)

# 0. Boss art (skipped if already applied)
if "BossArt.draw" not in t:
    ci = t.find("class Boss {"); ds = t.find("void draw(Graphics2D g){", ci); pi = t.find("class Planet3D", ci)
    if ci > 0 and ds > ci and pi > ds:
        end = t.rfind("}", 0, pi)
        new = """void draw(Graphics2D g){
            int bx=(int)x,by=(int)y;
            BossArt.draw(g,bossLevel,planet,bx,by,size,age,phase(),hp/(double)maxHp,state,color);
            if(flash>0){
                g.setColor(new Color(255,255,255,Math.min(150,flash*11)));
                g.fillOval(bx+6,by+6,size-12,size-12);
            }
        }
    """
        t = t[:ds] + new + t[end:]; done("0 boss art", True)
    else: done("0 boss art", False)

# 1. sky palettes come from CosmosArt
sub("1a SKY_TOP", r"static final Color\[\] SKY_TOP = \{.*?\};", "static final Color[] SKY_TOP = CosmosArt.TOP;", flags=re.S)
sub("1b SKY_BOT", r"static final Color\[\] SKY_BOT = \{.*?\};", "static final Color[] SKY_BOT = CosmosArt.BOT;", flags=re.S)

# 2. sun glow very faint (handles original and patch-1 values)
n = sub("2 faint sun", r"new Color\(255,\s*2[34]\d,\s*1[45]\d,\s*(?:255|150)\)\s*,\s*new Color\(255,\s*170,\s*(?:30|40),\s*(?:200|90)\)",
        "new Color(255,225,170,70), new Color(255,160,90,40)", count=2)

# 3. remove the dark vignette from patch 1
t = re.sub(r"\n[ \t]*if \(!ms\)\{\s*g2\.setPaint\(new RadialGradientPaint\(new Point2D\.Float\(GW/2f,GH/2f\).*?g2\.fillRect\(0,0,GW,GH\);\s*\}[ \t]*\n", "\n", t, count=1, flags=re.S)

# 4. drawSpace: bright cosmic backdrop
ds = t.find("void drawSpace(Graphics2D g2){")
ends = [i for i in (t.find("void drawBgPlanets", ds), t.find("void drawSun(Graphics2D g2){", ds)) if i > 0]
if ds > 0 and ends:
    e = min(ends); seg = t[ds:e]
    seg = seg.replace("g2.fillRect(0,0,GW,GH);", "g2.fillRect(0,0,GW,GH);\n        if (!ms) CosmosArt.draw(g2, th);", 1)
    seg = seg.replace("for (Nebula n:nebulas){", "for (Nebula n:nebulas){ if (!ms) continue;", 1)
    seg = seg.replace("int a=90+s.size*55;", "int a=ms?90+s.size*55:55+s.size*28;", 1)
    t = t[:ds] + seg + t[e:]; done("4 drawSpace", "CosmosArt.draw" in seg)
else: done("4 drawSpace", False)

# 5. versus split screen
dl = t.find("void drawSpaceLocal("); el = t.find("void drawSunLocal(", dl)
if dl > 0 and el > dl:
    seg = t[dl:el]
    seg = seg.replace("g2.fillRect(0, yLocal, GW, h);", "g2.fillRect(0, yLocal, GW, h);\n        g2.drawImage(CosmosArt.image(theme), 0, yLocal, GW, h, null);", 1)
    t = t[:dl] + seg + t[el:]; done("5 versus backdrop", "CosmosArt.image" in seg)
else: done("5 versus backdrop", False)

# 6. background planets (softly dimmed, still colorful)
t = t.replace("if (!menuScene()) for (Planet3D p:planets) p.draw(g2);", "if (!menuScene()) drawBgPlanets(g2);")
if "void drawBgPlanets" in t:
    t = t.replace("AlphaComposite.SRC_OVER,0.5f));\n        for (Planet3D p:planets)", "AlphaComposite.SRC_OVER,0.75f));\n        for (Planet3D p:planets)")
    done("6 planets", True)
else:
    helper = """    void drawBgPlanets(Graphics2D g2){
        Composite oc=g2.getComposite();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,0.75f));
        for (Planet3D p:planets) p.draw(g2);
        g2.setComposite(oc);
    }

    """
    i = t.find("void drawSun(Graphics2D g2){")
    if i > 0: t = t[:i] + helper + t[i:]; done("6 planets", True)
    else: done("6 planets", False)

# 7. ship: soft halo + bright engine flame glow
t = re.sub(r"g2\.setColor\(new Color\(8,6,24,90\)\);\s*g2\.fillOval\(px-14,py-10,PW\+28,PH\+20\);\s*", "", t)
fx = """g2.setPaint(new RadialGradientPaint(new Point2D.Float(px+PW/2f,py+PH/2f),60f,new float[]{0f,1f},
            new Color[]{new Color(8,6,30,70),new Color(8,6,30,0)}));
        g2.fillOval(px-30,py-40,PW+60,PH+80);
        float ef=0.85f+0.15f*(float)Math.sin(frameCount*0.5);
        g2.setPaint(new RadialGradientPaint(new Point2D.Float(px-4f,py+PH/2f),32f*ef,new float[]{0f,0.5f,1f},
            new Color[]{new Color(255,250,200,235),new Color(255,170,40,150),new Color(255,110,0,0)}));
        g2.fillOval(px-36,py+PH/2-32,64,64);
        """
sub("7 ship glow", r"(AffineTransform old = g2\.getTransform\(\);\s*g2\.rotate\(tilt)", lambda m: fx + m.group(1))

# 8. brighter exhaust particles
sub("8 exhaust", r"rnd\.nextBoolean\(\)\?new Color\(255,170,40\):new Color\(255,230,120\), 4\)\);",
    "rnd.nextBoolean()?new Color(255,190,60):new Color(255,250,190), 6));")

# 9. glowing gold stars and crystals
star = """class Star extends SpaceObject {
        Star(int x,int y){ super(x,y); }
        @Override boolean isHazard(){ return false; }
        @Override int centerX(){ return x+12; }
        @Override int offscreenX(){ return -50; }
        @Override Rectangle bounds(){ return new Rectangle(x,y,24,24); }
        @Override void draw(Graphics2D g){
            float pulse=0.85f+0.15f*(float)Math.sin(frameCount*0.12+x*0.05);
            g.setPaint(new RadialGradientPaint(x+12f,y+12f,26f*pulse,new float[]{0f,0.45f,1f},
                new Color[]{new Color(255,235,120,210),new Color(255,190,40,90),new Color(255,160,0,0)}));
            g.fillOval(x-14,y-14,52,52);
            int[] xs={x+12,x+16,x+24,x+18,x+20,x+12,x+4,x+6,x,x+8};
            int[] ys={y,y+8,y+9,y+14,y+23,y+18,y+23,y+14,y+9,y+8};
            g.setPaint(new GradientPaint(x,y,new Color(255,248,160),x,y+24,new Color(255,196,20)));
            g.fillPolygon(xs,ys,xs.length);
            g.setColor(new Color(150,80,0));
            g.setStroke(new BasicStroke(1.8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.drawPolygon(xs,ys,xs.length);
            g.setStroke(new BasicStroke(1));
            g.setColor(new Color(255,255,255,210));
            g.fillOval(x+9,y+6,5,4);
        }
    }

    """
crys = """class Crystal extends SpaceObject {
        Crystal(int x,int y){ super(x,y); }
        @Override boolean isHazard(){ return false; }
        @Override int centerX(){ return x+11; }
        @Override int offscreenX(){ return -50; }
        @Override Rectangle bounds(){ return new Rectangle(x,y,22,32); }
        @Override void draw(Graphics2D g){
            g.setPaint(new RadialGradientPaint(x+11f,y+16f,28f,new float[]{0f,0.5f,1f},
                new Color[]{new Color(150,255,255,190),new Color(80,230,255,80),new Color(80,230,255,0)}));
            g.fillOval(x-17,y-12,56,56);
            g.setPaint(new GradientPaint(x,y,new Color(215,255,255),x+22,y+32,new Color(30,150,220)));
            int[] xs={x+11,x+22,x+16,x+6,x};
            int[] ys={y,y+12,y+32,y+25,y+10};
            g.fillPolygon(xs,ys,5);
            g.setColor(new Color(10,60,130));
            g.setStroke(new BasicStroke(1.8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.drawPolygon(xs,ys,5);
            g.setStroke(new BasicStroke(1));
            g.setColor(new Color(255,255,255,190));
            g.drawLine(x+11,y+2,x+11,y+26);
        }
    }

    """
seg_replace("9a star", "class Star extends SpaceObject {", "class Crystal extends SpaceObject {", star)
seg_replace("9b crystal", "class Crystal extends SpaceObject {", "class PowerUp extends SpaceObject {", crys)

# 10. projectile contrast (replaces patch-1 versions, adds if absent)
t = re.sub(r"\n[ \t]*g\.setColor\(new Color\(8,6,24,140\)\); g\.fillRoundRect\(\(int\)x-4,\(int\)y-4,36,14,10,10\);", "", t)
t = re.sub(r"\n[ \t]*g\.setColor\(new Color\(8,6,24,150\)\); g\.fillOval\(\(int\)x-radius-4,\(int\)y-radius-4,radius\*2\+8,radius\*2\+8\);", "", t)
sub("10a bullet", r"Color c=Color\.CYAN;", "Color c=Color.CYAN;\n            g.setColor(new Color(10,20,70,115)); g.fillRoundRect((int)x-3,(int)y-3,34,12,10,10);")
sub("10b enemy shot", r"g\.setColor\(new Color\(color\.getRed\(\),color\.getGreen\(\),color\.getBlue\(\),75\)\);",
    "g.setColor(new Color(10,20,70,120)); g.fillOval((int)x-radius-3,(int)y-radius-3,radius*2+6,radius*2+6);\n            g.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),75));")

# 11. HUD panels
panel = """    void hudPanel(Graphics2D g2,int x,int y,int w,int h){
        int arc=Math.min(18,h/2);
        g2.setPaint(new GradientPaint(0,y,new Color(12,30,92,225),0,y+h,new Color(5,12,50,225)));
        g2.fillRoundRect(x,y,w,h,arc,arc);
        g2.setColor(new Color(60,190,255,60)); g2.setStroke(new BasicStroke(5f));
        g2.drawRoundRect(x,y,w,h,arc,arc);
        g2.setColor(new Color(90,215,255,235)); g2.setStroke(new BasicStroke(2f));
        g2.drawRoundRect(x,y,w,h,arc,arc);
        g2.setColor(new Color(255,255,255,35));
        g2.drawLine(x+arc/2,y+3,x+w-arc/2,y+3);
        g2.setStroke(new BasicStroke(1f));
    }

"""
i = t.find("void drawHeart(")
if i > 0 and "void hudPanel(" not in t: t = t[:i] + panel + t[i:]; done("11a hudPanel method", True)
else: done("11a hudPanel method", "void hudPanel(" in t)
sub("11b main HUD (1-2 panels)", r"g2\.setColor\(new Color\(0,0,0,140\)\);\s*g2\.fillRoundRect\((\d+),(\d+),380,86,18,18\);",
    lambda m: "hudPanel(g2,%s,%s,380,86);" % (m.group(1), m.group(2)), count=2)
sub("11c boss bar", r"g2\.setColor\(new Color\(0,0,0,190\)\);\s*g2\.fillRoundRect\(x-14,y-14,w\+28,64,14,14\);", "hudPanel(g2,x-14,y-14,w+28,64);")
sub("11d power-up chips", r"g2\.setColor\(new Color\(0,0,0,150\)\);\s*g2\.fillRoundRect\(12,y-18,180,24,12,12\);", "hudPanel(g2,12,y-18,180,24);")
sub("11e versus HUD", r"g2\.setColor\(new Color\(0,0,0,160\)\);\s*g2\.fillRoundRect\(10, (8|half\+8), 360, 74, 16, 16\);",
    lambda m: "hudPanel(g2,10,%s,360,74);" % m.group(1), count=2)

out = t.replace("\n", "\r\n") if crlf else t
open(path, "w", encoding="utf-8", newline="").write(out)
print("APPLIED:", *ok, sep="\n  ")
if bad: print("COULD NOT APPLY (send me this list):", *bad, sep="\n  ")
print("\nBackup:", path + ".bak2")
