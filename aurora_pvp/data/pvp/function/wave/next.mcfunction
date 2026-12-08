scoreboard players set #wt pvp.sys 0
scoreboard players add #wave pvp.sys 1
execute if score #wave pvp.sys > #best pvp.sys run scoreboard players operation #best pvp.sys = #wave pvp.sys
scoreboard players operation #n pvp.sys = #wave pvp.sys
execute if score #n pvp.sys matches 7.. run scoreboard players set #n pvp.sys 6
scoreboard players add #n pvp.sys 1
data modify storage pvp:w kit set from storage pvp:s kit
data modify storage pvp:w mode set value "wave"
data modify storage pvp:w x set value 0
data modify storage pvp:w y set value 101
data modify storage pvp:w z set value 74
data modify storage pvp:w diff set value "easy"
execute if score #wave pvp.sys matches 3..4 run data modify storage pvp:w diff set value "normal"
execute if score #wave pvp.sys matches 5..7 run data modify storage pvp:w diff set value "hard"
execute if score #wave pvp.sys matches 8.. run data modify storage pvp:w diff set value "master"
scoreboard players operation #pc pvp.sys = #wave pvp.sys
scoreboard players remove #pc pvp.sys 1
scoreboard players set #3 pvp.sys 3
scoreboard players operation #pc pvp.sys /= #3 pvp.sys
scoreboard players add #pc pvp.sys 1
execute if score #pc pvp.sys matches 5.. run scoreboard players set #pc pvp.sys 4
execute store result storage pvp:w count int 1 run scoreboard players get #pc pvp.sys
scoreboard players set #ok pvp.sys 0
execute store success score #ok pvp.sys run function pvp:pbot/do with storage pvp:w
execute unless score #ok pvp.sys matches 1 run function pvp:wave/spawn_mobs
execute as @a run title @s title [{text:"Волна ",color:"aqua",italic:0b,bold:1b},{score:{name:"#wave",objective:"pvp.sys"},color:"gold",bold:true}]
execute as @a run title @s subtitle {text:"",color:"gray",italic:0b}
execute as @a at @s run playsound minecraft:event.raid.horn master @s ~ ~ ~ 0.7 1.2
execute as @a[tag=!pvp_pbot] run effect give @s minecraft:instant_health 1 1 true
