scoreboard players set @s pvp.died 0
execute if score #waves_on pvp.sys matches 1 run function pvp:wave/stop
execute if entity @e[tag=pvp_pbot] run tellraw @s {text:"☠ Бот победил. Ещё раз — табличка или меню.",color:"red",italic:0b}
function pvp:pbot/clear with storage pvp:s
tp @s 0 101 3 180 0
effect give @s minecraft:instant_health 1 10 true
effect give @s minecraft:saturation 1 20 true
function pvp:util/give_menu
title @s title {text:"☠",color:"red",italic:0b,bold:1b}
title @s subtitle {text:"Возвращение в лобби",color:"gray",italic:0b}
