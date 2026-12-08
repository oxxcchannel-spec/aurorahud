function pvp:util/prep
item replace entity @s armor.head with minecraft:netherite_helmet[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.chest with minecraft:netherite_chestplate[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.legs with minecraft:netherite_leggings[enchantments={"minecraft:protection":4},unbreakable={}]
item replace entity @s armor.feet with minecraft:netherite_boots[enchantments={"minecraft:protection":4,"minecraft:feather_falling":4},unbreakable={}]
item replace entity @s hotbar.0 with minecraft:mace[enchantments={"minecraft:density":5,"minecraft:wind_burst":1,"minecraft:unbreaking":3},unbreakable={}] 1
item replace entity @s hotbar.1 with minecraft:netherite_sword[enchantments={"minecraft:sharpness":5,"minecraft:unbreaking":3},unbreakable={}] 1
item replace entity @s hotbar.2 with minecraft:wind_charge 64
item replace entity @s hotbar.3 with minecraft:golden_apple 64
item replace entity @s hotbar.4 with minecraft:ender_pearl 16
item replace entity @s hotbar.5 with minecraft:mace[enchantments={"minecraft:breach":4,"minecraft:unbreaking":3},unbreakable={}] 1
item replace entity @s hotbar.6 with minecraft:netherite_axe[enchantments={"minecraft:sharpness":5},unbreakable={}] 1
item replace entity @s weapon.offhand with minecraft:shield[unbreakable={}]
item replace entity @s inventory.0 with minecraft:totem_of_undying 1
item replace entity @s inventory.1 with minecraft:totem_of_undying 1
item replace entity @s inventory.2 with minecraft:totem_of_undying 1
item replace entity @s inventory.3 with minecraft:totem_of_undying 1
item replace entity @s inventory.4 with minecraft:wind_charge 64
item replace entity @s inventory.5 with minecraft:elytra[enchantments={"minecraft:unbreaking":3},unbreakable={}] 1
item replace entity @s inventory.6 with minecraft:firework_rocket[fireworks={flight_duration:2}] 64
function pvp:util/give_menu
execute if entity @s[tag=!pvp_pbot] run data modify storage pvp:s kit set value "mace"
function pvp:kit/layout {kit:"mace"}
playsound minecraft:item.armor.equip_netherite master @s ~ ~ ~ 1 1
title @s actionbar {text:"Набор: 🔨 Булава",color:"aqua",italic:0b,bold:1b}
