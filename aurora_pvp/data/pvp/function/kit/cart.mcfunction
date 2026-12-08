function pvp:util/prep
item replace entity @s armor.head with minecraft:netherite_helmet[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.chest with minecraft:netherite_chestplate[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.legs with minecraft:netherite_leggings[enchantments={"minecraft:blast_protection":4},unbreakable={}]
item replace entity @s armor.feet with minecraft:netherite_boots[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s hotbar.0 with minecraft:netherite_sword[enchantments={"minecraft:sharpness":5,"minecraft:unbreaking":3},unbreakable={}] 1
item replace entity @s hotbar.1 with minecraft:bow[enchantments={"minecraft:power":5,"minecraft:flame":1,"minecraft:infinity":1},unbreakable={}] 1
item replace entity @s hotbar.2 with minecraft:rail 64
item replace entity @s hotbar.3 with minecraft:tnt_minecart 1
item replace entity @s hotbar.4 with minecraft:tnt_minecart 1
item replace entity @s hotbar.5 with minecraft:golden_apple 64
item replace entity @s hotbar.6 with minecraft:ender_pearl 16
item replace entity @s hotbar.7 with minecraft:tnt_minecart 1
item replace entity @s weapon.offhand with minecraft:totem_of_undying
item replace entity @s inventory.0 with minecraft:arrow 1
item replace entity @s inventory.1 with minecraft:tnt_minecart 1
item replace entity @s inventory.2 with minecraft:tnt_minecart 1
item replace entity @s inventory.3 with minecraft:tnt_minecart 1
item replace entity @s inventory.4 with minecraft:tnt_minecart 1
item replace entity @s inventory.5 with minecraft:tnt_minecart 1
item replace entity @s inventory.6 with minecraft:tnt_minecart 1
item replace entity @s inventory.7 with minecraft:tnt_minecart 1
item replace entity @s inventory.8 with minecraft:tnt_minecart 1
item replace entity @s inventory.9 with minecraft:totem_of_undying 1
item replace entity @s inventory.10 with minecraft:totem_of_undying 1
item replace entity @s inventory.11 with minecraft:totem_of_undying 1
item replace entity @s inventory.12 with minecraft:totem_of_undying 1
item replace entity @s inventory.13 with minecraft:rail 64
item replace entity @s inventory.14 with minecraft:obsidian 64
function pvp:util/give_menu
execute if entity @s[tag=!pvp_pbot] run data modify storage pvp:s kit set value "cart"
function pvp:kit/layout {kit:"cart"}
playsound minecraft:item.armor.equip_netherite master @s ~ ~ ~ 1 1
title @s actionbar {text:"Набор: 🚂 Вагонетки",color:"red",italic:0b,bold:1b}
