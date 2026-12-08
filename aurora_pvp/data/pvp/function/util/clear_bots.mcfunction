kill @e[tag=pvp_bot]
kill @e[tag=pvp_dummy]
kill @e[tag=pvp_ctarget]
kill @e[tag=pvp_horse]
function pvp:pbot/clear with storage pvp:s
scoreboard players set #waves_on pvp.sys 0
title @s actionbar {text:"Все боты убраны",color:"red"}
