execute store result score #t pvp.sys run time query daytime
execute if score #t pvp.sys matches 12000.. run time set 6000
execute if score #t pvp.sys matches ..11999 run time set 18000
