execute unless score #built pvp.sys matches 1.. if entity @a run function pvp:setup/first
scoreboard players enable @a pvp
execute as @a[scores={pvp=1..}] at @s run function pvp:trigger
execute as @a[scores={pvp.menu=1..}] run function pvp:menu_item
execute as @a[tag=!pvp_pbot,scores={pvp.died=1..}] run function pvp:respawn
execute as @e[type=minecraft:husk,tag=pvp_dummy] at @s run function pvp:dummy/tick
execute as @e[tag=pvp_totem] unless items entity @s weapon.offhand minecraft:totem_of_undying if score @s pvp.lives matches 1.. run function pvp:bot/retotem
execute if score #waves_on pvp.sys matches 1 run function pvp:wave/tick
execute if score #built pvp.sys matches 1 as @a[tag=!pvp_pbot,gamemode=!spectator,gamemode=!creative,y=-200,dy=285] run function pvp:tp/lobby
kill @e[tag=pvp_bot,y=-200,dy=285]
kill @e[tag=pvp_dummy,y=-200,dy=285]
scoreboard players add #sb pvp.sys 1
execute if score #sb pvp.sys matches 10.. run function pvp:sidebar
