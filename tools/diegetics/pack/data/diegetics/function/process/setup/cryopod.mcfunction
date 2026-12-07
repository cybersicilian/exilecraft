# Builds exile_frontier:cryopod before the player; called by process/cryopod turned to their heading.
$setblock ^0 ^0 ^3 exile_frontier:cryopod[facing=$(toward),half=lower,open=false]
$setblock ^0 ^1 ^3 exile_frontier:cryopod[facing=$(toward),half=upper,open=false]
