execute store result score @s pvp.hpn run data get entity @s Health 10
execute if score @s pvp.hpp > @s pvp.hpn run function pvp:dummy/hit
execute if score @s pvp.ct matches 1.. run scoreboard players remove @s pvp.ct 1
execute if score @s pvp.hpn matches ..9000 run function pvp:dummy/refill
scoreboard players operation @s pvp.hpp = @s pvp.hpn
