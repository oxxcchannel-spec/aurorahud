function pvp:util/prep
item replace entity @s hotbar.0 with minecraft:diamond_sword[unbreakable={}] 1
effect give @s saturation infinite 0 true
function pvp:util/give_menu
execute if entity @s[tag=!pvp_pbot] run data modify storage pvp:s kit set value "boxing"
function pvp:kit/layout {kit:"boxing"}
playsound minecraft:item.armor.equip_netherite master @s ~ ~ ~ 1 1
title @s actionbar {text:"Набор: 🥊 Бокс",color:"white",italic:0b,bold:1b}
