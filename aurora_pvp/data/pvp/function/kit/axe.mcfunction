function pvp:util/prep
item replace entity @s armor.head with minecraft:diamond_helmet[unbreakable={}]
item replace entity @s armor.chest with minecraft:diamond_chestplate[unbreakable={}]
item replace entity @s armor.legs with minecraft:diamond_leggings[unbreakable={}]
item replace entity @s armor.feet with minecraft:diamond_boots[unbreakable={}]
item replace entity @s hotbar.0 with minecraft:diamond_axe[unbreakable={}] 1
item replace entity @s hotbar.1 with minecraft:diamond_sword[unbreakable={}] 1
item replace entity @s hotbar.2 with minecraft:crossbow[unbreakable={}] 1
item replace entity @s hotbar.3 with minecraft:bow[unbreakable={}] 1
item replace entity @s hotbar.4 with minecraft:arrow 5
item replace entity @s hotbar.5 with minecraft:cooked_beef 64
item replace entity @s weapon.offhand with minecraft:shield[unbreakable={}]
function pvp:util/give_menu
execute if entity @s[tag=!pvp_pbot] run data modify storage pvp:s kit set value "axe"
function pvp:kit/layout {kit:"axe"}
playsound minecraft:item.armor.equip_netherite master @s ~ ~ ~ 1 1
title @s actionbar {text:"Набор: 🪓 Топор",color:"gold",italic:0b,bold:1b}
