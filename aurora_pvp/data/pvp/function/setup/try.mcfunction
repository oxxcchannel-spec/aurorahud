execute if loaded -80 100 -95 if loaded 80 100 -95 if loaded -80 100 80 if loaded 80 100 80 if loaded 0 100 0 run function pvp:build/all
execute unless score #built pvp.sys matches 1 run schedule function pvp:setup/try 10t
