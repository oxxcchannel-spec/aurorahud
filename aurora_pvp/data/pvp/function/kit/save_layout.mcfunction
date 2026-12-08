execute store success score #ok pvp.sys run function pvp:kit/save_do with storage pvp:s
execute unless score #ok pvp.sys matches 1 run tellraw @s {text:"Раскладка работает с модом Aurora",color:"gray",italic:0b}
playsound minecraft:block.note_block.pling master @s ~ ~ ~ 1 1.6
