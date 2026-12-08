function pvp:util/clear_quiet
data modify storage pvp:b kit set value "crystal"
data modify storage pvp:b diff set value "hard"
data modify storage pvp:b mode set value "duel"
data modify storage pvp:b count set value 1
data modify storage pvp:b x set value -60
data modify storage pvp:b y set value 101
data modify storage pvp:b z set value -10
scoreboard players set #ok pvp.sys 0
execute store success score #ok pvp.sys run function pvp:pbot/do with storage pvp:b
execute unless score #ok pvp.sys matches 1 run function pvp:bot/spawn_hard
execute unless score #ok pvp.sys matches 1 run tellraw @s {text:"Боты-игроки работают с модом Aurora — пока вместо них мобы",color:"gray",italic:0b}
execute if score #ok pvp.sys matches 1 run title @s actionbar {text:"Бот с тотемами идёт к тебе",color:"gold",italic:0b,bold:1b}
