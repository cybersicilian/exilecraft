# Genomics: the Breeder's Loupe and seeds to breed. With the loupe in your inventory a seed's tooltip shows its genes;
# use it on a planted crop (or with a seed in the other hand) for a full reading. Plant a checkerboard on the
# farmland and water placed around you.
gamemode creative @s
fill ~-3 ~-1 ~-3 ~3 ~-1 ~3 minecraft:farmland
setblock ~ ~-1 ~ minecraft:water
give @s exile_genomics:breeders_loupe
give @s minecraft:wheat_seeds 32
give @s minecraft:beetroot_seeds 32
give @s minecraft:carrot 16
give @s minecraft:potato 16
give @s minecraft:bone_meal 64
