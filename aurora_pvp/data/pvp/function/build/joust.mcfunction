fill -80 99 40 -40 99 80 minecraft:deepslate_tiles
fill -80 100 40 -40 100 80 minecraft:coarse_dirt
fill -80 101 40 -40 113 80 minecraft:air
fill -80 114 40 -40 126 80 minecraft:air
fill -81 99 39 -39 100 39 minecraft:deepslate_tiles
fill -81 99 81 -39 100 81 minecraft:deepslate_tiles
fill -81 99 39 -81 100 81 minecraft:deepslate_tiles
fill -39 99 39 -39 100 81 minecraft:deepslate_tiles
fill -81 101 39 -39 103 39 minecraft:purple_stained_glass
fill -81 101 81 -39 103 81 minecraft:purple_stained_glass
fill -81 101 39 -81 103 81 minecraft:purple_stained_glass
fill -39 101 39 -39 103 81 minecraft:purple_stained_glass
fill -81 104 39 -39 130 39 minecraft:barrier
fill -81 104 81 -39 130 81 minecraft:barrier
fill -81 104 39 -81 130 81 minecraft:barrier
fill -39 104 39 -39 130 81 minecraft:barrier
fill -80 100 60 -40 100 60 minecraft:dirt_path
setblock -78 101 59 minecraft:oak_fence
setblock -78 101 61 minecraft:oak_fence
setblock -72 101 59 minecraft:oak_fence
setblock -72 101 61 minecraft:oak_fence
setblock -66 101 59 minecraft:oak_fence
setblock -66 101 61 minecraft:oak_fence
setblock -60 101 59 minecraft:oak_fence
setblock -60 101 61 minecraft:oak_fence
setblock -54 101 59 minecraft:oak_fence
setblock -54 101 61 minecraft:oak_fence
setblock -48 101 59 minecraft:oak_fence
setblock -48 101 61 minecraft:oak_fence
setblock -42 101 59 minecraft:oak_fence
setblock -42 101 61 minecraft:oak_fence
setblock -68 99 76 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/lobby",auto:0b,TrackOutput:0b}
setblock -68 101 76 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -68 101 77 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"◀ Лобби",color:"gray",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 138"}},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -65 99 76 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/horse",auto:0b,TrackOutput:0b}
setblock -65 101 76 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -65 101 77 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🐎 Конь",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 136"}},{text:"В броне",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -62 99 76 minecraft:command_block{Command:"execute as @p at @s run function pvp:bot/spawn_rider",auto:0b,TrackOutput:0b}
setblock -62 101 76 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -62 101 77 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Всадник",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 153"}},{text:"Бот на",color:"white",italic:0b},{text:"коне-зомби",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -59 99 76 minecraft:command_block{Command:"execute as @p at @s run function pvp:dummy/spawn_joust",auto:0b,TrackOutput:0b}
setblock -59 101 76 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -59 101 77 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Манекены",color:"gold",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 154"}},{text:"у дорожки",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -56 99 76 minecraft:command_block{Command:"execute as @p at @s run function pvp:dummy/clear",auto:0b,TrackOutput:0b}
setblock -56 101 76 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -56 101 77 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"✖ Убрать",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 143"}},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -53 99 76 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/spear",auto:0b,TrackOutput:0b}
setblock -53 101 76 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -53 101 77 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Набор",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 112"}},{text:"Копьё",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
