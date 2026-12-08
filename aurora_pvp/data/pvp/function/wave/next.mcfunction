scoreboard players set #wt pvp.sys 0
scoreboard players add #wave pvp.sys 1
execute if score #wave pvp.sys > #best pvp.sys run scoreboard players operation #best pvp.sys = #wave pvp.sys
scoreboard players operation #n pvp.sys = #wave pvp.sys
execute if score #n pvp.sys matches 7.. run scoreboard players set #n pvp.sys 6
scoreboard players add #n pvp.sys 1
function pvp:wave/spawn_loop
spreadplayers 0 68 2 10 under 103 false @e[tag=pvp_spread]
tag @e[tag=pvp_spread] remove pvp_spread
execute as @a run title @s title [{text:"Волна ",color:"aqua",italic:0b,bold:1b},{score:{name:"#wave",objective:"pvp.sys"},color:"gold",bold:true}]
execute as @a run title @s subtitle {text:"",color:"gray",italic:0b}
execute as @a at @s run playsound minecraft:event.raid.horn master @s ~ ~ ~ 0.7 1.2
execute as @a run effect give @s minecraft:instant_health 1 1 true
