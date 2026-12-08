execute unless entity @s[x=-20,y=95,z=40,dx=40,dy=40,dz=40] run function pvp:tp/arena
execute positioned 0 101 72 run function pvp:bot/make_axe
title @s actionbar {text:"Бот: Палач — в бой!",color:"dark_red",italic:0b,bold:1b}
