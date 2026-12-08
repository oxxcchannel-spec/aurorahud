fill -8 99 -95 8 99 -45 minecraft:deepslate_tiles
fill -8 100 -95 8 100 -45 minecraft:mossy_stone_bricks
fill -8 101 -95 8 113 -45 minecraft:air
fill -8 114 -95 8 126 -45 minecraft:air
fill -9 99 -96 9 100 -96 minecraft:deepslate_tiles
fill -9 99 -44 9 100 -44 minecraft:deepslate_tiles
fill -9 99 -96 -9 100 -44 minecraft:deepslate_tiles
fill 9 99 -96 9 100 -44 minecraft:deepslate_tiles
fill -9 101 -96 9 103 -96 minecraft:purple_stained_glass
fill -9 101 -44 9 103 -44 minecraft:purple_stained_glass
fill -9 101 -96 -9 103 -44 minecraft:purple_stained_glass
fill 9 101 -96 9 103 -44 minecraft:purple_stained_glass
fill -9 104 -96 9 130 -96 minecraft:barrier
fill -9 104 -44 9 130 -44 minecraft:barrier
fill -9 104 -96 -9 130 -44 minecraft:barrier
fill 9 104 -96 9 130 -44 minecraft:barrier
fill -8 100 -60 8 100 -60 minecraft:polished_andesite
fill -8 100 -75 8 100 -75 minecraft:polished_andesite
fill -8 100 -90 8 100 -90 minecraft:polished_andesite
fill -6 101 -94 -6 104 -94 minecraft:target
fill -3 101 -94 -3 104 -94 minecraft:target
fill 0 101 -94 0 104 -94 minecraft:target
fill 3 101 -94 3 104 -94 minecraft:target
fill 6 101 -94 6 104 -94 minecraft:target
setblock -5 101 -62 minecraft:target
setblock 0 101 -77 minecraft:target
setblock 5 101 -92 minecraft:target
setblock 4 101 -62 minecraft:target
setblock -4 101 -77 minecraft:target
setblock -7 99 -47 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/lobby",auto:0b,TrackOutput:0b}
setblock -7 101 -47 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -7 101 -46 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"◀ Лобби",color:"gray",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 139"}},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -4 99 -47 minecraft:command_block{Command:"execute as @p at @s run function pvp:dummy/spawn_targets",auto:0b,TrackOutput:0b}
setblock -4 101 -47 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -4 101 -46 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Мишени",color:"green",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 149"}},{text:"15, 30, 45",color:"white",italic:0b},{text:"блоков",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -1 99 -47 minecraft:command_block{Command:"execute as @p at @s run function pvp:dummy/spawn_moving_targets",auto:0b,TrackOutput:0b}
setblock -1 101 -47 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -1 101 -46 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бегающие",color:"green",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 150"}},{text:"мишени",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 2 99 -47 minecraft:command_block{Command:"execute as @p at @s run function pvp:pbot/bow_duel",auto:0b,TrackOutput:0b}
setblock 2 101 -47 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 2 101 -46 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Дуэль",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 151"}},{text:"с ботом-",color:"white",italic:0b},{text:"лучником",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 5 99 -47 minecraft:command_block{Command:"execute as @p at @s run function pvp:dummy/clear",auto:0b,TrackOutput:0b}
setblock 5 101 -47 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 5 101 -46 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"✖ Убрать",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 144"}},{text:"мишени",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 8 99 -47 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/bow",auto:0b,TrackOutput:0b}
setblock 8 101 -47 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 8 101 -46 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Набор",color:"green",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 109"}},{text:"Лук",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
