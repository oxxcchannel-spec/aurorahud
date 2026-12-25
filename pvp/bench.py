"""Бои бот против бота на настоящем сервере: печатает, чем пользовались боты каждого набора."""
import subprocess, time, re, sys, os
LOG = "log.txt"
p = subprocess.Popen(["java", "-Xmx3G", "-Daurora.botdebug=true", "-jar", "server.jar", "nogui"], stdin=subprocess.PIPE, stdout=open(LOG, "w"), stderr=subprocess.STDOUT, text=True)
def log(): return open(LOG, encoding="utf-8", errors="replace").read()
def cmd(s, w=0.15):
    p.stdin.write(s + "\n"); p.stdin.flush(); time.sleep(w)
def wait(pat, t):
    t0 = time.time()
    while time.time() - t0 < t:
        if re.search(pat, log()): return True
        if p.poll() is not None: return False
        time.sleep(0.5)
    return False
if not wait(r"Done \(", 300): print("НЕ ЗАПУСТИЛСЯ"); sys.exit(0)
cmd("forceload add -96 -96 96 160", 12)
if os.environ.get("OLD"):
    for x0, z0, x1, z1 in ((-21, 39, 21, 81), (44, 44, 76, 76), (-76, -16, -44, 16)):
        cmd(f"fill {x0} 104 {z0} {x1} 120 {z1} minecraft:barrier")
cmd("function pvp:build/all", 15)
cmd("forceload add -96 -96 96 160", 5)
for x, y, z in ((20, 110, 40), (-20, 115, 80), (44, 104, 44), (0, 105, 60)):
    cmd(f"execute if block {x} {y} {z} minecraft:air run say CLEAN {x} {y} {z}", 0.3)
    cmd(f"execute if block {x} {y} {z} minecraft:barrier run say DIRTY {x} {y} {z}", 0.3)
print("расчистка:", re.findall("(?:CLEAN|DIRTY) [-0-9 ]+", log()))
cmd("forceload add -96 -96 96 160", 3)
cmd("gamerule minecraft:advance_time false")
cmd("tick rate 100")
AR = {"crystal": ("-60 101 8", "-60 101 -8"), "cart": ("-60 101 8", "-60 101 -8"), "spearmace": ("-60 101 72", "-60 101 48"), "spear": ("-60 101 72", "-60 101 48"), "bow": ("0 101 -52", "0 101 -84"),
      "mace": ("60 101 70", "60 101 60"), "uhc": ("0 101 108", "0 101 140")}
kits = os.environ.get("KITS") or "sword axe smp nethpot diapot uhc mace crystal cart bow spear spearmace boxing"
lv = (os.environ.get("LEVELS") or "hard hard").split()
for k in kits.split():
    a, b = AR.get(k, ("0 101 48", "0 101 72"))
    n0 = len(log())
    print(f"##### {k}", flush=True)
    ar = {"crystal":"crystal","cart":"crystal","spear":"joust","spearmace":"joust","bow":"bow","mace":"mace","uhc":"uhc"}.get(k,"arena")
    for fight in range(int(os.environ.get("FIGHTS") or 2)):
        cmd("aurorabot clear silent"); cmd("kill @e[type=!player]"); cmd(f"function pvp:duel/prepare_{ar}", 0.5)
        cmd(f"execute positioned {a} rotated 180 0 run aurorabot spawn {k} {lv[0]} bots 1")
        cmd(f"execute positioned {b} rotated 0 0 run aurorabot spawn {k} {lv[1]} bots 1")
        last = []
        t0 = time.time()
        while time.time() - t0 < 14:
            m0 = len(log()); cmd("aurorabot report", 0.5)
            r = re.findall(r"BOT (.*)", log()[m0:])
            if r: last = r
            if os.environ.get("TRACE"): print("    ~", " || ".join(re.sub(r"ур.*?хп|удары.*сейчас:|\\|.*", "", x) for x in r))
            if len(r) < 2: break
        print(f"бой {fight+1}: {(time.time()-t0)*5:.0f} игровых секунд, живых {len(r)}")
        for l in last: print("  ", l)
    for l in log()[n0:].split("\n"):
        if "DEBUGBOT" in l: print("  ", l[-300:])
    err = [l for l in log()[n0:].split("\n") if re.search(r"ERROR|Exception|^\s+at kz\.", l)]
    for l in err[:12]: print("  !!", l[:240])
cmd("stop", 1)
try: p.wait(40)
except Exception: p.kill()
