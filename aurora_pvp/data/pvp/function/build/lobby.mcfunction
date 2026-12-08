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
setblock -8 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/sword",auto:0b,TrackOutput:0b}
setblock -8 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock -8 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"⚔ Меч",color:"gold",italic:0b,bold:1b},{text:"Незерит, меч",color:"white",italic:0b},{text:"щит, яблоки",color:"white",italic:0b},{text:"жемчуг",color:"white",italic:0b}]}}
setblock -6 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/axe",auto:0b,TrackOutput:0b}
setblock -6 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock -6 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🪓 Топор и щит",color:"gold",italic:0b,bold:1b},{text:"Топор ломает",color:"white",italic:0b},{text:"щит. Учись",color:"white",italic:0b},{text:"сбивать щит",color:"white",italic:0b}]}}
setblock -4 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/crystal",auto:0b,TrackOutput:0b}
setblock -4 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock -4 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"💎 Кристаллы",color:"light_purple",italic:0b,bold:1b},{text:"Кристаллы, якоря",color:"white",italic:0b},{text:"обсидиан",color:"white",italic:0b},{text:"тотемы",color:"white",italic:0b}]}}
setblock -2 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/mace",auto:0b,TrackOutput:0b}
setblock -2 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock -2 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🔨 Булава",color:"aqua",italic:0b,bold:1b},{text:"Булава, заряды",color:"white",italic:0b},{text:"ветра, элитры",color:"white",italic:0b},{text:"и фейерверки",color:"white",italic:0b}]}}
setblock 0 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/spear",auto:0b,TrackOutput:0b}
setblock 0 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock 0 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🔱 Копьё",color:"aqua",italic:0b,bold:1b},{text:"Незерит. копьё",color:"white",italic:0b},{text:"Рывок III",color:"white",italic:0b},{text:"+ конь у арены",color:"white",italic:0b}]}}
setblock 2 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/bow",auto:0b,TrackOutput:0b}
setblock 2 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock 2 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🏹 Лук",color:"green",italic:0b,bold:1b},{text:"Лук, арбалет",color:"white",italic:0b},{text:"стрелы, щит",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 4 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/uhc",auto:0b,TrackOutput:0b}
setblock 4 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock 4 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🧱 UHC",color:"yellow",italic:0b,bold:1b},{text:"Ведра, блоки",color:"white",italic:0b},{text:"удочка, паутина",color:"white",italic:0b},{text:"алмаз",color:"white",italic:0b}]}}
setblock 6 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/pot",auto:0b,TrackOutput:0b}
setblock 6 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock 6 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🧪 Зелья",color:"red",italic:0b,bold:1b},{text:"Взрывные зелья",color:"white",italic:0b},{text:"лечения, сила",color:"white",italic:0b},{text:"скорость",color:"white",italic:0b}]}}
setblock 8 102 -13 minecraft:command_block{Command:"execute as @p at @s run function pvp:kit/boxing",auto:0b,TrackOutput:0b}
setblock 8 102 -11 minecraft:polished_blackstone_button[face=wall,facing=south]
setblock 8 103 -11 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🥊 Бокс",color:"white",italic:0b,bold:1b},{text:"Без брони",color:"white",italic:0b},{text:"кто первым",color:"white",italic:0b},{text:"собьёт 100 раз",color:"white",italic:0b}]}}
setblock 13 102 -8 minecraft:command_block{Command:"execute as @p at @s run function pvp:bot/spawn_easy",auto:0b,TrackOutput:0b}
setblock 11 102 -8 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 -8 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Новичок",color:"green",italic:0b,bold:1b},{text:"Железо",color:"white",italic:0b},{text:"медленный",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 -6 minecraft:command_block{Command:"execute as @p at @s run function pvp:bot/spawn_medium",auto:0b,TrackOutput:0b}
setblock 11 102 -6 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 -6 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Боец",color:"yellow",italic:0b,bold:1b},{text:"Алмаз, остр. II",color:"white",italic:0b},{text:"средний",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 -4 minecraft:command_block{Command:"execute as @p at @s run function pvp:bot/spawn_hard",auto:0b,TrackOutput:0b}
setblock 11 102 -4 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 -4 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Мастер",color:"red",italic:0b,bold:1b},{text:"Незерит, ост. V",color:"white",italic:0b},{text:"быстрый",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 -2 minecraft:command_block{Command:"execute as @p at @s run function pvp:bot/spawn_totem",auto:0b,TrackOutput:0b}
setblock 11 102 -2 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 -2 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Тотемщик",color:"light_purple",italic:0b,bold:1b},{text:"Мастер + 4",color:"white",italic:0b},{text:"тотема",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 0 minecraft:command_block{Command:"execute as @p at @s run function pvp:bot/spawn_archer",auto:0b,TrackOutput:0b}
setblock 11 102 0 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 0 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Лучник",color:"aqua",italic:0b,bold:1b},{text:"Скелет",color:"white",italic:0b},{text:"Сила III",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 2 minecraft:command_block{Command:"execute as @p at @s run function pvp:bot/spawn_xbow",auto:0b,TrackOutput:0b}
setblock 11 102 2 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 2 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Арбалет",color:"dark_aqua",italic:0b,bold:1b},{text:"Разбойник",color:"white",italic:0b},{text:"Быстр. перезар.",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 4 minecraft:command_block{Command:"execute as @p at @s run function pvp:bot/spawn_axe",auto:0b,TrackOutput:0b}
setblock 11 102 4 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 4 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Бот: Палач",color:"dark_red",italic:0b,bold:1b},{text:"Топор — сбивает",color:"white",italic:0b},{text:"твой щит",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 6 minecraft:command_block{Command:"execute as @p at @s run function pvp:bot/spawn_crowd",auto:0b,TrackOutput:0b}
setblock 11 102 6 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 6 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Толпа",color:"gold",italic:0b,bold:1b},{text:"3 бойца",color:"white",italic:0b},{text:"+ лучник",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 13 102 8 minecraft:command_block{Command:"execute as @p at @s run function pvp:wave/start",auto:0b,TrackOutput:0b}
setblock 11 102 8 minecraft:polished_blackstone_button[face=wall,facing=west]
setblock 11 103 8 minecraft:dark_oak_wall_sign[facing=west]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🌊 Волны",color:"aqua",italic:0b,bold:1b},{text:"Боты идут",color:"white",italic:0b},{text:"волнами,",color:"white",italic:0b},{text:"всё сильнее",color:"white",italic:0b}]}}
setblock -13 102 -10 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/arena",auto:0b,TrackOutput:0b}
setblock -11 102 -10 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 -10 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"▶ Арена 1×1",color:"gold",italic:0b,bold:1b},{text:"Бои с ботами",color:"white",italic:0b},{text:"и волны",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 -8 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/dummies",auto:0b,TrackOutput:0b}
setblock -11 102 -8 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 -8 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"▶ Манекены",color:"gold",italic:0b,bold:1b},{text:"Урон и комбо",color:"white",italic:0b},{text:"по манекенам",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 -6 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/crystal",auto:0b,TrackOutput:0b}
setblock -11 102 -6 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 -6 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"▶ Кристаллы",color:"light_purple",italic:0b,bold:1b},{text:"Обсидиановая",color:"white",italic:0b},{text:"арена",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 -4 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/bow",auto:0b,TrackOutput:0b}
setblock -11 102 -4 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 -4 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"▶ Тир",color:"green",italic:0b,bold:1b},{text:"Лук, арбалет",color:"white",italic:0b},{text:"мишени",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 -2 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/mace",auto:0b,TrackOutput:0b}
setblock -11 102 -2 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 -2 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"▶ Булава",color:"aqua",italic:0b,bold:1b},{text:"Башни и",color:"white",italic:0b},{text:"манекены",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 0 minecraft:command_block{Command:"execute as @p at @s run function pvp:tp/joust",auto:0b,TrackOutput:0b}
setblock -11 102 0 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 0 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"▶ Копья",color:"aqua",italic:0b,bold:1b},{text:"Кони и",color:"white",italic:0b},{text:"рыцари",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 2 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/heal",auto:0b,TrackOutput:0b}
setblock -11 102 2 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 2 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"❤ Вылечить",color:"red",italic:0b,bold:1b},{text:"Здоровье, еда",color:"white",italic:0b},{text:"снять эффекты",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 4 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/clear_bots",auto:0b,TrackOutput:0b}
setblock -11 102 4 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 4 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"✖ Убрать ботов",color:"red",italic:0b,bold:1b},{text:"Всех ботов",color:"white",italic:0b},{text:"и манекенов",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 6 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/reset_all",auto:0b,TrackOutput:0b}
setblock -11 102 6 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 6 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"↺ Сброс арен",color:"yellow",italic:0b,bold:1b},{text:"Убрать блоки,",color:"white",italic:0b},{text:"лаву, кристаллы",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 8 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/daynight",auto:0b,TrackOutput:0b}
setblock -11 102 8 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 8 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"☀ День / ночь",color:"yellow",italic:0b,bold:1b},{text:"Переключить",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -13 102 10 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/reset_stats",auto:0b,TrackOutput:0b}
setblock -11 102 10 minecraft:polished_blackstone_button[face=wall,facing=east]
setblock -11 103 10 minecraft:dark_oak_wall_sign[facing=east]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"⟲ Сброс стат.",color:"gray",italic:0b,bold:1b},{text:"Обнулить",color:"white",italic:0b},{text:"счётчики",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -8 102 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/keepinv",auto:0b,TrackOutput:0b}
setblock -8 102 11 minecraft:polished_blackstone_button[face=wall,facing=north]
setblock -8 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Инвентарь",color:"yellow",italic:0b,bold:1b},{text:"после смерти:",color:"white",italic:0b},{text:"вкл/выкл",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -6 102 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/regen",auto:0b,TrackOutput:0b}
setblock -6 102 11 minecraft:polished_blackstone_button[face=wall,facing=north]
setblock -6 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Регенерация",color:"yellow",italic:0b,bold:1b},{text:"вкл/выкл",color:"white",italic:0b},{text:"(для UHC)",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -4 102 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/clear_inv",auto:0b,TrackOutput:0b}
setblock -4 102 11 minecraft:polished_blackstone_button[face=wall,facing=north]
setblock -4 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Очистить",color:"gray",italic:0b,bold:1b},{text:"инвентарь",color:"white",italic:0b},{text:"",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock -2 102 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/give_menu",auto:0b,TrackOutput:0b}
setblock -2 102 11 minecraft:polished_blackstone_button[face=wall,facing=north]
setblock -2 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Звезда-меню",color:"light_purple",italic:0b,bold:1b},{text:"выдать",color:"white",italic:0b},{text:"заново",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 0 102 13 minecraft:command_block{Command:"execute as @p at @s run function pvp:util/horse",auto:0b,TrackOutput:0b}
setblock 0 102 11 minecraft:polished_blackstone_button[face=wall,facing=north]
setblock 0 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"🐎 Конь",color:"aqua",italic:0b,bold:1b},{text:"в броне,",color:"white",italic:0b},{text:"с седлом",color:"white",italic:0b},{text:"",color:"white",italic:0b}]}}
setblock 4 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Правила",color:"light_purple",italic:0b,bold:1b},{text:"Упал — в лобби",color:"white",italic:0b},{text:"Смерть — в лобби",color:"white",italic:0b},{text:"вещи остаются",color:"white",italic:0b}]}}
setblock 6 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"Меню",color:"light_purple",italic:0b,bold:1b},{text:"/trigger pvp",color:"white",italic:0b},{text:"или ПКМ",color:"white",italic:0b},{text:"звездой",color:"white",italic:0b}]}}
setblock 8 103 11 minecraft:dark_oak_wall_sign[facing=north]{is_waxed:1b,front_text:{has_glowing_text:1b,color:"white",messages:[{text:"С другом",color:"light_purple",italic:0b,bold:1b},{text:"Открыть для",color:"white",italic:0b},{text:"сети (LAN)",color:"white",italic:0b},{text:"или Playit",color:"white",italic:0b}]}}
