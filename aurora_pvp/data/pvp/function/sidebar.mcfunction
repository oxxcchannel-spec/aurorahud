scoreboard players set #sb pvp.sys 0
execute as @a[tag=!pvp_pbot,limit=1] run scoreboard players operation kills pvp.side = @s pvp.kills
execute as @a[tag=!pvp_pbot,limit=1] run scoreboard players operation kills pvp.side += @s pvp.pk
execute as @a[tag=!pvp_pbot,limit=1] run scoreboard players operation deaths pvp.side = @s pvp.deaths
scoreboard players operation wave pvp.side = #wave pvp.sys
scoreboard players operation best pvp.side = #best pvp.sys
scoreboard players operation combo pvp.side = #bestc pvp.sys
execute as @a[tag=!pvp_pbot,limit=1] run scoreboard players operation hp pvp.side = @s pvp.dealt
scoreboard players operation hp pvp.side /= #10 pvp.sys
