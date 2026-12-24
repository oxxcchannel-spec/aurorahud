#!/usr/bin/env python3
"""Генератор датапака «Aurora PvP Тренировка» для Minecraft 1.21.11."""
import json
import os
import shutil

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "aurora_pvp")
NS = "pvp"
files = {}


def fn(name, lines):
    if isinstance(lines, str):
        lines = [l for l in lines.strip("\n").split("\n")]
    files[f"data/{NS}/function/{name}.mcfunction"] = "\n".join(l.strip() for l in lines) + "\n"


def tc(text, color="white", bold=False):
    d = {"text": text, "color": color, "italic": False}
    if bold:
        d["bold"] = True
    return snbt(d)


def snbt(o):
    """Простейший SNBT из питоновских структур (ключи без кавычек, строки в кавычках)."""
    if isinstance(o, bool):
        return "1b" if o else "0b"
    if isinstance(o, dict):
        return "{" + ",".join(f"{k}:{snbt(v)}" for k, v in o.items()) + "}"
    if isinstance(o, list):
        return "[" + ",".join(snbt(v) for v in o) + "]"
    if isinstance(o, str):
        if o.startswith("@raw:"):
            return o[5:]
        return json.dumps(o, ensure_ascii=False)
    return str(o)


# ---------------------------------------------------------------- предметы

def ench(d):
    return "enchantments={" + ",".join(f'"minecraft:{k}":{v}' for k, v in d.items()) + "}"


def item(id_, enchants=None, name=None, color="white", unbreakable=True, extra=None):
    comps = []
    if enchants:
        comps.append(ench(enchants))
    if name:
        comps.append("custom_name=" + tc(name, color))
    if unbreakable:
        comps.append("unbreakable={}")
    if extra:
        comps.extend(extra)
    return f"minecraft:{id_}" + (f"[{','.join(comps)}]" if comps else "")


def armor(mat, prot, legs_blast=False, boots_ff=0):
    p = {"protection": prot} if prot else {}
    out = [
        f"item replace entity @s armor.head with {item(mat + '_helmet', p)}",
        f"item replace entity @s armor.chest with {item(mat + '_chestplate', p)}",
        f"item replace entity @s armor.legs with {item(mat + '_leggings', {'blast_protection': 4} if legs_blast else p)}",
        f"item replace entity @s armor.feet with {item(mat + '_boots', dict(p, **({'feather_falling': boots_ff} if boots_ff else {})))}",
    ]
    return out


def hb(slot, it, count=1):
    return f"item replace entity @s hotbar.{slot} with {it} {count}"


def inv(slot, it, count=1):
    return f"item replace entity @s inventory.{slot} with {it} {count}"


MENU_ITEM = item("warped_fungus_on_a_stick", name="⚔ Меню тренировки (ПКМ)", color="light_purple",
                 extra=['custom_data={pvp_menu:1b}', 'item_model="minecraft:nether_star"'])
GAPPLE = "minecraft:golden_apple"
SWORD5 = item("netherite_sword", {"sharpness": 5, "unbreaking": 3})
HEAL = 'minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}]'

# ---------------------------------------------------------------- наборы (по турнирным составам MCTiers / PvPTiers)
def pot(p, n=1):
    return f'minecraft:splash_potion[potion_contents={{potion:"minecraft:{p}"}}]'

DIA_P4 = lambda: armor("diamond", 4)
NETH_P4 = lambda: armor("netherite", 4)
def neth_ff():
    return armor("netherite", 4, boots_ff=4)

KITS = {
    "sword": ("⚔ Меч", "gold", ["Алмаз, Защита IV", "меч Острота V", "классика"], DIA_P4() + [
        hb(0, item("diamond_sword", {"sharpness": 5, "unbreaking": 3})), hb(1, "minecraft:cooked_beef", 64)]),
    "axe": ("🪓 Топор", "gold", ["Алмаз, топор", "щит, арбалет", "лук, 5 стрел"], armor("diamond", 0) + [
        hb(0, item("diamond_axe")), hb(1, item("diamond_sword")), hb(2, item("crossbow")), hb(3, item("bow")),
        hb(4, "minecraft:arrow", 5), hb(5, "minecraft:cooked_beef", 64), f"item replace entity @s weapon.offhand with {item('shield')}"]),
    "smp": ("🛡 SMP", "gold", ["Незерит, щит", "топор, 2 меча", "2 стака яблок"], neth_ff() + [
        hb(0, item("netherite_sword", {"sharpness": 5, "fire_aspect": 2, "unbreaking": 3})),
        hb(1, item("netherite_axe", {"sharpness": 5, "unbreaking": 3})),
        hb(2, item("netherite_sword", {"sharpness": 5, "fire_aspect": 2, "knockback": 1, "unbreaking": 3})),
        hb(3, GAPPLE, 64), inv(0, GAPPLE, 64), f"item replace entity @s weapon.offhand with {item('shield', {'unbreaking': 3})}"]),
    "nethpot": ("🧪 NethPot", "red", ["Незерит, зелья", "тотемы, яблоки", "бутыльки опыта"], NETH_P4() + [
        hb(0, item("netherite_sword", {"sharpness": 5, "fire_aspect": 2, "unbreaking": 3})), hb(1, GAPPLE, 64),
        hb(2, pot("strong_healing")), hb(3, pot("strong_healing")), hb(4, pot("strong_strength")), hb(5, pot("strong_swiftness")),
        hb(6, "minecraft:experience_bottle", 64), hb(7, pot("strong_healing")),
        "item replace entity @s weapon.offhand with minecraft:totem_of_undying",
        inv(0, "minecraft:totem_of_undying"), inv(1, "minecraft:totem_of_undying"), inv(2, "minecraft:experience_bottle", 64),
        *[inv(3 + i, pot("strong_healing")) for i in range(12)],
        *[inv(15 + i, pot("strong_strength")) for i in range(5)],
        *[inv(20 + i, pot("strong_swiftness")) for i in range(5)],
        *[inv(25 + i, pot("fire_resistance")) for i in range(2)], hb(8, pot("fire_resistance"))]),
    "diapot": ("💧 DiaPot", "aqua", ["Алмаз, лечение", "скорость, реген", "лук Сила V"], DIA_P4() + [
        hb(0, item("diamond_sword", {"sharpness": 5, "unbreaking": 3})), hb(1, item("bow", {"power": 5, "punch": 2})),
        hb(2, "minecraft:ender_pearl", 16), hb(3, "minecraft:golden_carrot", 64),
        hb(4, pot("strong_healing")), hb(5, pot("strong_healing")), hb(6, pot("strong_healing")), hb(7, pot("strong_healing")),
        *[inv(i, pot("strong_swiftness")) for i in range(3)], *[inv(3 + i, pot("long_regeneration")) for i in range(3)],
        inv(6, "minecraft:arrow", 64), *[inv(7 + i, pot("strong_healing")) for i in range(20)]]),
    "uhc": ("🧱 UHC", "yellow", ["Вёдра, блоки", "паутина, лук", "алмаз"], [
        f"item replace entity @s armor.head with {item('diamond_helmet', {'protection': 3})}",
        f"item replace entity @s armor.chest with {item('diamond_chestplate', {'protection': 2})}",
        f"item replace entity @s armor.legs with {item('diamond_leggings', {'protection': 3})}",
        f"item replace entity @s armor.feet with {item('diamond_boots', {'protection': 3})}",
        hb(0, item("diamond_sword", {"sharpness": 4})), hb(1, item("diamond_axe", {"sharpness": 1, "efficiency": 3})),
        hb(2, item("bow", {"power": 1})), hb(3, "minecraft:lava_bucket"), hb(4, "minecraft:water_bucket"),
        hb(5, "minecraft:cobblestone", 64), hb(6, GAPPLE, 13), hb(7, "minecraft:cobweb", 8),
        f"item replace entity @s weapon.offhand with {item('shield')}",
        inv(0, "minecraft:arrow", 16), inv(1, "minecraft:lava_bucket"), inv(2, "minecraft:water_bucket"),
        inv(3, "minecraft:oak_planks", 64), inv(4, item("crossbow", {"piercing": 1})), inv(5, "minecraft:cooked_beef", 64),
        inv(6, item("diamond_pickaxe", {"efficiency": 3}))]),
    "mace": ("🔨 Булава", "aqua", ["Булава, заряды", "ветра, тотемы", "щит"], neth_ff() + [
        hb(0, item("mace", {"density": 5, "wind_burst": 1, "unbreaking": 3})), hb(1, SWORD5),
        hb(2, "minecraft:wind_charge", 64), hb(3, GAPPLE, 64), hb(4, "minecraft:ender_pearl", 16),
        hb(5, item("mace", {"breach": 4, "unbreaking": 3})), hb(6, item("netherite_axe", {"sharpness": 5})),
        f"item replace entity @s weapon.offhand with {item('shield')}",
        *[inv(i, "minecraft:totem_of_undying") for i in range(4)], inv(4, "minecraft:wind_charge", 64),
        inv(5, item("elytra", {"unbreaking": 3})), inv(6, "minecraft:firework_rocket[fireworks={flight_duration:2}]", 64)]),
    "crystal": ("💎 Кристаллы", "light_purple", ["Кристаллы, якоря", "обсидиан", "тотемы"], armor("netherite", 4, legs_blast=True) + [
        hb(0, SWORD5), hb(1, "minecraft:end_crystal", 64), hb(2, "minecraft:obsidian", 64), hb(3, "minecraft:respawn_anchor", 64),
        hb(4, "minecraft:glowstone", 64), hb(5, "minecraft:totem_of_undying"), hb(6, GAPPLE, 64), hb(7, "minecraft:ender_pearl", 16),
        "item replace entity @s weapon.offhand with minecraft:totem_of_undying",
        *[inv(i, "minecraft:totem_of_undying") for i in range(0, 9)],
        inv(9, "minecraft:end_crystal", 64), inv(10, "minecraft:end_crystal", 64), inv(11, "minecraft:obsidian", 64),
        inv(12, "minecraft:respawn_anchor", 64), inv(13, "minecraft:glowstone", 64), inv(14, "minecraft:experience_bottle", 64),
        inv(15, item("netherite_pickaxe", {"efficiency": 5}))]),
    "cart": ("🚂 Вагонетки", "red", ["ТНТ-вагонетки", "рельсы, лук", "с Огнём"], armor("netherite", 4, legs_blast=True) + [
        hb(0, SWORD5), hb(1, item("bow", {"power": 5, "flame": 1, "infinity": 1})), hb(2, "minecraft:rail", 64),
        hb(3, "minecraft:tnt_minecart"), hb(4, "minecraft:tnt_minecart"), hb(5, GAPPLE, 64), hb(6, "minecraft:ender_pearl", 16),
        hb(7, "minecraft:tnt_minecart"), "item replace entity @s weapon.offhand with minecraft:totem_of_undying",
        inv(0, "minecraft:arrow"), *[inv(1 + i, "minecraft:tnt_minecart") for i in range(8)],
        *[inv(9 + i, "minecraft:totem_of_undying") for i in range(4)], inv(13, "minecraft:rail", 64),
        inv(14, "minecraft:obsidian", 64)]),
    "bow": ("🏹 Лук", "green", ["Лук Сила V", "арбалет, щит", ""], NETH_P4() + [
        hb(0, item("bow", {"power": 5, "punch": 2, "flame": 1, "infinity": 1, "unbreaking": 3})),
        hb(1, item("crossbow", {"quick_charge": 3, "multishot": 1, "unbreaking": 3})), hb(2, SWORD5),
        hb(3, "minecraft:arrow", 64), hb(4, GAPPLE, 16), hb(5, "minecraft:cooked_beef", 64),
        f"item replace entity @s weapon.offhand with {item('shield')}",
        inv(0, "minecraft:spectral_arrow", 64), inv(1, "minecraft:arrow", 64)]),
    "spear": ("🔱 Копьё", "aqua", ["Незерит. копьё", "Рывок III", "+ конь"], NETH_P4() + [
        hb(0, item("netherite_spear", {"lunge": 3, "unbreaking": 3})), hb(1, SWORD5), hb(2, GAPPLE, 16),
        hb(3, "minecraft:cooked_beef", 64), hb(4, "minecraft:ender_pearl", 16),
        f"item replace entity @s weapon.offhand with {item('shield')}"]),
    "boxing": ("🥊 Бокс", "white", ["Без брони", "кто первым", "собьёт 100 раз"], [
        hb(0, item("diamond_sword")), "effect give @s saturation infinite 0 true"]),
}

# ---------------------------------------------------------------- боты

def bot(entity, name, color, equip, attrs, extra=None, tags=("pvp_bot",)):
    d = {
        "CustomName": f"@raw:{tc(name, color, True)}",
        "CustomNameVisible": True,
        "PersistenceRequired": True,
        "CanPickUpLoot": False,
        "Tags": list(tags) + ["pvp_new"],
        "equipment": {k: f"@raw:{{id:\"{v.split('[')[0]}\"" + (f",components:{{{v.split('[', 1)[1][:-1].replace('=', ':', 1)}}}" if False else "") + "}" for k, v in {}.items()},
        "drop_chances": {s: "@raw:0.0f" for s in ("head", "chest", "legs", "feet", "mainhand", "offhand")},
        "attributes": [{"id": f"minecraft:{k}", "base": f"@raw:{v}d"} for k, v in attrs.items()],
        "Rotation": "@raw:[180f,0f]",
    }
    del d["equipment"]
    eq = "{" + ",".join(f"{slot}:{stack}" for slot, stack in equip.items()) + "}"
    d["equipment"] = f"@raw:{eq}"
    if "max_health" in attrs:
        d["Health"] = f"@raw:{attrs['max_health']}f"
    if extra:
        d.update(extra)
    return f"summon minecraft:{entity} ~ ~ ~ {snbt(d)}"


def st(id_, comps=None):
    """Стак для поля equipment (формат хранения: id + components)."""
    if not comps:
        return '{id:"minecraft:%s",count:1}' % id_
    return '{id:"minecraft:%s",count:1,components:{%s}}' % (id_, ",".join(comps))


def ec(d):
    return '"minecraft:enchantments":{' + ",".join(f'"minecraft:{k}":{v}' for k, v in d.items()) + "}"


UNB = '"minecraft:unbreakable":{}'


def armor_eq(mat, prot):
    c = [ec({"protection": prot}), UNB] if prot else [UNB]
    return {"head": st(mat + "_helmet", c), "chest": st(mat + "_chestplate", c), "legs": st(mat + "_leggings", c),
            "feet": st(mat + "_boots", c)}


ZOMBIE_X = {"IsBaby": False}
BOTS = {
    "easy": ("Новичок", "green", lambda: bot("zombie", "Новичок", "green",
                                              dict(armor_eq("iron", 0), mainhand=st("iron_sword")),
                                              {"movement_speed": 0.23, "max_health": 20, "spawn_reinforcements": 0, "follow_range": 48},
                                              ZOMBIE_X)),
    "medium": ("Боец", "yellow", lambda: bot("zombie", "Боец", "yellow",
                                             dict(armor_eq("diamond", 2), mainhand=st("diamond_sword", [ec({"sharpness": 2})])),
                                             {"movement_speed": 0.27, "max_health": 20, "spawn_reinforcements": 0, "follow_range": 48},
                                             ZOMBIE_X)),
    "hard": ("Мастер", "red", lambda: bot("zombie", "Мастер", "red",
                                          dict(armor_eq("netherite", 4), mainhand=st("netherite_sword", [ec({"sharpness": 5})])),
                                          {"movement_speed": 0.31, "max_health": 20, "spawn_reinforcements": 0, "follow_range": 64,
                                           "attack_knockback": 0.6}, ZOMBIE_X)),
    "totem": ("Тотемщик", "light_purple", lambda: bot("zombie", "Тотемщик ×4", "light_purple",
                                                      dict(armor_eq("netherite", 4), mainhand=st("netherite_sword", [ec({"sharpness": 5})]),
                                                           offhand=st("totem_of_undying")),
                                                      {"movement_speed": 0.31, "max_health": 20, "spawn_reinforcements": 0,
                                                       "follow_range": 64}, ZOMBIE_X, tags=("pvp_bot", "pvp_totem"))),
    "archer": ("Лучник", "aqua", lambda: bot("skeleton", "Лучник", "aqua",
                                             dict(armor_eq("diamond", 2), head=st("netherite_helmet", [UNB]),
                                                  mainhand=st("bow", [ec({"power": 3, "punch": 1})])),
                                             {"movement_speed": 0.27, "max_health": 20, "follow_range": 48})),
    "xbow": ("Арбалетчик", "dark_aqua", lambda: bot("pillager", "Арбалетчик", "dark_aqua",
                                                    dict(armor_eq("iron", 2), mainhand=st("crossbow", [ec({"quick_charge": 2})])),
                                                    {"movement_speed": 0.33, "max_health": 24, "follow_range": 48},
                                                    {"PatrolLeader": False, "Patrolling": False})),
    "axe": ("Палач", "dark_red", lambda: bot("vindicator", "Палач", "dark_red",
                                             dict(armor_eq("diamond", 2), mainhand=st("netherite_axe", [ec({"sharpness": 3})])),
                                             {"movement_speed": 0.33, "max_health": 24, "follow_range": 48},
                                             {"PatrolLeader": False, "Patrolling": False})),
}


def dummy(name, color, equip=None, speed=0.0, hp=1000, tags=("pvp_dummy",)):
    return bot("husk", name, color, equip or {}, {"movement_speed": speed, "max_health": hp, "attack_damage": 0,
                                                    "follow_range": 0, "knockback_resistance": 0, "spawn_reinforcements": 0},
               {"IsBaby": False, "Silent": True}, tags=tags)


# ---------------------------------------------------------------- значения триггера: каждая кнопка/табличка/пункт меню
TRIG = {}


def tv(func):
    if func not in TRIG:
        TRIG[func] = 100 + len(TRIG)
    return TRIG[func]


# ---------------------------------------------------------------- геометрия

def fill(a, b, block, mode=""):
    return f"fill {a[0]} {a[1]} {a[2]} {b[0]} {b[1]} {b[2]} {block}{(' ' + mode) if mode else ''}"


def ring(x0, z0, x1, z1, y0, y1, block):
    return [fill((x0, y0, z0), (x1, y1, z0), block), fill((x0, y0, z1), (x1, y1, z1), block),
            fill((x0, y0, z0), (x0, y1, z1), block), fill((x1, y0, z0), (x1, y1, z1), block)]


def sign_text(lines, title_color="gold", func=None):
    msgs = []
    for i, l in enumerate((lines + ["", "", "", ""])[:4]):
        m = tc(l, title_color, True) if i == 0 and l else tc(l, "white")
        if i == 0 and func:
            m = m[:-1] + ',click_event:{action:"run_command",command:"/trigger pvp set %d"}}' % tv(func)
        msgs.append(m)
    return "{is_waxed:1b,front_text:{has_glowing_text:1b,color:\"white\",messages:[" + ",".join(msgs) + "]}}"


def cmd_block(cmd):
    return '{Command:%s,auto:0b,TrackOutput:0b}' % json.dumps(cmd, ensure_ascii=False)


def as_p(f):
    return f"execute as @p at @s run function {NS}:{f}"


def wall_station(x, z, facing, lines, func, color="gold"):
    """Кнопка на стене лобби: стена в (x,102,z), командный блок за стеной, табличка над кнопкой."""
    d = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}[facing]
    bx, bz = x + d[0], z + d[1]
    cx, cz = x - d[0], z - d[1]
    return [
        f"setblock {cx} 102 {cz} minecraft:command_block{cmd_block(as_p(func))}",
        f"setblock {bx} 102 {bz} minecraft:polished_blackstone_button[face=wall,facing={facing}]",
        f"setblock {bx} 103 {bz} minecraft:dark_oak_wall_sign[facing={facing}]{sign_text(lines, color, func)}",
    ]


def floor_station(x, z, sign_dz, rot, lines, func, color="gold"):
    """Кнопка на полу, под полом командный блок, табличка рядом."""
    return [
        f"setblock {x} 99 {z} minecraft:command_block{cmd_block(as_p(func))}",
        f"setblock {x} 101 {z} minecraft:polished_blackstone_button[face=floor,facing=north]",
        f"setblock {x} 101 {z + sign_dz} minecraft:dark_oak_sign[rotation={rot}]{sign_text(lines, color, func)}",
    ]


# ---------------------------------------------------------------- точки телепорта
TP = {
    "lobby": ("0 101 3 180 0", "Лобби"),
    "arena": ("0 101 45 0 0", "Арена 1×1"),
    "dummies": ("60 101 6 180 0", "Манекены"),
    "crystal": ("-60 101 10 180 0", "Кристаллы"),
    "bow": ("0 101 -49 180 0", "Тир"),
    "mace": ("60 101 70 180 0", "Булава"),
    "joust": ("-60 101 74 180 0", "Копья и кони"),
}

# ================================================================= функции

fn("load", """
scoreboard objectives add pvp trigger
scoreboard objectives add pvp.sys dummy
scoreboard objectives add pvp.menu minecraft.used:minecraft.warped_fungus_on_a_stick
scoreboard objectives add pvp.kills minecraft.custom:minecraft.mob_kills
scoreboard objectives add pvp.died deathCount
scoreboard objectives add pvp.deaths deathCount
scoreboard objectives add pvp.dealt minecraft.custom:minecraft.damage_dealt
scoreboard objectives add pvp.hpn dummy
scoreboard objectives add pvp.hpp dummy
scoreboard objectives add pvp.dmg dummy
scoreboard objectives add pvp.dw dummy
scoreboard objectives add pvp.df dummy
scoreboard objectives add pvp.ct dummy
scoreboard objectives add pvp.combo dummy
scoreboard objectives add pvp.lives dummy
scoreboard objectives add pvp.side dummy {text:"⚔ PvP тренировка",color:"light_purple",bold:true}
scoreboard objectives setdisplay sidebar pvp.side
scoreboard players set #10 pvp.sys 10
execute unless score #ver pvp.sys matches 4.. run scoreboard players set #building pvp.sys 0
execute unless score #ver pvp.sys matches 4.. run scoreboard players set #built pvp.sys 0
scoreboard players set #ver pvp.sys 4
scoreboard objectives add pvp.pk minecraft.custom:minecraft.player_kills
execute unless data storage pvp:s kit run data modify storage pvp:s kit set value "sword"
data modify storage pvp:s e set value ""
data modify storage pvp:w e set value ""
execute unless score #best pvp.sys matches 0.. run scoreboard players set #best pvp.sys 0
execute unless score #bestc pvp.sys matches 0.. run scoreboard players set #bestc pvp.sys 0
execute unless score #waves_on pvp.sys matches 0.. run scoreboard players set #waves_on pvp.sys 0
scoreboard players display name kills pvp.side {text:"⚔ Убито ботов",color:"gold"}
scoreboard players display name deaths pvp.side {text:"☠ Смертей",color:"red"}
scoreboard players display name wave pvp.side {text:"🌊 Волна",color:"aqua"}
scoreboard players display name best pvp.side {text:"🏆 Рекорд волн",color:"yellow"}
scoreboard players display name combo pvp.side {text:"✦ Лучшее комбо",color:"light_purple"}
scoreboard players display name hp pvp.side {text:"❤ Урона нанесено",color:"red"}
""")

fn("tick", f"""
execute unless score #built {NS}.sys matches 1.. if entity @a run function {NS}:setup/first
scoreboard players enable @a pvp
execute as @a[scores={{pvp=1..}}] at @s run function {NS}:trigger
execute as @a[scores={{pvp.menu=1..}}] run function {NS}:menu_item
execute as @a[tag=!pvp_pbot,scores={{pvp.died=1..}}] run function {NS}:respawn
execute as @e[type=minecraft:husk,tag=pvp_dummy] at @s run function {NS}:dummy/tick
execute as @e[tag=pvp_totem] unless items entity @s weapon.offhand minecraft:totem_of_undying if score @s pvp.lives matches 1.. run function {NS}:bot/retotem
execute if score #waves_on {NS}.sys matches 1 run function {NS}:wave/tick
execute if score #built {NS}.sys matches 1 as @a[tag=!pvp_pbot,gamemode=!spectator,gamemode=!creative,y=-200,dy=285] run function {NS}:tp/lobby
kill @e[tag=pvp_bot,y=-200,dy=285]
kill @e[tag=pvp_dummy,y=-200,dy=285]
scoreboard players add #sb {NS}.sys 1
execute if score #sb {NS}.sys matches 10.. run function {NS}:sidebar
""")

fn("sidebar", f"""
scoreboard players set #sb {NS}.sys 0
execute as @a[tag=!pvp_pbot,limit=1] run scoreboard players operation kills pvp.side = @s pvp.kills
execute as @a[tag=!pvp_pbot,limit=1] run scoreboard players operation kills pvp.side += @s pvp.pk
execute as @a[tag=!pvp_pbot,limit=1] run scoreboard players operation deaths pvp.side = @s pvp.deaths
scoreboard players operation wave pvp.side = #wave {NS}.sys
scoreboard players operation best pvp.side = #best {NS}.sys
scoreboard players operation combo pvp.side = #bestc {NS}.sys
execute as @a[tag=!pvp_pbot,limit=1] run scoreboard players operation hp pvp.side = @s pvp.dealt
scoreboard players operation hp pvp.side /= #10 {NS}.sys
""")

# ---------------- первый вход и стройка
fn("setup/first", f"""
scoreboard players set #built {NS}.sys 0
execute unless score #building {NS}.sys matches 1 run function {NS}:setup/start
""")
fn("setup/start", f"""
scoreboard players set #building {NS}.sys 1
setblock 0 99 0 minecraft:barrier
tp @a 0 101 0
effect give @a minecraft:resistance 30 4 true
effect give @a minecraft:slow_falling 30 0 true
title @a title {tc("Aurora PvP", "light_purple", True)}
title @a subtitle {tc("Строю арены… пара секунд", "gray")}
forceload add -96 -96 96 96
schedule function {NS}:setup/try 20t
""")
fn("setup/try", f"""
execute if loaded -80 100 -95 if loaded 80 100 -95 if loaded -80 100 80 if loaded 80 100 80 if loaded 0 100 0 run function {NS}:build/all
execute unless score #built {NS}.sys matches 1 run schedule function {NS}:setup/try 10t
""")

fn("build/all", f"""
function {NS}:build/lobby
function {NS}:build/arena
function {NS}:build/dummies
function {NS}:build/crystal
function {NS}:build/bow
function {NS}:build/mace
function {NS}:build/joust
setworldspawn 0 101 3
gamerule minecraft:keep_inventory true
gamerule minecraft:advance_time false
gamerule minecraft:advance_weather false
gamerule minecraft:spawn_mobs false
gamerule minecraft:spawn_phantoms false
gamerule minecraft:spawn_patrols false
gamerule minecraft:spawn_wandering_traders false
gamerule minecraft:immediate_respawn true
gamerule minecraft:mob_griefing false
gamerule minecraft:mob_drops false
gamerule minecraft:show_advancement_messages false
gamerule minecraft:command_block_output false
gamerule minecraft:respawn_radius 0
gamerule minecraft:fire_spread_radius_around_player 0
time set 6000
weather clear
difficulty normal
scoreboard players set #built {NS}.sys 1
scoreboard players set #building {NS}.sys 0
forceload remove all
execute as @a run function {NS}:welcome
""")

fn("welcome", f"""
tp @s 0 101 3 180 0
effect clear @s
function {NS}:util/give_menu
title @s title {tc("⚔ Aurora PvP", "light_purple", True)}
title @s subtitle {tc("ПКМ по табличкам · Esc → Aurora PvP", "gray")}
playsound minecraft:ui.toast.challenge_complete master @s ~ ~ ~ 1 1
tellraw @s [{tc("\\n⚔ Добро пожаловать в Aurora PvP тренировку!", "light_purple", True)}]
tellraw @s [{tc("Север — наборы · Восток — боты · Запад — арены и полезное · Юг — правила", "gray")}]
tellraw @s [{tc("Меню: Esc → «Aurora PvP», звезда в 9-м слоте (ПКМ) или /trigger pvp", "gray")}]
""")

# ---------------- лобби: компактная комната, таблички на 5–6 блоков от игрока, клик прямо по табличке
kit_ids = list(KITS)


def wsign(x, y, z, facing, lines, func=None, color="gold"):
    return f"setblock {x} {y} {z} minecraft:dark_oak_wall_sign[facing={facing}]{sign_text(lines, color, func)}"


lobby = [
    fill((-14, 99, -14), (14, 113, 14), "minecraft:air"),
    fill((-7, 99, -6), (7, 99, 8), "minecraft:deepslate_tiles"),
    fill((-7, 100, -6), (7, 100, 8), "minecraft:polished_blackstone_bricks"),
    fill((-2, 100, 1), (2, 100, 5), "minecraft:purpur_block"),
    fill((-1, 100, 2), (1, 100, 4), "minecraft:amethyst_block"),
]
lobby += [fill((-7, 101, -6), (7, 105, -6), "minecraft:deepslate_tiles"), fill((-7, 101, 8), (7, 105, 8), "minecraft:deepslate_tiles"),
          fill((-7, 101, -6), (-7, 105, 8), "minecraft:deepslate_tiles"), fill((7, 101, -6), (7, 105, 8), "minecraft:deepslate_tiles")]
lobby += ring(-7, -6, 7, 8, 106, 106, "minecraft:purpur_block")
lobby += ring(-7, -6, 7, 8, 107, 112, "minecraft:barrier")
for x, z in ((-7, -6), (7, -6), (-7, 8), (7, 8)):
    lobby.append(fill((x, 101, z), (x, 106, z), "minecraft:purpur_pillar"))
    lobby.append(f"setblock {x} 107 {z} minecraft:end_rod")
for x, z in ((-4, -3), (4, -3), (-4, 5), (4, 5), (0, -2)):
    lobby.append(f"setblock {x} 100 {z} minecraft:sea_lantern")
# полосы-подсветки под рядами табличек
lobby.append(fill((-6, 101, -6), (6, 101, -6), "minecraft:purpur_block"))
lobby.append(fill((7, 101, -5), (7, 101, 7), "minecraft:purpur_block"))
lobby.append(fill((-7, 101, -5), (-7, 101, 7), "minecraft:purpur_block"))
lobby.append(fill((-6, 101, 8), (6, 101, 8), "minecraft:purpur_block"))

# СЕВЕР — наборы (12 шт., два ряда по 6)
lobby.append(wsign(0, 104, -5, "south", ["⚔ НАБОРЫ", "ПКМ по табличке", "бот возьмёт", "такой же"], None, "light_purple"))
lobby.append(wsign(-4, 104, -5, "south", ["💾 Раскладка", "разложи набор", "и нажми —", "сохранится"], "kit/save_layout", "light_purple"))
lobby.append(wsign(4, 104, -5, "south", ["↺ Раскладка", "вернуть", "обычную", ""], "kit/reset_layout", "gray"))
for i, k in enumerate(kit_ids):
    title, color, lines, _ = KITS[k]
    x = -5 + (i % 6) * 2
    y = 103 if i < 6 else 102
    lobby.append(wsign(x, y, -5, "south", [title] + lines, f"kit/{k}", color))

# ВОСТОК — боты (справа)
lobby.append(wsign(6, 104, 1, "west", ["🤖 БОТЫ", "игроки-боты", "с твоим", "набором"], None, "light_purple"))
east = [("pbot/easy", "Лёгкий", ["медленный,", "мажет"], "green"),
        ("pbot/normal", "Средний", ["стрейф, щит,", "яблоки"], "yellow"),
        ("pbot/hard", "Сложный", ["криты, w-tap,", "топор на щит"], "red"),
        ("pbot/master", "Мастер", ["почти без", "ошибок"], "dark_red"),
        ("pbot/two", "2 × Сложный", ["бой 1 на 2", ""], "red"),
        ("pbot/ffa", "Бот vs бот", ["дерутся между", "собой"], "light_purple"),
        ("wave/start", "🌊 Волны", ["всё больше и", "сильнее"], "aqua"),
        ("wave/stop", "■ Стоп волн", ["", ""], "gray"),
        ("util/clear_bots", "✖ Убрать всех", ["ботов и", "манекены"], "red")]
for i, (f, t, lines, color) in enumerate(east):
    z = -4 + (i % 5) * 2
    y = 103 if i < 5 else 102
    lobby.append(wsign(6, y, z, "west", [t] + lines, f, color))

# ЗАПАД — арены и полезное (слева)
lobby.append(wsign(-6, 104, 1, "east", ["🗺 АРЕНЫ", "клик —", "телепорт", ""], None, "light_purple"))
west = [("tp/arena", "▶ Арена 1×1", ["бои с ботами", "и волны"], "gold"),
        ("tp/dummies", "▶ Манекены", ["урон и комбо", ""], "gold"),
        ("tp/crystal", "▶ Кристаллы", ["обсидиан", ""], "light_purple"),
        ("tp/bow", "▶ Тир", ["лук, мишени", ""], "green"),
        ("tp/mace", "▶ Булава", ["башни", ""], "aqua"),
        ("tp/joust", "▶ Копья", ["кони", ""], "aqua"),
        ("util/heal", "❤ Лечение", ["", ""], "red"),
        ("util/reset_all", "↺ Сброс арен", ["блоки, лава,", "кристаллы"], "yellow"),
        ("util/daynight", "☀ День/ночь", ["", ""], "yellow"),
        ("util/reset_stats", "⟲ Статистика", ["обнулить", ""], "gray")]
for i, (f, t, lines, color) in enumerate(west):
    z = 6 - (i % 5) * 2
    y = 103 if i < 5 else 102
    lobby.append(wsign(-6, y, z, "east", [t] + lines, f, color))

# ЮГ — настройки и подсказки (за спиной)
south = [("util/keepinv", "Вещи", ["после смерти", "вкл/выкл"], "yellow"),
         ("util/regen", "Регенерация", ["вкл/выкл", "(для UHC)"], "yellow"),
         ("util/clear_inv", "Очистить", ["инвентарь", ""], "gray"),
         ("util/horse", "🐎 Конь", ["в броне", ""], "aqua"),
         ("util/menu", "☰ Меню", ["окно со всеми", "кнопками"], "light_purple")]
for i, (f, t, lines, color) in enumerate(south):
    x = 4 - i * 2
    lobby.append(wsign(x, 103, 7, "north", [t] + lines, f, color))
lobby.append(wsign(3, 102, 7, "north", ["Меню всегда", "Esc → Aurora PvP", "или звезда (ПКМ)", ""], "util/menu", "light_purple"))
lobby.append(wsign(-1, 102, 7, "north", ["Правила", "смерть — сюда,", "вещи остаются,", "боты исчезают"], None, "light_purple"))
lobby.append(wsign(-5, 102, 7, "north", ["С другом", "Открыть для", "сети (LAN)", "или Playit"], None, "light_purple"))
fn("build/lobby", lobby)

# ---------------- арена 1×1: x -20..20, z 40..80
A = (-20, 40, 20, 80)


def arena_floor(x0, z0, x1, z1, top, under="minecraft:smooth_stone_slab[type=double]"):
    out = [fill((x0, 99, z0), (x1, 99, z1), "minecraft:deepslate_tiles"),
           fill((x0, 100, z0), (x1, 100, z1), top),
           fill((x0, 101, z0), (x1, 113, z1), "minecraft:air"),
           fill((x0, 114, z0), (x1, 126, z1), "minecraft:air")]
    out += ring(x0 - 1, z0 - 1, x1 + 1, z1 + 1, 99, 100, "minecraft:deepslate_tiles")
    out += ring(x0 - 1, z0 - 1, x1 + 1, z1 + 1, 101, 103, "minecraft:purple_stained_glass")
    out += ring(x0 - 1, z0 - 1, x1 + 1, z1 + 1, 104, 130, "minecraft:barrier")
    return out


arena = arena_floor(*A, "minecraft:smooth_stone")
for x in range(-18, 19, 6):
    for z in range(42, 79, 6):
        arena.append(f"setblock {x} 100 {z} minecraft:sea_lantern")
arena.append(fill((-2, 100, 58), (2, 100, 62), "minecraft:purpur_block"))
arena.append(fill((-20, 100, 60), (20, 100, 60), "minecraft:polished_andesite"))
arena.append("setblock 0 100 60 minecraft:amethyst_block")
for i, (f, t, lines, color) in enumerate([("tp/lobby", "◀ Лобби", ["", ""], "gray"),
                                          ("util/reset_arena", "↺ Сброс", ["Убрать блоки", "и лаву"], "yellow"),
                                          ("pbot/hard", "Бот: Сложный", ["твоим набором", ""], "red"),
                                          ("pbot/master", "Бот: Мастер", ["твоим набором", ""], "dark_red"),
                                          ("wave/start", "🌊 Волны", ["Старт", ""], "aqua"),
                                          ("wave/stop", "■ Стоп", ["волн", ""], "gray"),
                                          ("util/heal", "❤ Лечение", ["", ""], "red")]):
    arena += floor_station(-9 + i * 3, 42, -1, 0, [t] + lines, f, color)
fn("build/arena", arena)

# ---------------- манекены: x 48..72, z -12..12
D = (48, -12, 72, 12)
dm = arena_floor(*D, "minecraft:polished_andesite")
for x in range(50, 71, 5):
    dm.append(f"setblock {x} 100 -6 minecraft:red_concrete")
for x in range(50, 71, 6):
    dm.append(f"setblock {x} 100 0 minecraft:sea_lantern")
for i, (f, t, lines, color) in enumerate([("tp/lobby", "◀ Лобби", ["", ""], "gray"),
                                          ("dummy/spawn_row", "Манекены", ["5 штук", "без брони"], "gold"),
                                          ("dummy/spawn_armored", "В броне", ["Незерит", "Защита IV"], "gold"),
                                          ("dummy/spawn_moving", "Бегающий", ["Ходит", "сам по себе"], "gold"),
                                          ("dummy/clear", "✖ Убрать", ["манекены", ""], "red"),
                                          ("util/reset_combo", "⟲ Рекорд", ["комбо", ""], "gray")]):
    dm += floor_station(53 + i * 3, 10, 1, 8, [t] + lines, f, color)
fn("build/dummies", dm)

# ---------------- кристаллы: x -75..-45, z -15..15
C = (-75, -15, -45, 15)
cr = arena_floor(*C, "minecraft:obsidian")
cr.append(fill((-75, 99, -15), (-45, 99, 15), "minecraft:bedrock"))
for i, (f, t, lines, color) in enumerate([("tp/lobby", "◀ Лобби", ["", ""], "gray"),
                                          ("util/reset_crystal", "↺ Сброс", ["арены", ""], "yellow"),
                                          ("dummy/spawn_crystal", "Цель", ["Незерит, тотемы", "стоит на месте"], "light_purple"),
                                          ("pbot/crystal_hard", "Бот", ["Сложный,", "тотемы"], "light_purple"),
                                          ("kit/crystal", "Набор", ["Кристаллы", ""], "light_purple"),
                                          ("util/heal", "❤ Лечение", ["", ""], "red")]):
    x = -68 + i * 3
    cr += [f"setblock {x} 99 13 minecraft:command_block{cmd_block(as_p(f))}",
           f"setblock {x} 101 13 minecraft:polished_blackstone_button[face=floor,facing=north]",
           f"setblock {x} 101 14 minecraft:dark_oak_sign[rotation=8]{sign_text([t] + lines, color, f)}"]
fn("build/crystal", cr)

# ---------------- тир: x -8..8, z -95..-45
B = (-8, -95, 8, -45)
bw = arena_floor(*B, "minecraft:mossy_stone_bricks")
for z in (-60, -75, -90):
    bw.append(fill((-8, 100, z), (8, 100, z), "minecraft:polished_andesite"))
for x in range(-6, 7, 3):
    bw.append(fill((x, 101, -94), (x, 104, -94), "minecraft:target"))
for x, z in ((-5, -62), (0, -77), (5, -92), (4, -62), (-4, -77)):
    bw.append(f"setblock {x} 101 {z} minecraft:target")
for i, (f, t, lines, color) in enumerate([("tp/lobby", "◀ Лобби", ["", ""], "gray"),
                                          ("dummy/spawn_targets", "Мишени", ["15, 30, 45", "блоков"], "green"),
                                          ("dummy/spawn_moving_targets", "Бегающие", ["мишени", ""], "green"),
                                          ("pbot/bow_duel", "Дуэль", ["с ботом-", "лучником"], "aqua"),
                                          ("dummy/clear", "✖ Убрать", ["мишени", ""], "red"),
                                          ("kit/bow", "Набор", ["Лук", ""], "green")]):
    bw += floor_station(-7 + i * 3, -47, 1, 8, [t] + lines, f, color)
fn("build/bow", bw)

# ---------------- булава: x 45..75, z 45..75
M = (45, 45, 75, 75)
mc_ = arena_floor(*M, "minecraft:polished_tuff")
for cx, cz in ((52, 52), (68, 52)):
    mc_.append(fill((cx - 1, 101, cz - 1), (cx + 1, 115, cz + 1), "minecraft:stone_bricks"))
    mc_.append(fill((cx, 101, cz + 2), (cx, 115, cz + 2), "minecraft:ladder[facing=south]"))
    mc_.append(fill((cx - 2, 116, cz - 2), (cx + 2, 116, cz + 2), "minecraft:smooth_stone"))
mc_.append(fill((58, 101, 50), (62, 108, 54), "minecraft:stone_bricks"))
mc_.append(fill((60, 101, 55), (60, 108, 55), "minecraft:ladder[facing=south]"))
for i, (f, t, lines, color) in enumerate([("tp/lobby", "◀ Лобби", ["", ""], "gray"),
                                          ("dummy/spawn_mace", "Манекены", ["3 штуки", "под башнями"], "aqua"),
                                          ("pbot/mace_hard", "Бот с булавой", ["Сложный", ""], "red"),
                                          ("dummy/clear", "✖ Убрать", ["", ""], "red"),
                                          ("kit/mace", "Набор", ["Булава", ""], "aqua"),
                                          ("util/heal", "❤ Лечение", ["", ""], "red")]):
    mc_ += floor_station(52 + i * 3, 72, 1, 8, [t] + lines, f, color)
fn("build/mace", mc_)

# ---------------- копья и кони: x -80..-40, z 40..80
J = (-80, 40, -40, 80)
jo = arena_floor(*J, "minecraft:coarse_dirt")
jo.append(fill((-80, 100, 60), (-40, 100, 60), "minecraft:dirt_path"))
for x in range(-78, -41, 6):
    jo.append(f"setblock {x} 101 59 minecraft:oak_fence")
    jo.append(f"setblock {x} 101 61 minecraft:oak_fence")
for i, (f, t, lines, color) in enumerate([("tp/lobby", "◀ Лобби", ["", ""], "gray"),
                                          ("util/horse", "🐎 Конь", ["В броне", ""], "aqua"),
                                          ("bot/spawn_rider", "Всадник", ["Бот на", "коне-зомби"], "red"),
                                          ("dummy/spawn_joust", "Манекены", ["у дорожки", ""], "gold"),
                                          ("dummy/clear", "✖ Убрать", ["", ""], "red"),
                                          ("kit/spear", "Набор", ["Копьё", ""], "aqua")]):
    jo += floor_station(-68 + i * 3, 76, 1, 8, [t] + lines, f, color)
fn("build/joust", jo)

# ---------------- телепорты
for k, (pos, label) in TP.items():
    fn(f"tp/{k}", f"""
function {NS}:util/clear_quiet
tp @s {pos}
playsound minecraft:entity.enderman.teleport master @s ~ ~ ~ 0.6 1.2
title @s actionbar {tc("▶ " + label, "light_purple", True)}
""")

# ---------------- наборы
for k, (title, color, lines, cmds) in KITS.items():
    fn(f"kit/{k}", [f"function {NS}:util/prep"] + cmds + [
        f"function {NS}:util/give_menu",
        f'execute if entity @s[tag=!pvp_pbot] run data modify storage pvp:s kit set value "{k}"',
        f'function {NS}:kit/layout {{kit:"{k}"}}',
        "playsound minecraft:item.armor.equip_netherite master @s ~ ~ ~ 1 1",
        f"title @s actionbar {tc('Набор: ' + title, color, True)}"])

fn("util/prep", """
clear @s
effect clear @s
effect give @s minecraft:instant_health 1 10 true
effect give @s minecraft:saturation 1 20 true
extinguish @s
""".replace("extinguish @s", "data merge entity @s {}" if False else "effect give @s minecraft:fire_resistance 1 0 true"))

fn("util/give_menu", f"""
clear @s minecraft:warped_fungus_on_a_stick[custom_data~{{pvp_menu:1b}}]
item replace entity @s hotbar.8 with {MENU_ITEM}
""")
fn("util/heal", """
effect clear @s
effect give @s minecraft:instant_health 1 10 true
effect give @s minecraft:saturation 1 20 true
playsound minecraft:entity.player.levelup master @s ~ ~ ~ 0.6 1.6
title @s actionbar {text:"❤ Вылечен",color:"red",bold:true}
""")
fn("util/clear_inv", f"""
clear @s
function {NS}:util/give_menu
title @s actionbar {{text:"Инвентарь очищен",color:"gray"}}
""")
fn("util/clear_bots", """
kill @e[tag=pvp_bot]
kill @e[tag=pvp_dummy]
kill @e[tag=pvp_ctarget]
kill @e[tag=pvp_horse]
function pvp:pbot/clear with storage pvp:s
scoreboard players set #waves_on pvp.sys 0
title @s actionbar {text:"Все боты убраны",color:"red"}
""")
fn("util/clean_junk", "kill @e[type=#pvp:junk]")
fn("util/reset_arena", [fill((-20, 101, 40), (20, 113, 80), "minecraft:air"), fill((-20, 114, 40), (20, 126, 80), "minecraft:air"),
                        f"execute positioned 0 100 60 run kill @e[type=#pvp:junk,distance=..40]",
                        'title @s actionbar {text:"Арена очищена",color:"yellow"}'])
fn("util/reset_crystal", [fill((-75, 101, -15), (-45, 125, 15), "minecraft:air"),
                          fill((-75, 100, -15), (-45, 100, 15), "minecraft:obsidian"),
                          f"execute positioned -60 100 0 run kill @e[type=#pvp:junk,distance=..30]",
                          'title @s actionbar {text:"Кристальная арена очищена",color:"yellow"}'])
fn("util/reset_all", f"""
function {NS}:util/reset_arena
function {NS}:util/reset_crystal
{fill((-80, 101, 40), (-40, 115, 58), "minecraft:air")}
{fill((-80, 102, 59), (-40, 115, 80), "minecraft:air")}
function {NS}:util/clean_junk
title @s actionbar {{text:"Все арены очищены",color:"yellow"}}
""")
fn("util/daynight", """
execute store result score #t pvp.sys run time query daytime
execute if score #t pvp.sys matches 12000.. run time set 6000
execute if score #t pvp.sys matches ..11999 run time set 18000
""")
fn("util/reset_stats", """
scoreboard players set @a pvp.kills 0
scoreboard players set @a pvp.deaths 0
scoreboard players set @a pvp.dealt 0
scoreboard players set #best pvp.sys 0
scoreboard players set #bestc pvp.sys 0
scoreboard players set #wave pvp.sys 0
title @s actionbar {text:"Статистика сброшена",color:"gray"}
""")
fn("util/reset_combo", """
scoreboard players set #bestc pvp.sys 0
title @s actionbar {text:"Рекорд комбо сброшен",color:"gray"}
""")
fn("util/keepinv", """
execute store result score #k pvp.sys run gamerule minecraft:keep_inventory
execute if score #k pvp.sys matches 1 run gamerule minecraft:keep_inventory false
execute if score #k pvp.sys matches 0 run gamerule minecraft:keep_inventory true
execute if score #k pvp.sys matches 1 run title @s actionbar {text:"Вещи после смерти: теряются",color:"red"}
execute if score #k pvp.sys matches 0 run title @s actionbar {text:"Вещи после смерти: остаются",color:"green"}
""")
fn("util/regen", """
execute store result score #k pvp.sys run gamerule minecraft:natural_health_regeneration
execute if score #k pvp.sys matches 1 run gamerule minecraft:natural_health_regeneration false
execute if score #k pvp.sys matches 0 run gamerule minecraft:natural_health_regeneration true
execute if score #k pvp.sys matches 1 run title @s actionbar {text:"Регенерация выключена (UHC)",color:"red"}
execute if score #k pvp.sys matches 0 run title @s actionbar {text:"Регенерация включена",color:"green"}
""")
HORSE = snbt({"Tame": True, "Tags": ["pvp_horse"], "PersistenceRequired": True,
              "equipment": "@raw:{saddle:" + st("saddle") + ",body:" + st("diamond_horse_armor") + "}",
              "drop_chances": "@raw:{saddle:0.0f,body:0.0f}",
              "attributes": [{"id": "minecraft:movement_speed", "base": "@raw:0.3375d"},
                             {"id": "minecraft:jump_strength", "base": "@raw:0.9d"},
                             {"id": "minecraft:max_health", "base": "@raw:30d"}],
              "Health": "@raw:30f", "Variant": 2})
fn("util/horse", f"""
summon minecraft:horse ~ ~ ~ {HORSE}
title @s actionbar {{text:"🐎 Конь рядом — садись ПКМ",color:"aqua"}}
""")

files[f"data/{NS}/tags/entity_type/junk.json"] = json.dumps({"values": [
    "minecraft:item", "minecraft:arrow", "minecraft:spectral_arrow", "minecraft:trident", "minecraft:experience_orb",
    "minecraft:end_crystal", "minecraft:wind_charge", "minecraft:fishing_bobber", "minecraft:splash_potion", "minecraft:lingering_potion", "minecraft:tnt",
    "minecraft:firework_rocket"]}, indent=1)

# ---------------- боты
SPAWN = "0 101 72"
for k, (name, color, make) in BOTS.items():
    fn(f"bot/make_{k}", [make(), "tag @e[tag=pvp_new] remove pvp_new"] +
       (["scoreboard players set @e[tag=pvp_totem,tag=!pvp_lived] pvp.lives 3", "tag @e[tag=pvp_totem] add pvp_lived"] if k == "totem" else []))
    fn(f"bot/spawn_{k}", f"""
execute unless entity @s[x=-20,y=95,z=40,dx=40,dy=40,dz=40] run function {NS}:tp/arena
execute positioned {SPAWN} run function {NS}:bot/make_{k}
title @s actionbar {tc('Бот: ' + name + ' — в бой!', color, True)}
""")
fn("bot/spawn_crowd", f"""
function {NS}:util/clear_quiet
execute unless entity @s[x=-20,y=95,z=40,dx=40,dy=40,dz=40] run function {NS}:tp/arena
execute positioned -4 101 72 run function {NS}:bot/make_medium
execute positioned 0 101 74 run function {NS}:bot/make_medium
execute positioned 4 101 72 run function {NS}:bot/make_medium
execute positioned 0 101 78 run function {NS}:bot/make_archer
title @s actionbar {{text:"Толпа идёт!",color:"gold",bold:true}}
""")
fn("bot/spawn_archer_bow", f"""
execute positioned 0 101 -80 run function {NS}:bot/make_archer
title @s actionbar {{text:"Дуэль с лучником",color:"aqua",bold:true}}
""")
fn("bot/at_mace", [f"execute positioned 60 101 48 run function {NS}:bot/make_hard",
                   'title @s actionbar {text:"Мастер идёт к тебе",color:"red",bold:true}'])
fn("bot/at_crystal", [f"execute positioned -60 101 -12 run function {NS}:bot/make_totem",
                      'title @s actionbar {text:"Тотемщик идёт к тебе",color:"light_purple",bold:true}'])
fn("bot/retotem", """
item replace entity @s weapon.offhand with minecraft:totem_of_undying
scoreboard players remove @s pvp.lives 1
""")
RIDER = ("summon minecraft:zombie_horse ~ ~ ~ " + snbt({
    "Tame": True, "Tags": ["pvp_bot", "pvp_horse"], "PersistenceRequired": True,
    "equipment": "@raw:{saddle:" + st("saddle") + "}", "drop_chances": "@raw:{saddle:0.0f}",
    "attributes": [{"id": "minecraft:movement_speed", "base": "@raw:0.3d"}, {"id": "minecraft:max_health", "base": "@raw:25d"}],
    "Health": "@raw:25f",
    "Passengers": ["@raw:" + snbt({
        "id": "minecraft:zombie", "IsBaby": False, "PersistenceRequired": True, "CanPickUpLoot": False,
        "Tags": ["pvp_bot"], "CustomName": f"@raw:{tc('Рыцарь', 'red', True)}", "CustomNameVisible": True,
        "equipment": "@raw:{" + ",".join(f"{s}:{v}" for s, v in dict(armor_eq("iron", 2), mainhand=st("iron_spear")).items()) + "}",
        "drop_chances": "@raw:{head:0.0f,chest:0.0f,legs:0.0f,feet:0.0f,mainhand:0.0f}",
        "attributes": [{"id": "minecraft:follow_range", "base": "@raw:48d"}, {"id": "minecraft:spawn_reinforcements", "base": "@raw:0d"}]})]}))
fn("bot/spawn_rider", f"""
function {NS}:util/clear_quiet
execute positioned -60 101 45 run {RIDER}
title @s actionbar {{text:"Рыцарь на коне-зомби!",color:"red",bold:true}}
""")

# ---------------- манекены
fn("dummy/make", [dummy("Манекен", "gold"), "tag @e[tag=pvp_new] remove pvp_new"])
fn("dummy/make_armored", [dummy("Манекен в броне", "gold", armor_eq("netherite", 4)), "tag @e[tag=pvp_new] remove pvp_new"])
fn("dummy/make_moving", [dummy("Бегающий", "yellow", speed=0.3), "tag @e[tag=pvp_new] remove pvp_new"])
fn("dummy/make_crystal", [dummy("Цель", "light_purple", dict(armor_eq("netherite", 4), offhand=st("totem_of_undying")), hp=20,
                                tags=("pvp_ctarget", "pvp_totem")),
                          "scoreboard players set @e[tag=pvp_totem,tag=!pvp_lived] pvp.lives 50", "tag @e[tag=pvp_totem] add pvp_lived",
                          "tag @e[tag=pvp_new] remove pvp_new"])
fn("dummy/spawn_row", [f"function {NS}:util/clear_quiet"] + [f"execute positioned {x} 101 -6 run function {NS}:dummy/make" for x in range(50, 71, 5)] +
   ['title @s actionbar {text:"Бей манекены — урон и комбо внизу экрана",color:"gold"}'])
fn("dummy/spawn_armored", [f"function {NS}:util/clear_quiet"] + [f"execute positioned {x} 101 -6 run function {NS}:dummy/make_armored" for x in (55, 60, 65)])
fn("dummy/spawn_moving", [f"function {NS}:util/clear_quiet"] + [f"execute positioned {x} 101 -4 run function {NS}:dummy/make_moving" for x in (54, 60, 66)])
fn("dummy/spawn_crystal", [f"function {NS}:util/clear_quiet"] + [f"execute positioned -60 101 -5 run function {NS}:dummy/make_crystal",
                           'title @s actionbar {text:"Цель с 50 тотемами — взрывай!",color:"light_purple"}'])
fn("dummy/spawn_targets", [f"function {NS}:util/clear_quiet"] + [f"execute positioned {x} 101 {z} run function {NS}:dummy/make" for x, z in ((-3, -64), (3, -64), (0, -79), (-3, -93), (3, -93))])
fn("dummy/spawn_moving_targets", [f"function {NS}:util/clear_quiet"] + [f"execute positioned {x} 101 {z} run function {NS}:dummy/make_moving" for x, z in ((0, -66), (-4, -81), (4, -88))])
fn("dummy/spawn_mace", [f"function {NS}:util/clear_quiet"] + [f"execute positioned {x} 101 {z} run function {NS}:dummy/make" for x, z in ((52, 56), (68, 56), (60, 60))])
fn("dummy/spawn_joust", [f"function {NS}:util/clear_quiet"] + [f"execute positioned {x} 101 {z} run function {NS}:dummy/make" for x, z in ((-70, 63), (-60, 63), (-50, 63))])
fn("dummy/clear", """
kill @e[tag=pvp_dummy]
kill @e[tag=pvp_ctarget]
title @s actionbar {text:"Манекены убраны",color:"red"}
""")
fn("dummy/tick", f"""
execute store result score @s pvp.hpn run data get entity @s Health 10
execute if score @s pvp.hpp > @s pvp.hpn run function {NS}:dummy/hit
execute if score @s pvp.ct matches 1.. run scoreboard players remove @s pvp.ct 1
execute if score @s pvp.hpn matches ..9000 run function {NS}:dummy/refill
scoreboard players operation @s pvp.hpp = @s pvp.hpn
""")
fn("dummy/refill", """
data modify entity @s Health set value 1000f
scoreboard players set @s pvp.hpn 10000
""")
fn("dummy/hit", f"""
scoreboard players operation @s pvp.dmg = @s pvp.hpp
scoreboard players operation @s pvp.dmg -= @s pvp.hpn
execute if score @s pvp.ct matches 1.. run scoreboard players add @s pvp.combo 1
execute unless score @s pvp.ct matches 1.. run scoreboard players set @s pvp.combo 1
scoreboard players set @s pvp.ct 30
scoreboard players operation @s pvp.dw = @s pvp.dmg
scoreboard players operation @s pvp.dw /= #10 {NS}.sys
scoreboard players operation @s pvp.df = @s pvp.dmg
scoreboard players operation @s pvp.df %= #10 {NS}.sys
execute if score @s pvp.combo > #bestc {NS}.sys run scoreboard players operation #bestc {NS}.sys = @s pvp.combo
title @a[distance=..24] actionbar [{tc("Урон ", "gray")},{{score:{{name:"@s",objective:"pvp.dw"}},color:"red",bold:true}},{{text:".",color:"red",bold:true}},{{score:{{name:"@s",objective:"pvp.df"}},color:"red",bold:true}},{tc(" HP   ·   Комбо ", "gray")},{{score:{{name:"@s",objective:"pvp.combo"}},color:"gold",bold:true}},{tc("   ·   Рекорд ", "gray")},{{score:{{name:"#bestc",objective:"pvp.sys"}},color:"yellow"}}]
""")

# ---------------- волны
fn("wave/start", f"""
function {NS}:util/clear_quiet
function {NS}:tp/arena
scoreboard players set #wave {NS}.sys 0
scoreboard players set #wt {NS}.sys 40
scoreboard players set #waves_on {NS}.sys 1
title @s title {tc("🌊 Волны", "aqua", True)}
title @s subtitle {tc("Продержись как можно дольше", "gray")}
""")
fn("wave/stop", f"""
scoreboard players set #waves_on {NS}.sys 0
kill @e[tag=pvp_wave]
tellraw @a [{tc("🌊 Волны остановлены. Дошёл до волны ", "aqua")},{{score:{{name:"#wave",objective:"pvp.sys"}},color:"gold",bold:true}}]
""")
fn("wave/tick", f"""
execute store result score #cnt {NS}.sys if entity @e[tag=pvp_wave]
execute if score #cnt {NS}.sys matches 0 run scoreboard players add #wt {NS}.sys 1
execute if score #cnt {NS}.sys matches 0 if score #wt {NS}.sys matches 60 as @a run title @s actionbar {tc("Следующая волна через 2…", "aqua")}
execute if score #cnt {NS}.sys matches 0 if score #wt {NS}.sys matches 100.. run function {NS}:wave/next
""")
fn("wave/next", f"""
scoreboard players set #wt {NS}.sys 0
scoreboard players add #wave {NS}.sys 1
execute if score #wave {NS}.sys > #best {NS}.sys run scoreboard players operation #best {NS}.sys = #wave {NS}.sys
scoreboard players operation #n {NS}.sys = #wave {NS}.sys
execute if score #n {NS}.sys matches 7.. run scoreboard players set #n {NS}.sys 6
scoreboard players add #n {NS}.sys 1
data modify storage pvp:w kit set from storage pvp:s kit
data modify storage pvp:w mode set value "wave"
data modify storage pvp:w x set value 0
data modify storage pvp:w y set value 101
data modify storage pvp:w z set value 74
data modify storage pvp:w diff set value "easy"
execute if score #wave {NS}.sys matches 3..4 run data modify storage pvp:w diff set value "normal"
execute if score #wave {NS}.sys matches 5..7 run data modify storage pvp:w diff set value "hard"
execute if score #wave {NS}.sys matches 8.. run data modify storage pvp:w diff set value "master"
scoreboard players operation #pc {NS}.sys = #wave {NS}.sys
scoreboard players remove #pc {NS}.sys 1
scoreboard players set #3 {NS}.sys 3
scoreboard players operation #pc {NS}.sys /= #3 {NS}.sys
scoreboard players add #pc {NS}.sys 1
execute if score #pc {NS}.sys matches 5.. run scoreboard players set #pc {NS}.sys 4
execute store result storage pvp:w count int 1 run scoreboard players get #pc {NS}.sys
scoreboard players set #ok {NS}.sys 0
execute store success score #ok {NS}.sys run function {NS}:pbot/do with storage pvp:w
execute unless score #ok {NS}.sys matches 1 run function {NS}:wave/spawn_mobs
execute as @a run title @s title [{tc("Волна ", "aqua", True)},{{score:{{name:"#wave",objective:"pvp.sys"}},color:"gold",bold:true}}]
execute as @a run title @s subtitle {tc("", "gray")}
execute as @a at @s run playsound minecraft:event.raid.horn master @s ~ ~ ~ 0.7 1.2
execute as @a[tag=!pvp_pbot] run effect give @s minecraft:instant_health 1 1 true
""")
fn("wave/spawn_mobs", f"""
function {NS}:wave/spawn_loop
spreadplayers 0 68 2 10 under 103 false @e[tag=pvp_spread]
tag @e[tag=pvp_spread] remove pvp_spread
""")
fn("wave/spawn_loop", f"""
scoreboard players remove #n {NS}.sys 1
execute store result score #r {NS}.sys run random value 1..10
execute positioned {SPAWN} run function {NS}:wave/spawn_one
execute if score #n {NS}.sys matches 2.. run function {NS}:wave/spawn_loop
""")
fn("wave/spawn_one", f"""
execute if score #wave {NS}.sys matches ..2 if score #r {NS}.sys matches ..8 run function {NS}:bot/make_easy
execute if score #wave {NS}.sys matches ..2 if score #r {NS}.sys matches 9.. run function {NS}:bot/make_archer
execute if score #wave {NS}.sys matches 3..4 if score #r {NS}.sys matches ..6 run function {NS}:bot/make_medium
execute if score #wave {NS}.sys matches 3..4 if score #r {NS}.sys matches 7..8 run function {NS}:bot/make_archer
execute if score #wave {NS}.sys matches 3..4 if score #r {NS}.sys matches 9.. run function {NS}:bot/make_xbow
execute if score #wave {NS}.sys matches 5..6 if score #r {NS}.sys matches ..5 run function {NS}:bot/make_hard
execute if score #wave {NS}.sys matches 5..6 if score #r {NS}.sys matches 6..7 run function {NS}:bot/make_axe
execute if score #wave {NS}.sys matches 5..6 if score #r {NS}.sys matches 8.. run function {NS}:bot/make_archer
execute if score #wave {NS}.sys matches 7.. if score #r {NS}.sys matches ..4 run function {NS}:bot/make_hard
execute if score #wave {NS}.sys matches 7.. if score #r {NS}.sys matches 5..6 run function {NS}:bot/make_totem
execute if score #wave {NS}.sys matches 7.. if score #r {NS}.sys matches 7..8 run function {NS}:bot/make_axe
execute if score #wave {NS}.sys matches 7.. if score #r {NS}.sys matches 9.. run function {NS}:bot/make_xbow
tag @e[tag=pvp_bot,tag=!pvp_wave,distance=..1] add pvp_spread
tag @e[tag=pvp_bot,tag=!pvp_wave,distance=..1] add pvp_wave
""")

# ---------------- смерть / респаун
fn("respawn", f"""
scoreboard players set @s pvp.died 0
execute if score #waves_on {NS}.sys matches 1 run function {NS}:wave/stop
execute if entity @e[tag=pvp_pbot] run tellraw @s {tc("☠ Бот победил. Ещё раз — табличка или меню.", "red")}
function {NS}:pbot/clear with storage pvp:s
tp @s 0 101 3 180 0
effect give @s minecraft:instant_health 1 10 true
effect give @s minecraft:saturation 1 20 true
function {NS}:util/give_menu
title @s title {tc("☠", "red", True)}
title @s subtitle {tc("Возвращение в лобби", "gray")}
""")

# ---------------- боты-игроки (нужен мод Aurora; без него — мобы)
SPAWN_P = "0 101 74"
fn("pbot/do", ["$return run execute positioned $(x) $(y) $(z) rotated 180 0 run aurorabot spawn $(kit) $(diff) $(mode) $(count)"])


def pbot(name, diff, mode="duel", count=1, pos=SPAWN_P, tp="tp/arena", fallback="bot/spawn_hard", kit=None, msg=None):
    x, y, z = pos.split()
    lines = [f"function {NS}:util/clear_quiet"]
    if tp:
        lines.append(f"execute unless entity @s[x=-20,y=95,z=40,dx=40,dy=40,dz=40] run function {NS}:{tp}")
    if kit:
        lines.append(f'data modify storage pvp:b kit set value "{kit}"')
    else:
        lines.append("data modify storage pvp:b kit set from storage pvp:s kit")
    lines += [f'data modify storage pvp:b diff set value "{diff}"', f'data modify storage pvp:b mode set value "{mode}"',
              f"data modify storage pvp:b count set value {count}", f"data modify storage pvp:b x set value {x}",
              f"data modify storage pvp:b y set value {y}", f"data modify storage pvp:b z set value {z}",
              f"scoreboard players set #ok {NS}.sys 0",
              f"execute store success score #ok {NS}.sys run function {NS}:pbot/do with storage pvp:b",
              f"execute unless score #ok {NS}.sys matches 1 run function {NS}:{fallback}",
              f"execute unless score #ok {NS}.sys matches 1 run tellraw @s {tc('Боты-игроки работают с модом Aurora — пока вместо них мобы', 'gray')}",
              f"execute if score #ok {NS}.sys matches 1 run title @s actionbar {tc(msg or ('Бот: ' + {'easy': 'Лёгкий', 'normal': 'Средний', 'hard': 'Сложный', 'master': 'Мастер'}[diff] + ' — в бой!'), 'gold', True)}"]
    fn(name, lines)


pbot("pbot/easy", "easy", fallback="bot/spawn_easy")
pbot("pbot/normal", "normal", fallback="bot/spawn_medium")
pbot("pbot/hard", "hard")
pbot("pbot/master", "master", fallback="bot/spawn_totem")
pbot("pbot/two", "hard", count=2, fallback="bot/spawn_crowd", msg="Двое против тебя!")
pbot("pbot/ffa", "master", mode="bots", count=2, fallback="bot/spawn_crowd", msg="Бот против бота — смотри со стороны")
pbot("pbot/mace_hard", "hard", pos="60 101 48", tp=None, kit="mace", msg="Бот с булавой!")
pbot("pbot/crystal_hard", "hard", pos="-60 101 -10", tp=None, kit="crystal", msg="Бот с тотемами идёт к тебе")
pbot("pbot/bow_duel", "hard", pos="0 101 -85", tp=None, kit="bow", fallback="bot/spawn_archer_bow", msg="Дуэль на луках!")
fn("pbot/clear", ["$aurorabot clear silent$(e)"])
fn("util/clear_quiet", f"""
kill @e[tag=pvp_bot]
kill @e[tag=pvp_dummy]
kill @e[tag=pvp_ctarget]
kill @e[tag=pvp_horse]
function {NS}:pbot/clear with storage pvp:s
scoreboard players set #waves_on {NS}.sys 0
""")

# ---------------- редактор раскладки
fn("kit/layout", ["$aurorakit apply $(kit)"])
fn("kit/save_layout", [f"execute store success score #ok {NS}.sys run function {NS}:kit/save_do with storage pvp:s",
                       f"execute unless score #ok {NS}.sys matches 1 run tellraw @s {tc('Раскладка работает с модом Aurora', 'gray')}",
                       "playsound minecraft:block.note_block.pling master @s ~ ~ ~ 1 1.6"])
fn("kit/save_do", ["$return run aurorakit save $(kit)"])
fn("kit/reset_layout", [f"function {NS}:kit/reset_do with storage pvp:s"])
fn("kit/reset_do", ["$aurorakit reset$(e)"])

fn("util/menu", "dialog show @s pvp:menu")
fn("event/bot_down", f"""
playsound minecraft:entity.player.levelup master @s ~ ~ ~ 0.8 1.4
execute if entity @e[tag=pvp_pbot] run title @s actionbar {tc("✔ Бот повержен", "green", True)}
execute unless entity @e[tag=pvp_pbot] unless score #waves_on {NS}.sys matches 1 run title @s title {tc("Победа!", "gold", True)}
execute unless entity @e[tag=pvp_pbot] unless score #waves_on {NS}.sys matches 1 run title @s subtitle {tc("Возьми другой набор или бота посложнее", "gray")}
""")


# ---------------- меню в чате
def btn(label, val, color, hover):
    return snbt({"text": f"[{label}]", "color": color, "bold": False,
                 "click_event": "@raw:" + snbt({"action": "run_command", "command": f"/trigger pvp set {val}"}),
                 "hover_event": "@raw:" + snbt({"action": "show_text", "value": hover})})


def row(title, items):
    parts = [tc(title + "  ", "gray")]
    for f, label, color in items:
        parts.append(btn(label, tv(f), color, f"Нажми — {label}"))
        parts.append('" "')
    return "tellraw @s [" + ",".join(parts) + "]"


kit_btns = [(f"kit/{k}", KITS[k][0].split(" ", 1)[1], KITS[k][1]) for k in KITS]
fn("menu", [
    'tellraw @s ""',
    f"tellraw @s {tc('━━━━━━━━━  ⚔ Aurora PvP  ━━━━━━━━━', 'light_purple', True)}",
    row("Наборы:", kit_btns[:6]),
    row("        ", kit_btns[6:]),
    row("Раскладка:", [("kit/save_layout", "💾 Сохранить", "light_purple"), ("kit/reset_layout", "↺ Сбросить", "gray")]),
    row("Боты:  ", [("pbot/easy", "Лёгкий", "green"), ("pbot/normal", "Средний", "yellow"), ("pbot/hard", "Сложный", "red"),
                   ("pbot/master", "Мастер", "dark_red"), ("pbot/two", "2×Сложный", "red")]),
    row("        ", [("pbot/ffa", "Бот vs бот", "light_purple"), ("wave/start", "Волны", "aqua"), ("wave/stop", "Стоп", "gray"),
                   ("bot/spawn_crowd", "Мобы", "gold"), ("util/clear_bots", "Убрать всех", "red")]),
    row("Арены: ", [("tp/lobby", "Лобби", "gray"), ("tp/arena", "1×1", "gold"), ("tp/dummies", "Манекены", "gold"),
                   ("tp/crystal", "Кристаллы", "light_purple"), ("tp/bow", "Тир", "green"), ("tp/mace", "Булава", "aqua"),
                   ("tp/joust", "Копья", "aqua")]),
    row("Разное:", [("util/heal", "Лечение", "red"), ("util/reset_all", "Сброс арен", "yellow"), ("util/daynight", "День/ночь", "yellow"),
                   ("util/horse", "Конь", "aqua"), ("util/clear_inv", "Очистить", "gray")]),
    row("        ", [("util/keepinv", "Вещи при смерти", "yellow"), ("util/regen", "Регенерация", "yellow"),
                   ("util/reset_stats", "Сброс стат.", "gray")]),
    f"tellraw @s {tc('━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━', 'light_purple', True)}",
])
fn("menu_item", """
scoreboard players set @s pvp.menu 0
dialog show @s pvp:menu
""")


# ---------------- окна-меню (диалоги 1.21.6+): Esc → Aurora PvP, клавиша быстрых действий, звезда
def jtext(t, color="white", bold=False):
    d = {"text": t, "color": color}
    if bold:
        d["bold"] = True
    return d


def dbtn(label, func, color="white", tip=None, width=118):
    b = {"label": jtext(label, color), "width": width,
         "action": {"type": "minecraft:run_command", "command": f"/trigger pvp set {tv(func)}"}}
    if tip:
        b["tooltip"] = jtext(tip, "gray")
    return b


def nav(label, dialog, color="light_purple", width=118):
    return {"label": jtext(label, color), "width": width, "action": {"type": "minecraft:show_dialog", "dialog": f"pvp:{dialog}"}}


def dialog(name, title, body, actions, columns=3, back=True):
    d = {"type": "minecraft:multi_action", "title": jtext(title, "light_purple", True),
         "body": [{"type": "minecraft:plain_message", "contents": jtext(body, "gray"), "width": 360}],
         "actions": actions, "columns": columns, "pause": False}
    if name == "menu":
        d["external_title"] = jtext("⚔ Aurora PvP", "light_purple")
    if back:
        d["exit_action"] = {"label": jtext("◀ Назад"), "width": 200, "action": {"type": "minecraft:show_dialog", "dialog": "pvp:menu"}}
    else:
        d["exit_action"] = {"label": jtext("Закрыть"), "width": 200}
    files[f"data/{NS}/dialog/{name}.json"] = json.dumps(d, ensure_ascii=False, indent=1)


dialog("menu", "⚔ Aurora PvP", "Выбери раздел. Это окно всегда есть в меню паузы (Esc) и открывается звездой.", [
    nav("⚔ Наборы", "kits"), nav("🤖 Боты", "bots"), nav("🗺 Арены", "arenas"),
    dbtn("❤ Лечение", "util/heal", "red"), dbtn("✖ Убрать ботов", "util/clear_bots", "red"), nav("⚙ Разное", "misc"),
], back=False)
dialog("kits", "⚔ Наборы", "Турнирные составы. Бот возьмёт тот же набор, что у тебя.",
       [dbtn(KITS[k][0], f"kit/{k}", KITS[k][1], ", ".join(l for l in KITS[k][2] if l)) for k in kit_ids] +
       [dbtn("💾 Сохранить раскладку", "kit/save_layout", "light_purple", "Разложи предметы и нажми — дальше набор будет выдаваться так"),
        dbtn("↺ Обычная раскладка", "kit/reset_layout", "gray")])
dialog("bots", "🤖 Боты", "Боты — игроки с твоим набором: кулдаун, криты, щит, тотемы, яблоки.", [
    dbtn("Лёгкий", "pbot/easy", "green", "Медленно поворачивается и мажет"),
    dbtn("Средний", "pbot/normal", "yellow", "Стрейф, щит, яблоки"),
    dbtn("Сложный", "pbot/hard", "red", "Криты, w-tap, топор против щита"),
    dbtn("Мастер", "pbot/master", "dark_red", "Почти без ошибок"),
    dbtn("2 × Сложный", "pbot/two", "red", "Бой один против двух"),
    dbtn("Бот против бота", "pbot/ffa", "light_purple", "Двое мастеров дерутся между собой"),
    dbtn("🌊 Волны", "wave/start", "aqua", "С каждой волной ботов больше и они сильнее"),
    dbtn("■ Стоп волн", "wave/stop", "gray"),
    dbtn("✖ Убрать всех", "util/clear_bots", "red"),
])
dialog("arenas", "🗺 Арены", "Телепорт на площадки.", [
    dbtn("Лобби", "tp/lobby", "gray"), dbtn("Арена 1×1", "tp/arena", "gold"), dbtn("Манекены", "tp/dummies", "gold", "Урон и комбо"),
    dbtn("Кристаллы", "tp/crystal", "light_purple"), dbtn("Тир", "tp/bow", "green"), dbtn("Булава", "tp/mace", "aqua"),
    dbtn("Копья и кони", "tp/joust", "aqua"),
])
dialog("misc", "⚙ Разное", "Правила мира и полезное.", [
    dbtn("❤ Лечение", "util/heal", "red"), dbtn("↺ Сброс арен", "util/reset_all", "yellow"), dbtn("☀ День/ночь", "util/daynight", "yellow"),
    dbtn("Вещи при смерти", "util/keepinv", "yellow", "Переключить: терять или оставлять"),
    dbtn("Регенерация", "util/regen", "yellow", "Выключить для UHC"), dbtn("Очистить инвентарь", "util/clear_inv", "gray"),
    dbtn("🐎 Конь", "util/horse", "aqua"), dbtn("⟲ Сброс статистики", "util/reset_stats", "gray"),
    dbtn("☰ Меню в чате", "menu", "gray"),
])
files["data/minecraft/tags/dialog/pause_screen_additions.json"] = json.dumps({"values": ["pvp:menu"]})
files["data/minecraft/tags/dialog/quick_actions.json"] = json.dumps({"values": ["pvp:menu"]})

trig = [f"execute if score @s pvp matches 1 run function {NS}:menu"]
for f_, v in TRIG.items():
    trig.append(f"execute if score @s pvp matches {v} run function {NS}:{f_}")
trig += ["scoreboard players set @s pvp 0"]
fn("trigger", trig)

# ---------------- теги функций и мета
files["data/minecraft/tags/function/load.json"] = json.dumps({"values": [f"{NS}:load"]})
files["data/minecraft/tags/function/tick.json"] = json.dumps({"values": [f"{NS}:tick"]})
files["pack.mcmeta"] = json.dumps({"pack": {"description": "Aurora PvP — тренировка: арены, боты, киты, манекены",
                                            "min_format": [94, 1], "max_format": [94, 1]}}, ensure_ascii=False, indent=1)

if os.path.exists(OUT):
    shutil.rmtree(OUT)
for path, content in files.items():
    p = os.path.join(OUT, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as f:
        f.write(content)
print(len(files), "файлов")
