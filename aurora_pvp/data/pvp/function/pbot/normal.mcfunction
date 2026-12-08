function pvp:util/clear_quiet
execute unless entity @s[x=-20,y=95,z=40,dx=40,dy=40,dz=40] run function pvp:tp/arena
data modify storage pvp:b kit set from storage pvp:s kit
data modify storage pvp:b diff set value "normal"
data modify storage pvp:b mode set value "duel"
data modify storage pvp:b count set value 1
data modify storage pvp:b x set value 0
data modify storage pvp:b y set value 101
data modify storage pvp:b z set value 74
scoreboard players set #ok pvp.sys 0
execute store success score #ok pvp.sys run function pvp:pbot/do with storage pvp:b
execute unless score #ok pvp.sys matches 1 run function pvp:bot/spawn_medium
execute unless score #ok pvp.sys matches 1 run tellraw @s {text:"Боты-игроки работают с модом Aurora — пока вместо них мобы",color:"gray",italic:0b}
execute if score #ok pvp.sys matches 1 run title @s actionbar {text:"Бот: Средний — в бой!",color:"gold",italic:0b,bold:1b}
