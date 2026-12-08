function pvp:util/prep
item replace entity @s armor.head with minecraft:diamond_helmet[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.chest with minecraft:diamond_chestplate[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.legs with minecraft:diamond_leggings[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.feet with minecraft:diamond_boots[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s hotbar.0 with minecraft:diamond_sword[enchantments={"minecraft:sharpness":5,"minecraft:unbreaking":3},unbreakable={}] 1
item replace entity @s hotbar.1 with minecraft:cooked_beef 64
function pvp:util/give_menu
execute if entity @s[tag=!pvp_pbot] run data modify storage pvp:s kit set value "sword"
function pvp:kit/layout {kit:"sword"}
playsound minecraft:item.armor.equip_netherite master @s ~ ~ ~ 1 1
title @s actionbar {text:"Набор: ⚔ Меч",color:"gold",italic:0b,bold:1b}
