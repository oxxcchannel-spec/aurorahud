fill -75 99 -15 -45 99 15 minecraft:deepslate_tiles
fill -75 100 -15 -45 100 15 minecraft:obsidian
fill -75 101 -15 -45 113 15 minecraft:air
fill -75 114 -15 -45 126 15 minecraft:air
fill -76 99 -16 -44 100 -16 minecraft:deepslate_tiles
fill -76 99 16 -44 100 16 minecraft:deepslate_tiles
fill -76 99 -16 -76 100 16 minecraft:deepslate_tiles
fill -44 99 -16 -44 100 16 minecraft:deepslate_tiles
fill -76 101 -16 -44 103 -16 minecraft:purple_stained_glass
fill -76 101 16 -44 103 16 minecraft:purple_stained_glass
fill -76 101 -16 -76 103 16 minecraft:purple_stained_glass
fill -44 101 -16 -44 103 16 minecraft:purple_stained_glass
fill -76 104 -16 -44 130 -16 minecraft:barrier
fill -76 104 16 -44 130 16 minecraft:barrier
fill -76 104 -16 -76 130 16 minecraft:barrier
fill -44 104 -16 -44 130 16 minecraft:barrier
fill -75 99 -15 -45 99 15 minecraft:bedrock
setblock -68 99 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/lobby",auto:0b,TrackOutput:0b}
setblock -68 101 13 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -68 101 14 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"◀ Лобби",color:"gray",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 138"}},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -65 99 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/reset_crystal",auto:0b,TrackOutput:0b}
setblock -65 101 13 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -65 101 14 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"↺ Сброс",color:"yellow",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 145"}},{text:"арены",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -62 99 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:dummy/spawn_crystal",auto:0b,TrackOutput:0b}
setblock -62 101 13 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -62 101 14 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Цель",color:"light_purple",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 146"}},{text:"Незерит, тотемы",color:"white",italic:0b},{text:"стоит на месте",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -59 99 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:pbot/crystal_hard",auto:0b,TrackOutput:0b}
setblock -59 101 13 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -59 101 14 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот",color:"light_purple",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 147"}},{text:"Сложный,",color:"white",italic:0b},{text:"тотемы",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -56 99 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/crystal",auto:0b,TrackOutput:0b}
setblock -56 101 13 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -56 101 14 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Набор",color:"light_purple",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 109"}},{text:"Кристаллы",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -53 99 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/heal",auto:0b,TrackOutput:0b}
setblock -53 101 13 minecraft:polished_blackstone_button[face=floor,facing=north]
setblock -53 101 14 minecraft:dark_oak_sign[rotation=8]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"❤ Лечение",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 129"}},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
