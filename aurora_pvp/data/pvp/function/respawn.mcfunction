scoreboard players set @s pvp.died 0
execute if score #waves_on pvp.sys matches 1 run function pvp:wave/stop
tp @s 0 101 0 180 0
effect give @s minecraft:instant_health 1 10 true
effect give @s minecraft:saturation 1 20 true
function pvp:util/give_menu
title @s title {text:"☠",color:"red",italic:0b,bold:1b}
title @s subtitle {text:"Возвращение в лобби",color:"gray",italic:0b}
