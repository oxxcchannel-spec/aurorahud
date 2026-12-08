function pvp:build/lobby
function pvp:build/arena
function pvp:build/dummies
function pvp:build/crystal
function pvp:build/bow
function pvp:build/mace
function pvp:build/joust
setworldspawn 0 101 0
gamerule minecraft:keep_inventory true
gamerule minecraft:advance_time false
gamerule minecraft:advance_weather false
gamerule minecraft:spawn_mobs false
gamerule minecraft:spawn_phantoms false
gamerule minecraft:spawn_patrols false
gamerule minecraft:spawn_wandering_traders false
gamerule minecraft:immediate_respawn true
gamerule minecraft:mob_griefing false
gamerule minecraft:mob_drops false
gamerule minecraft:show_advancement_messages false
gamerule minecraft:command_block_output false
gamerule minecraft:respawn_radius 0
gamerule minecraft:fire_spread_radius_around_player 0
time set 6000
weather clear
difficulty normal
scoreboard players set #built pvp.sys 1
scoreboard players set #building pvp.sys 0
forceload remove all
execute as @a run function pvp:welcome
