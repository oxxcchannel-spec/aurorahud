scoreboard objectives add pvp trigger
scoreboard objectives add pvp.sys dummy
scoreboard objectives add pvp.menu minecraft.used:minecraft.warped_fungus_on_a_stick
scoreboard objectives add pvp.kills minecraft.custom:minecraft.mob_kills
scoreboard objectives add pvp.died deathCount
scoreboard objectives add pvp.deaths deathCount
scoreboard objectives add pvp.dealt minecraft.custom:minecraft.damage_dealt
scoreboard objectives add pvp.hpn dummy
scoreboard objectives add pvp.hpp dummy
scoreboard objectives add pvp.dmg dummy
scoreboard objectives add pvp.dw dummy
scoreboard objectives add pvp.df dummy
scoreboard objectives add pvp.ct dummy
scoreboard objectives add pvp.combo dummy
scoreboard objectives add pvp.lives dummy
scoreboard objectives add pvp.side dummy {text:"⚔ PvP тренировка",color:"light_purple",bold:true}
scoreboard objectives setdisplay sidebar pvp.side
scoreboard players set #10 pvp.sys 10
execute unless score #ver pvp.sys matches 4.. run scoreboard players set #building pvp.sys 0
execute unless score #ver pvp.sys matches 4.. run scoreboard players set #built pvp.sys 0
scoreboard players set #ver pvp.sys 4
scoreboard objectives add pvp.pk minecraft.custom:minecraft.player_kills
execute unless data storage pvp:s kit run data modify storage pvp:s kit set value "sword"
data modify storage pvp:s e set value ""
data modify storage pvp:w e set value ""
execute unless score #best pvp.sys matches 0.. run scoreboard players set #best pvp.sys 0
execute unless score #bestc pvp.sys matches 0.. run scoreboard players set #bestc pvp.sys 0
execute unless score #waves_on pvp.sys matches 0.. run scoreboard players set #waves_on pvp.sys 0
scoreboard players display name kills pvp.side {text:"⚔ Убито ботов",color:"gold"}
scoreboard players display name deaths pvp.side {text:"☠ Смертей",color:"red"}
scoreboard players display name wave pvp.side {text:"🌊 Волна",color:"aqua"}
scoreboard players display name best pvp.side {text:"🏆 Рекорд волн",color:"yellow"}
scoreboard players display name combo pvp.side {text:"✦ Лучшее комбо",color:"light_purple"}
scoreboard players display name hp pvp.side {text:"❤ Урона нанесено",color:"red"}
