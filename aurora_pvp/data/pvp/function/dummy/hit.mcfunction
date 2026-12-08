scoreboard players operation @s pvp.dmg = @s pvp.hpp
scoreboard players operation @s pvp.dmg -= @s pvp.hpn
execute if score @s pvp.ct matches 1.. run scoreboard players add @s pvp.combo 1
execute unless score @s pvp.ct matches 1.. run scoreboard players set @s pvp.combo 1
scoreboard players set @s pvp.ct 30
scoreboard players operation @s pvp.dw = @s pvp.dmg
scoreboard players operation @s pvp.dw /= #10 pvp.sys
scoreboard players operation @s pvp.df = @s pvp.dmg
scoreboard players operation @s pvp.df %= #10 pvp.sys
execute if score @s pvp.combo > #bestc pvp.sys run scoreboard players operation #bestc pvp.sys = @s pvp.combo
title @a[distance=..24] actionbar [{text:"Урон ",color:"gray",italic:0b},{score:{name:"@s",objective:"pvp.dw"},color:"red",bold:true},{text:".",color:"red",bold:true},{score:{name:"@s",objective:"pvp.df"},color:"red",bold:true},{text:" HP   ·   Комбо ",color:"gray",italic:0b},{score:{name:"@s",objective:"pvp.combo"},color:"gold",bold:true},{text:"   ·   Рекорд ",color:"gray",italic:0b},{score:{name:"#bestc",objective:"pvp.sys"},color:"yellow"}]
