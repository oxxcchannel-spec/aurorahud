execute store result score #cnt pvp.sys if entity @e[tag=pvp_wave]
execute if score #cnt pvp.sys matches 0 run scoreboard players add #wt pvp.sys 1
execute if score #cnt pvp.sys matches 0 if score #wt pvp.sys matches 60 as @a run title @s actionbar {text:"Следующая волна через 2…",color:"aqua",italic:0b}
execute if score #cnt pvp.sys matches 0 if score #wt pvp.sys matches 100.. run function pvp:wave/next
