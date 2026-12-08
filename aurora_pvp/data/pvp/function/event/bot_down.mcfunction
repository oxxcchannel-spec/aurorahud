playsound minecraft:entity.player.levelup master @s ~ ~ ~ 0.8 1.4
execute if entity @e[tag=pvp_pbot] run title @s actionbar {text:"✔ Бот повержен",color:"green",italic:0b,bold:1b}
execute unless entity @e[tag=pvp_pbot] unless score #waves_on pvp.sys matches 1 run title @s title {text:"Победа!",color:"gold",italic:0b,bold:1b}
execute unless entity @e[tag=pvp_pbot] unless score #waves_on pvp.sys matches 1 run title @s subtitle {text:"Возьми другой набор или бота посложнее",color:"gray",italic:0b}
