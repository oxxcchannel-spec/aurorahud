# Постройки карты: рисуем воксели в памяти и сжимаем в команды fill. Выполняется внутри gen.py.
import math
import random

R = random.Random(20261225)


class Vox:
    """Набор блоков: последний поставленный побеждает, на выходе — минимум команд fill."""

    def __init__(self):
        self.d = {}

    def set(self, x, y, z, b):
        self.d[(x, y, z)] = b

    def get(self, x, y, z):
        return self.d.get((x, y, z))

    def box(self, a, b, block):
        for x in range(min(a[0], b[0]), max(a[0], b[0]) + 1):
            for y in range(min(a[1], b[1]), max(a[1], b[1]) + 1):
                for z in range(min(a[2], b[2]), max(a[2], b[2]) + 1):
                    self.d[(x, y, z)] = block(x, y, z) if callable(block) else block

    def cmds(self):
        # блоки, которым нужна опора (факелы, цветы, таблички), ставим последними
        late = {k: v for k, v in self.d.items() if soft(v)}
        out = self._fills({k: v for k, v in self.d.items() if k not in late})
        return out + [f"setblock {x} {y} {z} {b}" for (x, y, z), b in sorted(late.items(), key=lambda t: t[0][1])]

    @staticmethod
    def _fills(d):
        left = dict(d)
        out = []
        for key in sorted(d, key=lambda k: (k[1], k[2], k[0])):
            if key not in left:
                continue
            b = left[key]
            x0, y0, z0 = key
            x1 = x0
            while x1 - x0 < 60 and left.get((x1 + 1, y0, z0)) == b:
                x1 += 1
            z1 = z0
            while z1 - z0 < 60 and all(left.get((x, y0, z1 + 1)) == b for x in range(x0, x1 + 1)):
                z1 += 1
            y1 = y0
            while (x1 - x0 + 1) * (z1 - z0 + 1) * (y1 - y0 + 2) < 32000 and all(
                    left.get((x, y1 + 1, z)) == b for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)):
                y1 += 1
            for x in range(x0, x1 + 1):
                for y in range(y0, y1 + 1):
                    for z in range(z0, z1 + 1):
                        del left[(x, y, z)]
            out.append(f"setblock {x0} {y0} {z0} {b}" if (x0, y0, z0) == (x1, y1, z1) else f"fill {x0} {y0} {z0} {x1} {y1} {z1} {b}")
        return out


SOFT = ("sign", "banner", "torch", "lantern[", "_carpet", "short_grass", "fern", "poppy", "dandelion", "cornflower", "oxeye", "allium", "azure_bluet",
        "candle", "ladder", "button", "chain", "end_rod", "amethyst_cluster", "vine", "lily_pad", "flower", "tulip", "rail")


def soft(b):
    return any(s in b for s in SOFT) and "sea_lantern" not in b


def M(b):
    return "minecraft:" + b


AIR = M("air")
BAR = M("barrier")


def noise(x, z, seed=0):
    """Плавный шум 0..1 без библиотек."""
    def h(i, j):
        n = math.sin(i * 127.1 + j * 311.7 + seed * 74.7) * 43758.5453
        return n - math.floor(n)
    i, j = math.floor(x), math.floor(z)
    fx, fz = x - i, z - j
    fx, fz = fx * fx * (3 - 2 * fx), fz * fz * (3 - 2 * fz)
    return (h(i, j) * (1 - fx) + h(i + 1, j) * fx) * (1 - fz) + (h(i, j + 1) * (1 - fx) + h(i + 1, j + 1) * fx) * fz


def pick(*w):
    """Случайный блок с весами: pick(("stone", 5), ("andesite", 1))."""
    t = R.uniform(0, sum(k for _, k in w))
    for b, k in w:
        t -= k
        if t <= 0:
            return M(b)
    return M(w[-1][0])


def underside(v, cx, cz, rad, y, depth, stone, gem="amethyst_block"):
    """Низ летающего острова: сужается вниз неровным конусом."""
    for k in range(depth):
        r = rad * (1 - (k / depth) ** 1.6) - 0.5
        for x in range(int(cx - rad) - 1, int(cx + rad) + 2):
            for z in range(int(cz - rad) - 1, int(cz + rad) + 2):
                if math.hypot(x - cx, z - cz) <= r - noise(x / 4, z / 4, k // 3) * (1.5 + k * 0.35):
                    v.set(x, y - k, z, M(gem) if noise(x / 2.3, z / 2.3, 9 + k // 2) > 0.86 else stone(k))


def wsign(x, y, z, facing, lines, func=None, color="gold"):
    return f"setblock {x} {y} {z} minecraft:dark_oak_wall_sign[facing={facing}]{sign_text(lines, color, func)}"


def board(x0, y, z, facing, items, step=2):
    """Ряд табличек на стене."""
    out = []
    for i, (f, t, lines, color) in enumerate(items):
        dx, dz = (step * i, 0) if facing in ("north", "south") else (0, step * i)
        out.append(wsign(x0 + dx, y, z + dz, facing, [t] + lines, f, color))
    return out


def deco_item(x, y, z, item_id, yaw=0, scale=0.9, extra=""):
    return ('summon minecraft:item_display %s %s %s {Tags:["pvp_deco"],Rotation:[%df,0f],item_display:"fixed",item:{id:"minecraft:%s",count:1%s},'
            'transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[%sf,%sf,%sf]},brightness:{sky:15,block:15}}'
            % (x, y, z, yaw, item_id, extra, scale, scale, scale))


def deco_text(x, y, z, text, yaw=0, scale=2.0):
    return ('summon minecraft:text_display %s %s %s {Tags:["pvp_deco"],Rotation:[%df,0f],text:%s,background:0,shadow:1b,alignment:"center",line_width:400,'
            'transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[%sf,%sf,%sf]},brightness:{sky:15,block:15}}'
            % (x, y, z, yaw, text, scale, scale, scale))


def place(name, v, extra=(), reset=None, area=None):
    """build/<name> — вся постройка, duel/prepare_<name> — только поле боя."""
    fn(f"build/{name}", v.cmds() + list(extra))
    if reset is not None:
        (x0, z0, x1, z1) = area
        lines = [f"execute positioned {(x0 + x1) // 2} 101 {(z0 + z1) // 2} run kill @e[type=#pvp:junk,distance=..45]"]
        for y0, y1 in ((101, 108), (109, 116), (117, 124)):
            lines.append(fill((x0, y0, z0), (x1, y1, z1), "minecraft:air", "replace #pvp:mess"))
        fn(f"duel/prepare_{name}", lines + reset)


# За стенами с табличками стоит барьер: проломанная стена не должна выпускать с арены.
# То, что бойцы оставляют на поле. Стены и декор в список не входят.
files[f"data/{NS}/tags/block/mess.json"] = json.dumps({"values": [
    "minecraft:cobblestone", "#minecraft:planks", "minecraft:obsidian", "minecraft:cobweb", "minecraft:lava", "minecraft:water", "minecraft:fire",
    "minecraft:soul_fire", "minecraft:respawn_anchor", "minecraft:glowstone", "minecraft:rail"]}, indent=1)

# ================================================================= лобби
v = Vox()
v.box((-16, 80, -16), (16, 122, 18), AIR)
LX0, LX1, LZ0, LZ1 = -7, 7, -6, 8
underside(v, 0, 1, 14, 98, 15, lambda k: pick(("deepslate", 5), ("cobbled_deepslate", 2), ("blackstone", 1), ("tuff", 1)))
for x in range(-14, 15):
    for z in range(-13, 16):
        r = math.hypot(x, z - 1)
        if r <= 13.4:
            v.set(x, 99, z, M("deepslate_tiles"))
            v.set(x, 100, z, M("purple_concrete") if 12.6 < r else pick(("moss_block", 4), ("grass_block", 5), ("rooted_dirt", 0.4)))
            if 9.5 < r < 12.4 and R.random() < 0.28:
                v.set(x, 101, z, pick(("short_grass", 6), ("allium", 2), ("fern", 2), ("azure_bluet", 1)))
        elif r <= 14:
            v.set(x, 100, z, M("polished_blackstone_brick_slab[type=top]"))
# пол зала
for x in range(LX0, LX1 + 1):
    for z in range(LZ0, LZ1 + 1):
        a, c = abs(x), abs(z - 1)
        b = "polished_blackstone_bricks"
        if a + c <= 2:
            b = "amethyst_block"
        elif a + c in (4, 5):
            b = "purpur_block"
        elif (x + z) % 4 == 0 and a + c > 6:
            b = "polished_deepslate"
        v.set(x, 100, z, M(b))
        v.box((x, 101, z), (x, 112, z), AIR)
for x, z in ((-4, -3), (4, -3), (-4, 5), (4, 5)):
    v.set(x, 100, z, M("pearlescent_froglight"))
# стены: тёмный камень, окна из фиолетового стекла, над ними балки
for x in range(LX0, LX1 + 1):
    for z in (LZ0, LZ1):
        for y in range(101, 107):
            v.set(x, y, z, M("deepslate_tiles") if y < 105 else (M("purple_stained_glass") if y == 105 else M("purpur_block")))
for z in range(LZ0, LZ1 + 1):
    for x in (LX0, LX1):
        for y in range(101, 107):
            v.set(x, y, z, M("deepslate_tiles") if y < 105 else (M("purple_stained_glass") if y == 105 else M("purpur_block")))
for x, z in ((LX0, LZ0), (LX1, LZ0), (LX0, LZ1), (LX1, LZ1), (0, LZ0)):
    v.box((x, 101, z), (x, 107, z), M("purpur_pillar"))
    v.set(x, 108, z, M("pearlescent_froglight"))
v.box((0, 101, LZ0), (0, 104, LZ0), M("deepslate_tiles"))
for i in range(4):
    # купол из балок
    y, k = 107 + i, i * 2
    for x in range(LX0 + k, LX1 - k + 1):
        for z in (LZ0 + k, LZ1 - k):
            v.set(x, y, z, M("polished_blackstone_brick_slab[type=bottom]") if i else M("polished_blackstone_bricks"))
    for z in range(LZ0 + k, LZ1 - k + 1):
        for x in (LX0 + k, LX1 - k):
            v.set(x, y, z, M("polished_blackstone_brick_slab[type=bottom]") if i else M("polished_blackstone_bricks"))
for x, z in ((LX0, LZ0), (LX1, LZ0), (LX0, LZ1), (LX1, LZ1)):
    v.set(x, 107, z, M("purpur_pillar"))
# барьер, чтобы не выпасть, и деревья на острове
for a in range(0, 360, 2):
    x, z = round(14 * math.cos(math.radians(a))), round(1 + 14 * math.sin(math.radians(a)))
    v.box((x, 101, z), (x, 116, z), BAR)


def cherry(v, x, y, z, h=4, wood="cherry_log", leaf="cherry_leaves[persistent=true]", rad=2.6):
    for k in range(h):
        v.set(x, y + k, z, M(wood))
    for dx in range(-3, 4):
        for dy in range(-1, 3):
            for dz in range(-3, 4):
                if math.sqrt(dx * dx + (dy * 1.4) ** 2 + dz * dz) < rad - noise(x + dx * 0.9, z + dz * 0.9, dy) * 0.7:
                    p = (x + dx, y + h - 1 + dy, z + dz)
                    if v.get(*p) in (None, AIR) or soft(v.get(*p)):
                        v.set(*p, M(leaf))


for x, z in ((-10, -5), (10, -4), (-10, 7), (10, 8)):
    cherry(v, x, 101, z, 4)

lob = ["kill @e[tag=pvp_deco,x=-20,y=80,z=-20,dx=40,dy=50,dz=45]"]
lob.append(deco_text(0.5, 105.1, -4.4, '[{text:"AURORA ",color:"light_purple",bold:true},{text:"PvP",color:"white",bold:true}]', 0, 2.6))
SHOW = {"sword": "diamond_sword", "axe": "diamond_axe", "smp": "netherite_sword", "nethpot": "splash_potion", "diapot": "splash_potion", "uhc": "lava_bucket",
        "mace": "mace", "crystal": "end_crystal", "cart": "tnt_minecart", "bow": "bow", "spear": "netherite_spear", "spearmace": "mace", "boxing": "leather_boots"}
POTC = {"nethpot": "strong_strength", "diapot": "strong_healing"}
lob += [wsign(-4, 104, -5, "south", ["💾 Раскладка", "разложи набор", "и нажми —", "сохранится"], "kit/save_layout", "light_purple"),
        wsign(4, 104, -5, "south", ["↺ Раскладка", "вернуть", "обычную", ""], "kit/reset_layout", "gray")]
for i, k in enumerate(KITS):
    title, color, lines, _ = KITS[k]
    if k == "spearmace":
        # тринадцатый набор — по центру, над остальными
        lob += [wsign(0, 104, -5, "south", ["Копьё+булава"] + lines, f"kit/{k}", color), deco_item(-1.2, 104.5, -4.93, "netherite_spear", 0, 0.42),
                deco_item(2.0, 104.5, -4.93, "mace", 0, 0.42)]
        continue
    i -= i > list(KITS).index("spearmace")
    x, y = -5 + (i % 6) * 2, 103 if i < 6 else 102
    lob.append(wsign(x, y, -5, "south", [title] + lines, f"kit/{k}", color))
    ex = ',components:{"minecraft:potion_contents":{potion:"minecraft:%s"}}' % POTC[k] if k in POTC else ""
    lob.append(deco_item(x + 1.0 if i < 6 else x + 1.0, 103.5 if i < 6 else 102.5, -4.93, SHOW[k], 0, 0.42, ex))
lob.append(wsign(6, 104, 1, "west", ["🤖 БОТЫ", "раунды до 3", "с твоим", "набором"], None, "light_purple"))
east = [("pbot/smart", "🧠 Умный", ["подстраивается", "под тебя"], "aqua"), ("pbot/easy", "Лёгкий", ["медленный,", "мажет"], "green"),
        ("pbot/normal", "Средний", ["стрейф, щит,", "яблоки"], "yellow"), ("pbot/hard", "Сложный", ["криты, w-tap,", "приёмы набора"], "red"),
        ("pbot/master", "Мастер", ["почти без", "ошибок"], "dark_red"), ("pbot/two", "2 × Сложный", ["бой 1 на 2", ""], "red"),
        ("pbot/ffa", "Бот vs бот", ["дерутся между", "собой"], "light_purple"), ("wave/start", "🌊 Волны", ["всё больше и", "сильнее"], "aqua"),
        ("util/setup", "⚙ Свой бой", ["набор, уровень,", "раунды"], "gold"), ("util/clear_bots", "✖ Убрать всех", ["ботов и", "манекены"], "red")]
for i, (f, t, lines, color) in enumerate(east):
    lob.append(wsign(6, 103 if i < 5 else 102, -4 + (i % 5) * 2, "west", [t] + lines, f, color))
lob.append(wsign(-6, 104, 1, "east", ["🗺 АРЕНЫ", "клик —", "телепорт", ""], None, "light_purple"))
west = [("tp/arena", "▶ Колизей", ["бои с ботами", "и волны"], "gold"), ("tp/uhc", "▶ UHC-лес", ["холмы, пруд,", "деревья"], "green"),
        ("tp/mace", "▶ Булава", ["башни", ""], "aqua"), ("tp/crystal", "▶ Кристаллы", ["обсидиан", ""], "light_purple"),
        ("tp/joust", "▶ Турнир", ["копья и кони", ""], "aqua"), ("tp/bow", "▶ Тир", ["лук, мишени", ""], "green"),
        ("tp/dummies", "▶ Манекены", ["урон и комбо", ""], "gold"), ("util/heal", "❤ Лечение", ["", ""], "red"),
        ("util/score", "🏆 Мои бои", ["победы по", "наборам"], "gold"), ("util/reset_stats", "⟲ Статистика", ["обнулить", ""], "gray")]
for i, (f, t, lines, color) in enumerate(west):
    lob.append(wsign(-6, 103 if i < 5 else 102, 6 - (i % 5) * 2, "east", [t] + lines, f, color))
south = [("drill/shield", "🛡 Бот за щитом", ["учим топор", "и булаву"], "aqua"), ("drill/dodge", "🏃 Уклонист", ["не бьёт, учим", "прицел"], "green"),
         ("util/keepinv", "Вещи", ["после смерти", "вкл/выкл"], "yellow"), ("util/regen", "Регенерация", ["вкл/выкл", "(для UHC)"], "yellow"),
         ("util/daynight", "☀ День/ночь", ["", ""], "yellow"), ("util/menu", "☰ Меню", ["окно со всеми", "кнопками"], "light_purple")]
for i, (f, t, lines, color) in enumerate(south):
    lob.append(wsign(5 - i * 2, 103, 7, "north", [t] + lines, f, color))
lob += [wsign(3, 102, 7, "north", ["Меню всегда", "Esc → Aurora PvP", "или звезда (ПКМ)", ""], "util/menu", "light_purple"),
        wsign(-1, 102, 7, "north", ["Правила", "проиграл раунд —", "сразу новый,", "вещи целы"], None, "light_purple"),
        wsign(-5, 102, 7, "north", ["С другом", "Открыть для", "сети (LAN)", "или Playit"], None, "light_purple")]
place("lobby", v, lob)

# ================================================================= Колизей: центр (0, 60), радиус поля 20
v = Vox()
CX, CZ, CR = 0, 60, 20
underside(v, CX, CZ, 27, 98, 18, lambda k: pick(("deepslate", 5), ("cobbled_deepslate", 2), ("tuff", 1), ("blackstone", 1)))
for x in range(-28, 29):
    for z in range(32, 89):
        dx, dz = x - CX, z - CZ
        r, a = math.hypot(dx, dz), (math.degrees(math.atan2(dz, dx)) + 360) % 360
        if r > 27.5:
            continue
        v.set(x, 99, z, M("deepslate_tiles"))
        if r <= CR + 0.5:
            sec = int(((a + 22.5) % 360) // 45)
            b = "polished_deepslate" if (int(r) // 4 + sec) % 2 else "deepslate_tiles"
            if r < 1.2:
                b = "pearlescent_froglight"
            elif r < 3:
                b = "amethyst_block"
            elif r < 4.2 or 11.4 < r < 12.4:
                b = "purpur_block"
            elif abs((a % 45) - 0) < 60 / max(r, 1) and r < 19:
                b = "polished_blackstone"
            if 15.2 < r < 16.2 and int(a) % 45 < 4:
                b = "pearlescent_froglight"
            v.set(x, 100, z, M(b))
            v.box((x, 101, z), (x, 126, z), AIR)
        else:
            # трибуны ступенями
            step = int(r - CR - 0.5)
            top = 103 + step // 2
            gate = abs(dx) <= 2 or abs(dz) <= 2
            for y in range(100, top + 1):
                v.set(x, y, z, M("polished_blackstone_bricks") if y == top or step == 0 else M("deepslate_bricks"))
            if step == 0:
                v.set(x, 103, z, M("purple_stained_glass") if int(a) % 15 > 3 else M("purpur_pillar"))
            elif step % 2 == 0 and R.random() < 0.16:
                v.set(x, top + 1, z, pick(("purple_candle[candles=3,lit=true]", 2), ("magenta_candle[candles=2,lit=true]", 1), ("purple_carpet", 3)))
            v.box((x, top + (2 if step else 1), z), (x, 126, z), AIR) if step else None
            if step == 6 and int(a) % 30 < 4:
                v.box((x, 100, z), (x, 111, z), M("purpur_pillar"))
                v.set(x, 112, z, M("pearlescent_froglight"))
for x in range(-21, 22):
    for z in range(39, 82):
        r = math.hypot(x, z - CZ)
        if CR + 0.5 < r <= CR + 1.5:
            v.box((x, 104, z), (x, 130, z), BAR)
# щит с табличками у входа игрока: смотрит внутрь поля
v.box((-8, 100, 40), (8, 104, 40), M("polished_blackstone_bricks"))
v.box((-8, 105, 40), (8, 130, 40), BAR)
v.box((-8, 104, 40), (8, 104, 40), M("purpur_block"))
v.box((-7, 101, 41), (7, 126, 41), AIR)
v.box((-7, 100, 41), (7, 100, 41), M("purpur_block"))
ARENA_SIGNS = board(-6, 102, 41, "south", [("tp/lobby", "◀ Лобби", ["", ""], "gray"), ("pbot/smart", "🧠 Умный", ["твоим набором", ""], "aqua"),
                                           ("pbot/hard", "Сложный", ["твоим набором", ""], "red"), ("pbot/master", "Мастер", ["твоим набором", ""], "dark_red"),
                                           ("wave/start", "🌊 Волны", ["старт", ""], "aqua"), ("wave/stop", "■ Стоп", ["волн", ""], "gray"),
                                           ("util/heal", "❤ Лечение", ["", ""], "red")])
floor = Vox()
floor.d = {k: b for k, b in v.d.items() if k[1] == 100 and math.hypot(k[0], k[2] - CZ) <= CR + 0.5}
place("arena", v, ARENA_SIGNS, floor.cmds() + ARENA_SIGNS, (-20, 41, 20, 80))

# ================================================================= манекены
v = Vox()
for x in range(46, 75):
    for z in range(-14, 15):
        edge = x in (46, 74) or z in (-14, 14)
        v.set(x, 99, z, M("deepslate_tiles"))
        v.set(x, 100, z, M("dark_oak_planks") if edge else (M("stripped_dark_oak_log[axis=x]") if (z + 14) % 5 == 0 else pick(("polished_andesite", 6), ("andesite", 2), ("stone_bricks", 1))))
        v.box((x, 101, z), (x, 118, z), BAR if edge else AIR)
        if edge:
            v.set(x, 101, z, M("dark_oak_fence"))
underside(v, 60, 0, 15, 98, 9, lambda k: pick(("stone", 4), ("andesite", 2), ("tuff", 1)))
for x in range(50, 71, 5):
    v.set(x, 100, -6, M("red_concrete"))
    v.set(x, 100, 0, M("ochre_froglight"))
for x, z in ((48, -12), (72, -12), (48, 12), (72, 12)):
    v.box((x, 101, z), (x, 104, z), M("dark_oak_log"))
    v.set(x, 105, z, M("ochre_froglight"))
v.box((52, 101, 13), (68, 103, 13), M("stripped_dark_oak_log[axis=x]"))
place("dummies", v, board(53, 102, 12, "north", [("tp/lobby", "◀ Лобби", ["", ""], "gray"), ("dummy/spawn_row", "Манекены", ["5 штук", "без брони"], "gold"),
                                                 ("dummy/spawn_armored", "В броне", ["незерит", "защита IV"], "gold"), ("dummy/spawn_moving", "Бегающий", ["ходит", "сам по себе"], "gold"),
                                                 ("drill/dodge", "Уклонист", ["бот-игрок", "не бьёт"], "green"), ("dummy/clear", "✖ Убрать", ["манекены", ""], "red"),
                                                 ("util/reset_combo", "⟲ Рекорд", ["комбо", ""], "gray")]))

# ================================================================= кристаллы: поле 31×31, вокруг остров Края
v = Vox()
underside(v, -60, 0, 23, 98, 15, lambda k: pick(("end_stone", 6), ("end_stone_bricks", 1)), "crying_obsidian")
for x in range(-84, -35):
    for z in range(-24, 25):
        dx, dz = x + 60, z
        r, m = math.hypot(dx, dz), max(abs(dx), abs(dz))
        if m <= 15:
            v.set(x, 99, z, M("bedrock"))
            v.set(x, 100, z, M("obsidian"))
            v.box((x, 101, z), (x, 126, z), AIR)
        elif r <= 23.4 or m <= 17:
            v.set(x, 99, z, M("end_stone"))
            h = 0 if m <= 17 else int(noise(x / 5, z / 5, 3) * 3.2)
            v.set(x, 100, z, M("end_stone_bricks") if m <= 17 else M("end_stone"))
            for y in range(101, 101 + h):
                v.set(x, y, z, pick(("end_stone", 5), ("end_stone_bricks", 1)))
            if m == 16:
                v.box((x, 99, z), (x, 130, z), BAR)
            if m == 17:
                v.set(x, 101, z, M("purpur_block") if (x + z) % 2 else M("end_stone_brick_wall"))
for x, z in ((-79, -8), (-79, 9), (-41, -9), (-41, 8), (-60, -20), (-60, 20)):
    h = R.randint(9, 15)
    v.box((x - 1, 100, z), (x + 1, 100 + h, z), M("obsidian"))
    v.box((x, 100, z - 1), (x, 100 + h, z + 1), M("obsidian"))
    v.set(x, 101 + h, z, M("bedrock"))
    v.set(x, 102 + h, z, M("magenta_stained_glass"))
    v.set(x, 100 + h - 3, z - 1, M("pearlescent_froglight"))
CR_SIGNS = board(-67, 102, 15, "north", [("tp/lobby", "◀ Лобби", ["", ""], "gray"), ("pbot/crystal_hard", "Бой", ["кристаллы,", "сложный"], "light_purple"),
                                         ("pbot/crystal_smart", "🧠 Умный", ["кристаллы", ""], "aqua"), ("pbot/cart_hard", "Вагонетки", ["бот,", "сложный"], "red"),
                                         ("dummy/spawn_crystal", "Цель", ["тотемы, стоит", "на месте"], "light_purple"), ("util/reset_crystal", "↺ Сброс", ["арены", ""], "yellow"),
                                         ("kit/crystal", "Набор", ["кристаллы", ""], "light_purple"), ("util/heal", "❤ Лечение", ["", ""], "red")])
# таблички держит обсидиан: он не взрывается
v.box((-68, 101, 16), (-52, 103, 16), M("obsidian"))
v.box((-68, 104, 16), (-52, 104, 16), M("purpur_slab[type=bottom]"))
v.box((-68, 105, 16), (-52, 130, 16), BAR)
v.box((-68, 101, 17), (-52, 105, 17), BAR)
place("crystal", v, CR_SIGNS, [fill((-75, 101, -15), (-45, 125, 15), "minecraft:air"), fill((-75, 100, -15), (-45, 100, 15), "minecraft:obsidian")] + CR_SIGNS, (-75, -15, -45, 15))

# ================================================================= тир: x -12..12, z -95..-45
v = Vox()
for x in range(-15, 16):
    for z in range(-98, -41):
        m = max(abs(x) - 12, -95 - z, z + 45)
        v.set(x, 99, z, M("deepslate_tiles"))
        if m <= 0:
            path = abs(x + 3 * math.sin(z / 9)) < 2.2
            v.set(x, 100, z, pick(("dirt_path", 5), ("coarse_dirt", 1)) if path else pick(("moss_block", 3), ("grass_block", 6), ("rooted_dirt", 0.3)))
            v.box((x, 101, z), (x, 122, z), AIR)
            if not path and R.random() < 0.1:
                v.set(x, 101, z, pick(("short_grass", 6), ("fern", 3), ("poppy", 1)))
        else:
            h = 1 + int(noise(x / 4, z / 4, 5) * 3) + (m > 1)
            for y in range(100, 100 + h + 1):
                v.set(x, y, z, pick(("mossy_cobblestone", 3), ("stone", 3), ("moss_block", 3)))
            if m == 1:
                v.box((x, 101, z), (x, 126, z), BAR)
underside(v, 0, -70, 15, 98, 9, lambda k: pick(("stone", 5), ("mossy_cobblestone", 1)))
for x, z, w in ((-7, -58, 2), (5, -63, 3), (-3, -70, 2), (7, -76, 2), (-8, -79, 3), (2, -84, 2)):
    v.box((x, 101, z), (x + w, 102, z), lambda *_: pick(("mossy_stone_bricks", 3), ("stone_bricks", 3), ("cracked_stone_bricks", 1)))
for x in range(-10, 11, 4):
    v.box((x, 101, -94), (x, 104, -94), M("target"))
for x, z in ((-13, -52), (13, -58), (-13, -68), (13, -74), (-13, -86), (13, -90)):
    cherry(v, x, 102, z, 6, "oak_log", "oak_leaves[persistent=true]", 3.2)
BOW_SIGNS = board(-6, 102, -45, "north", [("tp/lobby", "◀ Лобби", ["", ""], "gray"), ("pbot/bow_duel", "Дуэль", ["с лучником,", "сложный"], "aqua"),
                                         ("pbot/bow_smart", "🧠 Умный", ["лучник", ""], "aqua"), ("dummy/spawn_targets", "Мишени", ["15, 30, 45", "блоков"], "green"),
                                         ("dummy/spawn_moving_targets", "Бегающие", ["мишени", ""], "green"), ("dummy/clear", "✖ Убрать", ["мишени", ""], "red"),
                                         ("kit/bow", "Набор", ["лук", ""], "green")])
v.box((-7, 101, -44), (7, 103, -44), M("mud_bricks"))
v.box((-8, 101, -43), (8, 104, -43), BAR)
place("bow", v, BOW_SIGNS, BOW_SIGNS, (-12, -95, 12, -46))

# ================================================================= булава: зал испытаний под открытым небом
v = Vox()
MX, MZ = 60, 60
underside(v, MX, MZ, 19, 98, 13, lambda k: pick(("tuff", 5), ("polished_tuff", 1), ("deepslate", 1)), "waxed_oxidized_copper")
for x in range(41, 80):
    for z in range(41, 80):
        dx, dz = x - MX, z - MZ
        m, r = max(abs(dx), abs(dz)), math.hypot(dx, dz)
        if m > 16 and r > 19.4:
            continue
        v.set(x, 99, z, M("tuff_bricks"))
        if m <= 15:
            b = "polished_tuff" if (x // 3 + z // 3) % 2 else "tuff_bricks"
            if m in (6, 12):
                b = "waxed_cut_copper"
            if r < 1.2:
                b = "chiseled_tuff_bricks"
            if (abs(dx), abs(dz)) in ((6, 6), (12, 12), (12, 0), (0, 12)):
                b = "waxed_copper_bulb[lit=true]"
            v.set(x, 100, z, M(b))
            v.box((x, 101, z), (x, 128, z), AIR)
        else:
            v.box((x, 100, z), (x, 101, z), M("tuff_bricks"))
            if m == 16:
                v.box((x, 101, z), (x, 134, z), BAR)
            else:
                v.set(x, 102, z, M("waxed_oxidized_cut_copper_slab"))
for cx, cz, h in ((49, 49, 112), (71, 49, 108), (49, 66, 106)):
    # башни стоят по краям: центр свободен для боя
    for x in range(cx - 1, cx + 2):
        for z in range(cz - 1, cz + 2):
            for y in range(101, h):
                v.set(x, y, z, M("waxed_oxidized_copper") if (x, z) != (cx, cz) and y % 5 == 0 else M("tuff_bricks"))
            v.set(x, h, z, M("waxed_cut_copper"))
    v.set(cx, h, cz, M("waxed_copper_bulb[lit=true]"))
    for y in range(101, h + 1):
        v.set(cx, y, cz + 2, M("ladder[facing=south]"))
        v.set(cx, y, cz + 1, M("tuff_bricks"))
v.box((53, 101, 76), (67, 103, 76), M("tuff_bricks"))
v.box((53, 103, 76), (67, 103, 76), M("waxed_cut_copper"))
v.box((52, 101, 77), (68, 104, 77), BAR)
MACE_SIGNS = board(54, 102, 75, "north", [("tp/lobby", "◀ Лобби", ["", ""], "gray"), ("pbot/mace_hard", "Бой", ["булава,", "сложный"], "red"),
                                          ("pbot/mace_smart", "🧠 Умный", ["булава", ""], "aqua"), ("drill/mace_shield", "Бот за щитом", ["топор, потом", "булава"], "aqua"),
                                          ("dummy/spawn_mace", "Манекены", ["у башен", ""], "gold"), ("kit/mace", "Набор", ["булава", ""], "aqua"),
                                          ("util/heal", "❤ Лечение", ["", ""], "red")])
place("mace", v, MACE_SIGNS, MACE_SIGNS, (45, 45, 75, 75))

# ================================================================= турнирное поле: копья и кони
v = Vox()
for x in range(-84, -35):
    for z in range(36, 85):
        dx, dz = x + 60, z - 60
        m = max(abs(dx), abs(dz))
        if m > 24 or (m > 20 and math.hypot(dx, dz) > 31):
            continue
        v.set(x, 99, z, M("dirt"))
        if m <= 20:
            lane = abs(dx) <= 3
            v.set(x, 100, z, pick(("dirt_path", 5), ("coarse_dirt", 2), ("packed_mud", 1)) if lane else pick(("grass_block", 9), ("moss_block", 1), ("coarse_dirt", 0.6)))
            v.box((x, 101, z), (x, 122, z), AIR)
        else:
            v.set(x, 100, z, M("grass_block"))
            if m == 21:
                v.box((x, 101, z), (x, 126, z), BAR)
            if m == 22:
                v.set(x, 101, z, M("oak_fence"))
underside(v, -60, 60, 24, 98, 13, lambda k: pick(("dirt", 3), ("stone", 5), ("coarse_dirt", 1)), "mossy_cobblestone")
for i, (x, z) in enumerate(((-83, 48), (-83, 60), (-83, 72), (-38, 48), (-38, 60), (-38, 72))):
    # шатры по бокам
    c1, c2 = (("purple_wool", "white_wool"), ("blue_wool", "white_wool"), ("red_wool", "yellow_wool"))[i % 3]
    for k in range(3):
        for a in range(-2 + k, 3 - k):
            for q in range(-2 + k, 3 - k):
                v.set(x + a + (1 if x < -60 else -1), 103 + k, z + q, M(c1 if (a + q) % 2 else c2))
    for a, q in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
        v.box((x + a + (1 if x < -60 else -1), 101, z + q), (x + a + (1 if x < -60 else -1), 102, z + q), M("oak_fence"))
    v.set(x + (1 if x < -60 else -1), 106, z, M("ochre_froglight"))
v.box((-67, 101, 81), (-53, 103, 81), M("mud_bricks"))
v.box((-67, 103, 81), (-53, 103, 81), M("packed_mud"))
v.box((-68, 101, 82), (-52, 105, 82), BAR)
JO_SIGNS = board(-66, 102, 80, "north", [("tp/lobby", "◀ Лобби", ["", ""], "gray"), ("pbot/spear_hard", "Бой", ["копья,", "сложный"], "red"),
                                         ("pbot/spear_smart", "🧠 Умный", ["копья", ""], "aqua"), ("util/horse", "🐎 Конь", ["в броне", ""], "aqua"),
                                         ("bot/spawn_rider", "Всадник", ["на коне-зомби", ""], "red"), ("dummy/spawn_joust", "Манекены", ["у дорожки", ""], "gold"),
                                         ("kit/spear", "Набор", ["копьё", ""], "aqua")])
JO_SIGNS += board(-62, 101, 80, "north", [("pbot/spearmace_hard", "🔱🔨 Бой", ["копьё+булава,", "сложный"], "red"),
                                          ("pbot/spearmace_smart", "🔱🔨 Умный", ["копьё+булава", ""], "aqua"), ("kit/spearmace", "🔱🔨 Набор", ["копьё+булава", ""], "aqua")])
place("joust", v, JO_SIGNS, JO_SIGNS, (-80, 40, -40, 80))

# ================================================================= UHC-лес: центр (0, 124), радиус 23
v = Vox()
UX, UZ, UR = 0, 124, 23


def uh(x, z):
    """Высота земли: у точек старта ровно."""
    h = noise(x / 7, z / 7, 21) * 4.6 - 1.1
    for sx, sz in ((0, 106), (0, 141)):
        h *= min(1, max(0, (math.hypot(x - sx, z - sz) - 2.5) / 5))
    r = math.hypot(x - UX, z - UZ)
    if r > UR:
        h = 3 + (r - UR) * 1.3 + noise(x / 3, z / 3, 4) * 2
    return max(0, int(round(h)))


underside(v, UX, UZ, 27, 98, 16, lambda k: pick(("stone", 6), ("dirt", 1 if k < 3 else 0.1), ("andesite", 1)), "mossy_cobblestone")
POND = (9, 122, 4.2)
for x in range(-28, 29):
    for z in range(96, 153):
        r = math.hypot(x - UX, z - UZ)
        if r > 27.5:
            continue
        h = uh(x, z)
        pond = math.hypot(x - POND[0], (z - POND[1]) * 1.2) < POND[2]
        if pond:
            h = 0
        v.set(x, 98, z, M("stone"))
        for y in range(99, 100 + h):
            v.set(x, y, z, M("dirt") if y > 97 + h else M("stone"))
        v.set(x, 100 + h, z, M("grass_block"))
        v.box((x, 101 + h, z), (x, 122, z), AIR)
        if pond:
            v.set(x, 99, z, M("clay"))
            v.set(x, 100, z, M("water"))
        elif r < UR and R.random() < 0.14:
            v.set(x, 101 + h, z, pick(("short_grass", 9), ("fern", 2), ("dandelion", 1), ("cornflower", 1), ("oxeye_daisy", 1)))
        if UR < r <= UR + 1.2:
            v.box((x, 101 + h, z), (x, 128, z), BAR)
for x, z, h, w in ((-13, 114, 5, "oak"), (-8, 130, 6, "birch"), (6, 133, 5, "oak"), (14, 112, 6, "birch"), (-16, 126, 5, "oak"), (3, 118, 5, "oak"), (16, 131, 6, "spruce")):
    cherry(v, x, 101 + uh(x, z), z, h, w + "_log", w + "_leaves[persistent=true]", 3.1)
for x, z in ((-4, 122), (11, 129), (-11, 119)):
    for dx, dy, dz in ((0, 0, 0), (1, 0, 0), (0, 0, 1), (0, 1, 0), (1, 0, 1)):
        v.set(x + dx, 101 + uh(x, z) + dy, z + dz, pick(("mossy_cobblestone", 2), ("andesite", 2)))
for a in range(0, 360, 14):
    x, z = round(UX + 25.6 * math.cos(math.radians(a))), round(UZ + 25.6 * math.sin(math.radians(a)))
    cherry(v, x, 101 + uh(x, z), z, R.randint(4, 6), "spruce_log", "spruce_leaves[persistent=true]", 2.7)
v.box((-6, 101, 101), (6, 103, 101), M("mossy_stone_bricks"))
v.box((-6, 101, 102), (6, 104, 104), AIR)
v.box((-6, 100, 101), (6, 100, 104), M("grass_block"))
v.box((-6, 104, 101), (6, 128, 101), BAR)
v.box((-7, 101, 100), (7, 104, 100), BAR)
UHC_SIGNS = board(-5, 102, 102, "south", [("tp/lobby", "◀ Лобби", ["", ""], "gray"), ("pbot/uhc_hard", "Бой", ["UHC,", "сложный"], "red"),
                                         ("pbot/uhc_smart", "🧠 Умный", ["UHC", ""], "aqua"), ("build/uhc", "↺ Сброс", ["поля", ""], "yellow"),
                                         ("kit/uhc", "Набор", ["UHC", ""], "yellow"), ("util/heal", "❤ Лечение", ["", ""], "red")])
place("uhc", v, UHC_SIGNS, UHC_SIGNS, (-20, 102, 20, 146))
