package com.cybersicilian.exile_wilderness.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;

import java.util.List;

/**
 * A rich ore deposit (#1271): {@code veins} ore bodies of {@code size} (vanilla's ore feature, the same targets as the
 * ore's own placement) clustered within {@code spread} blocks of each other at a height between {@code min_y} and
 * {@code max_y}, under a tell on the ground above: a boulder of radius {@code tell_radius} drawn from {@code tell}
 * (the ore's host rock with the ore showing through), so a player can read rich ground from the surface.
 */
public record DepositConfig(List<OreConfiguration.TargetBlockState> targets, IntProvider veins, int size, int spread,
                            int minY, int maxY, BlockStateProvider tell, int tellRadius) implements FeatureConfiguration {
    public static final Codec<DepositConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.list(OreConfiguration.TargetBlockState.CODEC).fieldOf("targets").forGetter(DepositConfig::targets),
            IntProvider.codec(1, 16).fieldOf("veins").forGetter(DepositConfig::veins),
            Codec.intRange(1, 64).fieldOf("size").forGetter(DepositConfig::size),
            Codec.intRange(0, 8).fieldOf("spread").forGetter(DepositConfig::spread),
            Codec.INT.fieldOf("min_y").forGetter(DepositConfig::minY),
            Codec.INT.fieldOf("max_y").forGetter(DepositConfig::maxY),
            BlockStateProvider.CODEC.fieldOf("tell").forGetter(DepositConfig::tell),
            Codec.intRange(1, 3).fieldOf("tell_radius").forGetter(DepositConfig::tellRadius)
    ).apply(i, DepositConfig::new));
}
