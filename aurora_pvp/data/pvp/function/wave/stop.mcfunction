scoreboard players set #waves_on pvp.sys 0
kill @e[tag=pvp_wave]
tellraw @a [{text:"🌊 Волны остановлены. Дошёл до волны ",color:"aqua",italic:0b},{score:{name:"#wave",objective:"pvp.sys"},color:"gold",bold:true}]
