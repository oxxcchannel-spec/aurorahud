function pvp:util/clear_quiet
execute unless entity @s[x=-20,y=95,z=40,dx=40,dy=40,dz=40] run function pvp:tp/arena
execute positioned -4 101 72 run function pvp:bot/make_medium
execute positioned 0 101 74 run function pvp:bot/make_medium
execute positioned 4 101 72 run function pvp:bot/make_medium
execute positioned 0 101 78 run function pvp:bot/make_archer
title @s actionbar {text:"Толпа идёт!",color:"gold",bold:true}
