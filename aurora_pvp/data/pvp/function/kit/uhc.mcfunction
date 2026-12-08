function pvp:util/prep
item replace entity @s armor.head with minecraft:diamond_helmet[enchantments={"minecraft:protection":3},unbreakable={}]
item replace entity @s armor.chest with minecraft:diamond_chestplate[enchantments={"minecraft:protection":3},unbreakable={}]
item replace entity @s armor.legs with minecraft:diamond_leggings[enchantments={"minecraft:protection":3},unbreakable={}]
item replace entity @s armor.feet with minecraft:diamond_boots[enchantments={"minecraft:protection":3},unbreakable={}]
item replace entity @s hotbar.0 with minecraft:diamond_sword[enchantments={"minecraft:sharpness":3},unbreakable={}] 1
item replace entity @s hotbar.1 with minecraft:fishing_rod 1
item replace entity @s hotbar.2 with minecraft:bow[enchantments={"minecraft:power":2},unbreakable={}] 1
item replace entity @s hotbar.3 with minecraft:lava_bucket 1
item replace entity @s hotbar.4 with minecraft:water_bucket 1
item replace entity @s hotbar.5 with minecraft:cobblestone 64
item replace entity @s hotbar.6 with minecraft:golden_apple 6
item replace entity @s hotbar.7 with minecraft:cobweb 8
item replace entity @s weapon.offhand with minecraft:shield[unbreakable={}]
item replace entity @s inventory.0 with minecraft:arrow 32
item replace entity @s inventory.1 with minecraft:lava_bucket 1
item replace entity @s inventory.2 with minecraft:water_bucket 1
item replace entity @s inventory.3 with minecraft:oak_planks 64
item replace entity @s inventory.4 with minecraft:diamond_axe[enchantments={"minecraft:efficiency":3},unbreakable={}] 1
item replace entity @s inventory.5 with minecraft:cooked_beef 64
item replace entity @s inventory.6 with minecraft:crossbow[enchantments={"minecraft:piercing":1},unbreakable={}] 1
function pvp:util/give_menu
playsound minecraft:item.armor.equip_netherite master @s ~ ~ ~ 1 1
title @s actionbar {text:"Набор: 🧱 UHC",color:"yellow",italic:0b,bold:1b}
