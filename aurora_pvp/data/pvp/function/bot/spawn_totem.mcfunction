execute unless entity @s[x=-20,y=95,z=40,dx=40,dy=40,dz=40] run function pvp:tp/arena
execute positioned 0 101 72 run function pvp:bot/make_totem
title @s actionbar {text:"Бот: Тотемщик — в бой!",color:"light_purple",italic:0b,bold:1b}
