fill 45 99 45 75 99 75 minecraft:deepslate_tiles
fill 45 100 45 75 100 75 minecraft:polished_tuff
fill 45 101 45 75 113 75 minecraft:air
fill 45 114 45 75 126 75 minecraft:air
fill 44 99 44 76 100 44 minecraft:deepslate_tiles
fill 44 99 76 76 100 76 minecraft:deepslate_tiles
fill 44 99 44 44 100 76 minecraft:deepslate_tiles
fill 76 99 44 76 100 76 minecraft:deepslate_tiles
fill 44 101 44 76 103 44 minecraft:purple_stained_glass
fill 44 101 76 76 103 76 minecraft:purple_stained_glass
fill 44 101 44 44 103 76 minecraft:purple_stained_glass
fill 76 101 44 76 103 76 minecraft:purple_stained_glass
fill 44 104 44 76 130 44 minecraft:barrier
fill 44 104 76 76 130 76 minecraft:barrier
fill 44 104 44 44 130 76 minecraft:barrier
fill 76 104 44 76 130 76 minecraft:barrier
fill 51 101 51 53 115 53 minecraft:stone_bricks
fill 52 101 54 52 115 54 minecraft:ladder[facing=south]
fill 50 116 50 54 116 54 minecraft:smooth_stone
fill 67 101 51 69 115 53 minecraft:stone_bricks
fill 68 101 54 68 115 54 minecraft:ladder[facing=south]
fill 66 116 50 70 116 54 minecraft:smooth_stone
fill 58 101 50 62 108 54 minecraft:stone_bricks
fill 60 101 55 60 108 55 minecraft:ladder[facing=south]
setblock 52 99 72 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/lobby",auto:0b,TrackOutput:0b}
setblock 52 101 72 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 52 101 73 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"◀ Лобби",color:"gray",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 139"}},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 55 99 72 minecraft:command_block{Command:"execute as @p at @s run function pvp:dummy/spawn_mace",auto:0b,TrackOutput:0b}
setblock 55 101 72 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 55 101 73 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Манекены",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 152"}},{text:"3 штуки",color:"white",italic:0b},{text:"под башнями",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 58 99 72 minecraft:command_block{Command:"execute as @p at @s run function pvp:pbot/mace_hard",auto:0b,TrackOutput:0b}
setblock 58 101 72 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 58 101 73 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот с булавой",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 153"}},{text:"Сложный",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 61 99 72 minecraft:command_block{Command:"execute as @p at @s run function pvp:dummy/clear",auto:0b,TrackOutput:0b}
setblock 61 101 72 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 61 101 73 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"✖ Убрать",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 144"}},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 64 99 72 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/mace",auto:0b,TrackOutput:0b}
setblock 64 101 72 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 64 101 73 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Набор",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 106"}},{text:"Булава",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 67 99 72 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/heal",auto:0b,TrackOutput:0b}
setblock 67 101 72 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 67 101 73 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"❤ Лечение",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 127"}},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
