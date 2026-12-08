function pvp:util/prep
item replace entity @s armor.head with minecraft:netherite_helmet[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.chest with minecraft:netherite_chestplate[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.legs with minecraft:netherite_leggings[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.feet with minecraft:netherite_boots[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s hotbar.0 with minecraft:netherite_spear[enchantments={"minecraft:lunge":3,"minecraft:unbreaking":3},unbreakable={}] 1
item replace entity @s hotbar.1 with minecraft:netherite_sword[enchantments={"minecraft:sharpness":5,"minecraft:unbreaking":3},unbreakable={}] 1
item replace entity @s hotbar.2 with minecraft:golden_apple 16
item replace entity @s hotbar.3 with minecraft:cooked_beef 64
item replace entity @s hotbar.4 with minecraft:ender_pearl 16
item replace entity @s weapon.offhand with minecraft:shield[unbreakable={}]
function pvp:util/give_menu
execute if entity @s[tag=!pvp_pbot] run data modify storage pvp:s kit set value "spear"
function pvp:kit/layout {kit:"spear"}
playsound minecraft:item.armor.equip_netherite master @s ~ ~ ~ 1 1
title @s actionbar {text:"Набор: 🔱 Копьё",color:"aqua",italic:0b,bold:1b}
