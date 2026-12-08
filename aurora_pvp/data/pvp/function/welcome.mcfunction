tp @s 0 101 0 180 0
effect clear @s
function pvp:util/give_menu
title @s title {text:"⚔ Aurora PvP",color:"light_purple",italic:0b,bold:1b}
title @s subtitle {text:"Кнопки на стенах · ПКМ звездой — меню",color:"gray",italic:0b}
playsound minecraft:ui.toast.challenge_complete master @s ~ ~ ~ 1 1
tellraw @s [{text:"\\n⚔ Добро пожаловать в Aurora PvP тренировку!",color:"light_purple",italic:0b,bold:1b}]
tellraw @s [{text:"Север — наборы · Восток — боты · Запад — арены и полезное · Юг — правила",color:"gray",italic:0b}]
tellraw @s [{text:"Меню: звезда в 9-м слоте (ПКМ) или команда /trigger pvp",color:"gray",italic:0b}]
function pvp:menu
