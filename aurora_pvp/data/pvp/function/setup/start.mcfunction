scoreboard players set #building pvp.sys 1
setblock 0 99 0 minecraft:barrier
tp @a 0 101 0
effect give @a minecraft:resistance 30 4 true
effect give @a minecraft:slow_falling 30 0 true
title @a title {text:"Aurora PvP",color:"light_purple",italic:0b,bold:1b}
title @a subtitle {text:"Строю арены… пара секунд",color:"gray",italic:0b}
forceload add -96 -96 96 96
schedule function pvp:setup/try 20t
