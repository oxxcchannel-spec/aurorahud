scoreboard players remove #n pvp.sys 1
execute store result score #r pvp.sys run random value 1..10
execute positioned 0 101 72 run function pvp:wave/spawn_one
execute if score #n pvp.sys matches 2.. run function pvp:wave/spawn_loop
