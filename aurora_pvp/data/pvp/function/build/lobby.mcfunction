fill -12 99 -12 12 99 12 minecraft:deepslate_tiles
fill -12 100 -12 12 100 12 minecraft:polished_deepslate
fill -11 100 -11 11 100 11 minecraft:polished_blackstone_bricks
fill -3 100 -3 3 100 3 minecraft:purpur_block
fill -1 100 -1 1 100 1 minecraft:amethyst_block
fill -12 101 -12 12 130 12 minecraft:air
fill -12 101 -12 12 106 -12 minecraft:deepslate_tiles
fill -12 101 12 12 106 12 minecraft:deepslate_tiles
fill -12 101 -12 -12 106 12 minecraft:deepslate_tiles
fill 12 101 -12 12 106 12 minecraft:deepslate_tiles
fill -12 107 -12 12 107 -12 minecraft:purpur_block
fill -12 107 12 12 107 12 minecraft:purpur_block
fill -12 107 -12 -12 107 12 minecraft:purpur_block
fill 12 107 -12 12 107 12 minecraft:purpur_block
fill -12 108 -12 12 112 -12 minecraft:barrier
fill -12 108 12 12 112 12 minecraft:barrier
fill -12 108 -12 -12 112 12 minecraft:barrier
fill 12 108 -12 12 112 12 minecraft:barrier
setblock -9 100 -9 minecraft:sea_lantern
setblock -9 100 -3 minecraft:sea_lantern
setblock -9 100 3 minecraft:sea_lantern
setblock -9 100 9 minecraft:sea_lantern
setblock -3 100 -9 minecraft:sea_lantern
setblock -3 100 -3 minecraft:sea_lantern
setblock -3 100 3 minecraft:sea_lantern
setblock -3 100 9 minecraft:sea_lantern
setblock 3 100 -9 minecraft:sea_lantern
setblock 3 100 -3 minecraft:sea_lantern
setblock 3 100 3 minecraft:sea_lantern
setblock 3 100 9 minecraft:sea_lantern
setblock 9 100 -9 minecraft:sea_lantern
setblock 9 100 -3 minecraft:sea_lantern
setblock 9 100 3 minecraft:sea_lantern
setblock 9 100 9 minecraft:sea_lantern
fill -12 101 -12 -12 107 -12 minecraft:purpur_pillar
setblock -12 108 -12 minecraft:end_rod
fill -12 101 12 -12 107 12 minecraft:purpur_pillar
setblock -12 108 12 minecraft:end_rod
fill 12 101 -12 12 107 -12 minecraft:purpur_pillar
setblock 12 108 -12 minecraft:end_rod
fill 12 101 12 12 107 12 minecraft:purpur_pillar
setblock 12 108 12 minecraft:end_rod
setblock -10 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/sword",auto:0b,TrackOutput:0b}
setblock -10 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock -10 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"⚔ Меч",color:"gold",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 100"}},{text:"Алмаз, Защита IV",color:"white",italic:0b},{text:"меч Острота V",color:"white",italic:0b},{text:"классика",color:"white",italic:0b}]}}
setblock -8 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/axe",auto:0b,TrackOutput:0b}
setblock -8 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock -8 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🪓 Топор",color:"gold",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 101"}},{text:"Алмаз, топор",color:"white",italic:0b},{text:"щит, арбалет",color:"white",italic:0b},{text:"лук, 5 стрел",color:"white",italic:0b}]}}
setblock -6 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/smp",auto:0b,TrackOutput:0b}
setblock -6 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock -6 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🛡 SMP",color:"gold",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 102"}},{text:"Незерит, щит",color:"white",italic:0b},{text:"топор, 2 меча",color:"white",italic:0b},{text:"2 стака яблок",color:"white",italic:0b}]}}
setblock -4 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/nethpot",auto:0b,TrackOutput:0b}
setblock -4 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock -4 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🧪 NethPot",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 103"}},{text:"Незерит, зелья",color:"white",italic:0b},{text:"тотемы, яблоки",color:"white",italic:0b},{text:"бутыльки опыта",color:"white",italic:0b}]}}
setblock -2 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/diapot",auto:0b,TrackOutput:0b}
setblock -2 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock -2 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"💧 DiaPot",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 104"}},{text:"Алмаз, лечение",color:"white",italic:0b},{text:"скорость, реген",color:"white",italic:0b},{text:"лук Сила V",color:"white",italic:0b}]}}
setblock 0 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/uhc",auto:0b,TrackOutput:0b}
setblock 0 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock 0 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🧱 UHC",color:"yellow",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 105"}},{text:"Вёдра, блоки",color:"white",italic:0b},{text:"паутина, лук",color:"white",italic:0b},{text:"алмаз",color:"white",italic:0b}]}}
setblock 2 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/mace",auto:0b,TrackOutput:0b}
setblock 2 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock 2 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🔨 Булава",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 106"}},{text:"Булава, заряды",color:"white",italic:0b},{text:"ветра, тотемы",color:"white",italic:0b},{text:"щит",color:"white",italic:0b}]}}
setblock 4 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/crystal",auto:0b,TrackOutput:0b}
setblock 4 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock 4 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"💎 Кристаллы",color:"light_purple",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 107"}},{text:"Кристаллы, якоря",color:"white",italic:0b},{text:"обсидиан",color:"white",italic:0b},{text:"тотемы",color:"white",italic:0b}]}}
setblock 6 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/cart",auto:0b,TrackOutput:0b}
setblock 6 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock 6 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🚂 Вагонетки",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 108"}},{text:"ТНТ-вагонетки",color:"white",italic:0b},{text:"рельсы, лук",color:"white",italic:0b},{text:"с Огнём",color:"white",italic:0b}]}}
setblock 8 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/bow",auto:0b,TrackOutput:0b}
setblock 8 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock 8 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🏹 Лук",color:"green",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 109"}},{text:"Лук Сила V",color:"white",italic:0b},{text:"арбалет, щит",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 10 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/spear",auto:0b,TrackOutput:0b}
setblock 10 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock 10 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🔱 Копьё",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 110"}},{text:"Незерит. копьё",color:"white",italic:0b},{text:"Рывок III",color:"white",italic:0b},{text:"+ конь",color:"white",italic:0b}]}}
setblock 13 102 -9 minecraft:command_block{Command:"execute as @p at @s run function pvp:pbot/easy",auto:0b,TrackOutput:0b}
setblock 11 102 -9 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 -9 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Лёгкий",color:"green",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 111"}},{text:"Игрок-бот",color:"white",italic:0b},{text:"твоим набором",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 -7 minecraft:command_block{Command:"execute as @p at @s run function pvp:pbot/normal",auto:0b,TrackOutput:0b}
setblock 11 102 -7 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 -7 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Средний",color:"yellow",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 112"}},{text:"Стрейф, щит,",color:"white",italic:0b},{text:"яблоки",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 -5 minecraft:command_block{Command:"execute as @p at @s run function pvp:pbot/hard",auto:0b,TrackOutput:0b}
setblock 11 102 -5 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 -5 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Сложный",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 113"}},{text:"Криты, w-tap,",color:"white",italic:0b},{text:"топор на щит",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 -3 minecraft:command_block{Command:"execute as @p at @s run function pvp:pbot/master",auto:0b,TrackOutput:0b}
setblock 11 102 -3 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 -3 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Мастер",color:"dark_red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 114"}},{text:"Почти без",color:"white",italic:0b},{text:"ошибок",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 -1 minecraft:command_block{Command:"execute as @p at @s run function pvp:pbot/two",auto:0b,TrackOutput:0b}
setblock 11 102 -1 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 -1 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"2 × Сложный",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 115"}},{text:"Бой 1 на 2",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 1 minecraft:command_block{Command:"execute as @p at @s run function pvp:pbot/ffa",auto:0b,TrackOutput:0b}
setblock 11 102 1 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 1 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот vs бот",color:"light_purple",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 116"}},{text:"Смотри, как",color:"white",italic:0b},{text:"дерутся",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 3 minecraft:command_block{Command:"execute as @p at @s run function pvp:wave/start",auto:0b,TrackOutput:0b}
setblock 11 102 3 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 3 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🌊 Волны",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 117"}},{text:"Боты-игроки",color:"white",italic:0b},{text:"всё сильнее",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 5 minecraft:command_block{Command:"execute as @p at @s run function pvp:wave/stop",auto:0b,TrackOutput:0b}
setblock 11 102 5 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 5 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"■ Стоп волн",color:"gray",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 118"}},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 7 minecraft:command_block{Command:"execute as @p at @s run function pvp:bot/spawn_crowd",auto:0b,TrackOutput:0b}
setblock 11 102 7 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 7 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Орда мобов",color:"gold",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 119"}},{text:"Зомби, лучник",color:"white",italic:0b},{text:"для разминки",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 9 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/clear_bots",auto:0b,TrackOutput:0b}
setblock 11 102 9 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 9 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"✖ Убрать всех",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 120"}},{text:"ботов и",color:"white",italic:0b},{text:"манекенов",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 -10 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/arena",auto:0b,TrackOutput:0b}
setblock -11 102 -10 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 -10 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"▶ Арена 1×1",color:"gold",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 121"}},{text:"Бои с ботами",color:"white",italic:0b},{text:"и волны",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 -8 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/dummies",auto:0b,TrackOutput:0b}
setblock -11 102 -8 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 -8 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"▶ Манекены",color:"gold",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 122"}},{text:"Урон и комбо",color:"white",italic:0b},{text:"по манекенам",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 -6 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/crystal",auto:0b,TrackOutput:0b}
setblock -11 102 -6 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 -6 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"▶ Кристаллы",color:"light_purple",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 123"}},{text:"Обсидиановая",color:"white",italic:0b},{text:"арена",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 -4 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/bow",auto:0b,TrackOutput:0b}
setblock -11 102 -4 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 -4 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"▶ Тир",color:"green",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 124"}},{text:"Лук, арбалет",color:"white",italic:0b},{text:"мишени",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 -2 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/mace",auto:0b,TrackOutput:0b}
setblock -11 102 -2 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 -2 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"▶ Булава",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 125"}},{text:"Башни и",color:"white",italic:0b},{text:"манекены",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 0 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/joust",auto:0b,TrackOutput:0b}
setblock -11 102 0 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 0 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"▶ Копья",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 126"}},{text:"Кони и",color:"white",italic:0b},{text:"рыцари",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 2 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/heal",auto:0b,TrackOutput:0b}
setblock -11 102 2 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 2 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"❤ Вылечить",color:"red",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 127"}},{text:"Здоровье, еда",color:"white",italic:0b},{text:"снять эффекты",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 4 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/menu",auto:0b,TrackOutput:0b}
setblock -11 102 4 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 4 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"☰ Меню",color:"light_purple",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 128"}},{text:"все кнопки",color:"white",italic:0b},{text:"в чате",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 6 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/reset_all",auto:0b,TrackOutput:0b}
setblock -11 102 6 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 6 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"↺ Сброс арен",color:"yellow",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 129"}},{text:"Убрать блоки,",color:"white",italic:0b},{text:"лаву, кристаллы",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 8 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/daynight",auto:0b,TrackOutput:0b}
setblock -11 102 8 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 8 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"☀ День / ночь",color:"yellow",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 130"}},{text:"Переключить",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 10 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/reset_stats",auto:0b,TrackOutput:0b}
setblock -11 102 10 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 10 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"⟲ Сброс стат.",color:"gray",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 131"}},{text:"Обнулить",color:"white",italic:0b},{text:"счётчики",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -10 102 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/save_layout",auto:0b,TrackOutput:0b}
setblock -10 102 11 minecraft:polished_blackstone_button[face=wall,facing=north]
setblock -10 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"💾 Раскладка",color:"light_purple",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 132"}},{text:"Разложи набор",color:"white",italic:0b},{text:"и нажми —",color:"white",italic:0b},{text:"сохранится",color:"white",italic:0b}]}}
setblock -8 102 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/reset_layout",auto:0b,TrackOutput:0b}
setblock -8 102 11 minecraft:polished_blackstone_button[face=wall,facing=north]
setblock -8 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"↺ Раскладка",color:"gray",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 133"}},{text:"вернуть",color:"white",italic:0b},{text:"обычную",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -6 102 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/boxing",auto:0b,TrackOutput:0b}
setblock -6 102 11 minecraft:polished_blackstone_button[face=wall,facing=north]
setblock -6 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🥊 Бокс",color:"white",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 134"}},{text:"Без брони",color:"white",italic:0b},{text:"100 ударов",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -4 102 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/keepinv",auto:0b,TrackOutput:0b}
setblock -4 102 11 minecraft:polished_blackstone_button[face=wall,facing=north]
setblock -4 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Вещи",color:"yellow",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 135"}},{text:"после смерти:",color:"white",italic:0b},{text:"вкл/выкл",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -2 102 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/regen",auto:0b,TrackOutput:0b}
setblock -2 102 11 minecraft:polished_blackstone_button[face=wall,facing=north]
setblock -2 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Регенерация",color:"yellow",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 136"}},{text:"вкл/выкл",color:"white",italic:0b},{text:"(для UHC)",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 0 102 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/clear_inv",auto:0b,TrackOutput:0b}
setblock 0 102 11 minecraft:polished_blackstone_button[face=wall,facing=north]
setblock 0 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Очистить",color:"gray",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 137"}},{text:"инвентарь",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 2 102 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/horse",auto:0b,TrackOutput:0b}
setblock 2 102 11 minecraft:polished_blackstone_button[face=wall,facing=north]
setblock 2 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🐎 Конь",color:"aqua",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 138"}},{text:"в броне,",color:"white",italic:0b},{text:"с седлом",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 6 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Правила",color:"light_purple",italic:0b,bold:1b},{text:"Упал — в лобби",color:"white",italic:0b},{text:"Смерть — в лобби",color:"white",italic:0b},{text:"вещи остаются",color:"white",italic:0b}]}}
setblock 8 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Меню",color:"light_purple",italic:0b,bold:1b,click_event:{action:"run_command",command:"/trigger pvp set 128"}},{text:"/trigger pvp",color:"white",italic:0b},{text:"или ПКМ",color:"white",italic:0b},{text:"звездой",color:"white",italic:0b}]}}
setblock 10 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"С другом",color:"light_purple",italic:0b,bold:1b},{text:"Открыть для",color:"white",italic:0b},{text:"сети (LAN)",color:"white",italic:0b},{text:"или Playit",color:"white",italic:0b}]}}
