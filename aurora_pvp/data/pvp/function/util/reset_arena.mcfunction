fill -20 101 40 20 113 80 minecraft:air
fill -20 114 40 20 126 80 minecraft:air
execute positioned 0 100 60 run kill @e[type=#pvp:junk,distance=..40]
title @s actionbar {text:"Арена очищена",color:"yellow"}
