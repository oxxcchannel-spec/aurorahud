function pvp:util/clear_quiet
tp @s 0 101 3 180 0
playsound minecraft:entity.enderman.teleport master @s ~ ~ ~ 0.6 1.2
title @s actionbar {text:"▶ Лобби",color:"light_purple",italic:0b,bold:1b}
