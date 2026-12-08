function pvp:util/prep
item replace entity @s armor.head with minecraft:netherite_helmet[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.chest with minecraft:netherite_chestplate[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.legs with minecraft:netherite_leggings[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.feet with minecraft:netherite_boots[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s hotbar.0 with minecraft:netherite_sword[enchantments={"minecraft:sharpness":5,"minecraft:fire_aspect":2,"minecraft:unbreaking":3},unbreakable={}] 1
item replace entity @s hotbar.1 with minecraft:golden_apple 64
item replace entity @s hotbar.2 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s hotbar.3 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s hotbar.4 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_strength"}] 1
item replace entity @s hotbar.5 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_swiftness"}] 1
item replace entity @s hotbar.6 with minecraft:experience_bottle 64
item replace entity @s hotbar.7 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s weapon.offhand with minecraft:totem_of_undying
item replace entity @s inventory.0 with minecraft:totem_of_undying 1
item replace entity @s inventory.1 with minecraft:totem_of_undying 1
item replace entity @s inventory.2 with minecraft:experience_bottle 64
item replace entity @s inventory.3 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s inventory.4 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s inventory.5 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s inventory.6 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s inventory.7 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s inventory.8 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s inventory.9 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s inventory.10 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s inventory.11 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s inventory.12 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s inventory.13 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s inventory.14 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_healing"}] 1
item replace entity @s inventory.15 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_strength"}] 1
item replace entity @s inventory.16 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_strength"}] 1
item replace entity @s inventory.17 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_strength"}] 1
item replace entity @s inventory.18 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_strength"}] 1
item replace entity @s inventory.19 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_strength"}] 1
item replace entity @s inventory.20 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_swiftness"}] 1
item replace entity @s inventory.21 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_swiftness"}] 1
item replace entity @s inventory.22 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_swiftness"}] 1
item replace entity @s inventory.23 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_swiftness"}] 1
item replace entity @s inventory.24 with minecraft:splash_potion[potion_contents={potion:"minecraft:strong_swiftness"}] 1
item replace entity @s inventory.25 with minecraft:splash_potion[potion_contents={potion:"minecraft:fire_resistance"}] 1
item replace entity @s inventory.26 with minecraft:splash_potion[potion_contents={potion:"minecraft:fire_resistance"}] 1
item replace entity @s hotbar.8 with minecraft:splash_potion[potion_contents={potion:"minecraft:fire_resistance"}] 1
function pvp:util/give_menu
execute if entity @s[tag=!pvp_pbot] run data modify storage pvp:s kit set value "nethpot"
function pvp:kit/layout {kit:"nethpot"}
playsound minecraft:item.armor.equip_netherite master @s ~ ~ ~ 1 1
title @s actionbar {text:"Набор: 🧪 NethPot",color:"red",italic:0b,bold:1b}
