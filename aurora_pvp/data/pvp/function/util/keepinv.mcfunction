execute store result score #k pvp.sys run gamerule minecraft:keep_inventory
execute if score #k pvp.sys matches 1 run gamerule minecraft:keep_inventory false
execute if score #k pvp.sys matches 0 run gamerule minecraft:keep_inventory true
execute if score #k pvp.sys matches 1 run title @s actionbar {text:"Вещи после смерти: теряются",color:"red"}
execute if score #k pvp.sys matches 0 run title @s actionbar {text:"Вещи после смерти: остаются",color:"green"}
