fill -20 99 40 20 99 80 minecraft:deepslate_tiles
fill -20 100 40 20 100 80 minecraft:smooth_stone
fill -20 101 40 20 113 80 minecraft:air
fill -20 114 40 20 126 80 minecraft:air
fill -21 99 39 21 100 39 minecraft:deepslate_tiles
fill -21 99 81 21 100 81 minecraft:deepslate_tiles
fill -21 99 39 -21 100 81 minecraft:deepslate_tiles
fill 21 99 39 21 100 81 minecraft:deepslate_tiles
fill -21 101 39 21 103 39 minecraft:purple_stained_glass
fill -21 101 81 21 103 81 minecraft:purple_stained_glass
fill -21 101 39 -21 103 81 minecraft:purple_stained_glass
fill 21 101 39 21 103 81 minecraft:purple_stained_glass
fill -21 104 39 21 130 39 minecraft:barrier
fill -21 104 81 21 130 81 minecraft:barrier
fill -21 104 39 -21 130 81 minecraft:barrier
fill 21 104 39 21 130 81 minecraft:barrier
setblock -18 100 42 minecraft:sea_lantern
setblock -18 100 48 minecraft:sea_lantern
setblock -18 100 54 minecraft:sea_lantern
setblock -18 100 60 minecraft:sea_lantern
setblock -18 100 66 minecraft:sea_lantern
setblock -18 100 72 minecraft:sea_lantern
setblock -18 100 78 minecraft:sea_lantern
setblock -12 100 42 minecraft:sea_lantern
setblock -12 100 48 minecraft:sea_lantern
setblock -12 100 54 minecraft:sea_lantern
setblock -12 100 60 minecraft:sea_lantern
setblock -12 100 66 minecraft:sea_lantern
setblock -12 100 72 minecraft:sea_lantern
setblock -12 100 78 minecraft:sea_lantern
setblock -6 100 42 minecraft:sea_lantern
setblock -6 100 48 minecraft:sea_lantern
setblock -6 100 54 minecraft:sea_lantern
setblock -6 100 60 minecraft:sea_lantern
setblock -6 100 66 minecraft:sea_lantern
setblock -6 100 72 minecraft:sea_lantern
setblock -6 100 78 minecraft:sea_lantern
setblock 0 100 42 minecraft:sea_lantern
setblock 0 100 48 minecraft:sea_lantern
setblock 0 100 54 minecraft:sea_lantern
setblock 0 100 60 minecraft:sea_lantern
setblock 0 100 66 minecraft:sea_lantern
setblock 0 100 72 minecraft:sea_lantern
setblock 0 100 78 minecraft:sea_lantern
setblock 6 100 42 minecraft:sea_lantern
setblock 6 100 48 minecraft:sea_lantern
setblock 6 100 54 minecraft:sea_lantern
setblock 6 100 60 minecraft:sea_lantern
setblock 6 100 66 minecraft:sea_lantern
setblock 6 100 72 minecraft:sea_lantern
setblock 6 100 78 minecraft:sea_lantern
setblock 12 100 42 minecraft:sea_lantern
setblock 12 100 48 minecraft:sea_lantern
setblock 12 100 54 minecraft:sea_lantern
setblock 12 100 60 minecraft:sea_lantern
setblock 12 100 66 minecraft:sea_lantern
setblock 12 100 72 minecraft:sea_lantern
setblock 12 100 78 minecraft:sea_lantern
setblock 18 100 42 minecraft:sea_lantern
setblock 18 100 48 minecraft:sea_lantern
setblock 18 100 54 minecraft:sea_lantern
setblock 18 100 60 minecraft:sea_lantern
setblock 18 100 66 minecraft:sea_lantern
setblock 18 100 72 minecraft:sea_lantern
setblock 18 100 78 minecraft:sea_lantern
fill -2 100 58 2 100 62 minecraft:purpur_block
fill -20 100 60 20 100 60 minecraft:polished_andesite
setblock 0 100 60 minecraft:amethyst_block
setblock -9 99 42 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/lobby",auto:0b,TrackOutput:0b}
setblock -9 101 42 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -9 101 41 minecraft:dark_oak_sign[rotation=0]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"◀ Лобби",color:"gray",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 138"}},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -6 99 42 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/reset_arena",auto:0b,TrackOutput:0b}
setblock -6 101 42 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -6 101 41 minecraft:dark_oak_sign[rotation=0]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"↺ Сброс",color:"yellow",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 139"}},{text:"Убрать блоки",color:"white",italic:0b},{text:"и лаву",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -3 99 42 minecraft:command_block{Command:"execute as @p at @s run function pvp:pbot/hard",auto:0b,TrackOutput:0b}
setblock -3 101 42 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -3 101 41 minecraft:dark_oak_sign[rotation=0]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Сложный",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 116"}},{text:"твоим набором",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 0 99 42 minecraft:command_block{Command:"execute as @p at @s run function pvp:pbot/master",auto:0b,TrackOutput:0b}
setblock 0 101 42 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 0 101 41 minecraft:dark_oak_sign[rotation=0]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Мастер",color:"dark_red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 117"}},{text:"твоим набором",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 3 99 42 minecraft:command_block{Command:"execute as @p at @s run function pvp:wave/start",auto:0b,TrackOutput:0b}
setblock 3 101 42 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 3 101 41 minecraft:dark_oak_sign[rotation=0]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🌊 Волны",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 120"}},{text:"Старт",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 6 99 42 minecraft:command_block{Command:"execute as @p at @s run function pvp:wave/stop",auto:0b,TrackOutput:0b}
setblock 6 101 42 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 6 101 41 minecraft:dark_oak_sign[rotation=0]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"■ Стоп",color:"gray",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 121"}},{text:"волн",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 9 99 42 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/heal",auto:0b,TrackOutput:0b}
setblock 9 101 42 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock 9 101 41 minecraft:dark_oak_sign[rotation=0]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"❤ Лечение",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 129"}},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
