fill -75 101 -15 -45 125 15 minecraft:air
fill -75 100 -15 -45 100 15 minecraft:obsidian
execute positioned -60 100 0 run kill @e[type=#pvp:junk,distance=..30]
title @s actionbar {text:"Кристальная арена очищена",color:"yellow"}
