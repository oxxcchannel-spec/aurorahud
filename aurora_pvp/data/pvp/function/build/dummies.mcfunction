fill 48 99 -12 72 99 12 minecraft:deepslate_tiles
fill 48 100 -12 72 100 12 minecraft:polished_andesite
fill 48 101 -12 72 113 12 minecraft:air
fill 48 114 -12 72 126 12 minecraft:air
fill 47 99 -13 73 100 -13 minecraft:deepslate_tiles
fill 47 99 13 73 100 13 minecraft:deepslate_tiles
fill 47 99 -13 47 100 13 minecraft:deepslate_tiles
fill 73 99 -13 73 100 13 minecraft:deepslate_tiles
fill 47 101 -13 73 103 -13 minecraft:purple_stained_glass
fill 47 101 13 73 103 13 minecraft:purple_stained_glass
fill 47 101 -13 47 103 13 minecraft:purple_stained_glass
fill 73 101 -13 73 103 13 minecraft:purple_stained_glass
fill 47 104 -13 73 130 -13 minecraft:barrier
fill 47 104 13 73 130 13 minecraft:barrier
fill 47 104 -13 47 130 13 minecraft:barrier
fill 73 104 -13 73 130 13 minecraft:barrier
setblock 50 100 -6 minecraft:red_concrete
setblock 55 100 -6 minecraft:red_concrete
setblock 60 100 -6 minecraft:red_concrete
setblock 65 100 -6 minecraft:red_concrete
setblock 70 100 -6 minecraft:red_concrete
setblock 50 100 0 minecraft:sea_lantern
setblock 56 100 0 minecraft:sea_lantern
setblock 62 100 0 minecraft:sea_lantern
setblock 68 100 0 minecraft:sea_lantern
setblock 53 99 10 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/lobby",auto:0b,TrackOutput:0b}
setblock 53 101 10 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 53 101 11 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"◀ Лобби",color:"gray",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 139"}},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 56 99 10 minecraft:command_block{Command:"execute as @p at @s run function pvp:dummy/spawn_row",auto:0b,TrackOutput:0b}
setblock 56 101 10 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 56 101 11 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Манекены",color:"gold",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 141"}},{text:"5 штук",color:"white",italic:0b},{text:"без брони",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 59 99 10 minecraft:command_block{Command:"execute as @p at @s run function pvp:dummy/spawn_armored",auto:0b,TrackOutput:0b}
setblock 59 101 10 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 59 101 11 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"В броне",color:"gold",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 142"}},{text:"Незерит",color:"white",italic:0b},{text:"Защита IV",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 62 99 10 minecraft:command_block{Command:"execute as @p at @s run function pvp:dummy/spawn_moving",auto:0b,TrackOutput:0b}
setblock 62 101 10 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 62 101 11 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бегающий",color:"gold",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 143"}},{text:"Ходит",color:"white",italic:0b},{text:"сам по себе",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 65 99 10 minecraft:command_block{Command:"execute as @p at @s run function pvp:dummy/clear",auto:0b,TrackOutput:0b}
setblock 65 101 10 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 65 101 11 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"✖ Убрать",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 144"}},{text:"манекены",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 68 99 10 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/reset_combo",auto:0b,TrackOutput:0b}
setblock 68 101 10 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 68 101 11 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"⟲ Рекорд",color:"gray",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 145"}},{text:"комбо",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
