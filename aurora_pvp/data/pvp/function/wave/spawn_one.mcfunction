execute if score #wave pvp.sys matches ..2 if score #r pvp.sys matches ..8 run function pvp:bot/make_easy
execute if score #wave pvp.sys matches ..2 if score #r pvp.sys matches 9.. run function pvp:bot/make_archer
execute if score #wave pvp.sys matches 3..4 if score #r pvp.sys matches ..6 run function pvp:bot/make_medium
execute if score #wave pvp.sys matches 3..4 if score #r pvp.sys matches 7..8 run function pvp:bot/make_archer
execute if score #wave pvp.sys matches 3..4 if score #r pvp.sys matches 9.. run function pvp:bot/make_xbow
execute if score #wave pvp.sys matches 5..6 if score #r pvp.sys matches ..5 run function pvp:bot/make_hard
execute if score #wave pvp.sys matches 5..6 if score #r pvp.sys matches 6..7 run function pvp:bot/make_axe
execute if score #wave pvp.sys matches 5..6 if score #r pvp.sys matches 8.. run function pvp:bot/make_archer
execute if score #wave pvp.sys matches 7.. if score #r pvp.sys matches ..4 run function pvp:bot/make_hard
execute if score #wave pvp.sys matches 7.. if score #r pvp.sys matches 5..6 run function pvp:bot/make_totem
execute if score #wave pvp.sys matches 7.. if score #r pvp.sys matches 7..8 run function pvp:bot/make_axe
execute if score #wave pvp.sys matches 7.. if score #r pvp.sys matches 9.. run function pvp:bot/make_xbow
tag @e[tag=pvp_bot,tag=!pvp_wave,distance=..1] add pvp_spread
tag @e[tag=pvp_bot,tag=!pvp_wave,distance=..1] add pvp_wave
