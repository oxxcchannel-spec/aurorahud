execute store result score #k pvp.sys run gamerule minecraft:natural_health_regeneration
execute if score #k pvp.sys matches 1 run gamerule minecraft:natural_health_regeneration false
execute if score #k pvp.sys matches 0 run gamerule minecraft:natural_health_regeneration true
execute if score #k pvp.sys matches 1 run title @s actionbar {text:"Регенерация выключена (UHC)",color:"red"}
execute if score #k pvp.sys matches 0 run title @s actionbar {text:"Регенерация включена",color:"green"}
