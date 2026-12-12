package com.cybersicilian.exile_wilderness.client.sky;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.sky.Welkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The draw (#3393, docs/welkin.md "The draw"). The islands float because their rock still holds the Resonance of the
 * stars that fell, and the Hollow Star has been drawing that back out of the world since the Fall. Nothing says so: at
 * night, faint motes rise off the islands' ground and rims and drift up into the dark. Client only, a few particles a
 * second round the camera, and only over ground painted with an island biome ({@code #exile_wilderness:sky_isles}).
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class TheDraw {
    private static final TagKey<Biome> SKY_ISLES =
            TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "sky_isles"));
    /** How far round the camera a mote may rise, blocks. */
    private static final int REACH = 28;
    /** Tries per tick; most land on open air or the cloud sea and come to nothing. */
    private static final int TRIES = 2;
    /** The sky's light under which the motes show: dusk to dawn. */
    private static final float DARK = 0.45f;

    private TheDraw() {
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.isPaused() || level.dimension() != Welkin.LEVEL) {
            return;
        }
        if (level.getSkyDarken(1f) > DARK) {
            return;
        }
        RandomSource random = level.random;
        BlockPos at = mc.player.blockPosition();
        for (int i = 0; i < TRIES; i++) {
            int x = at.getX() + random.nextInt(REACH * 2 + 1) - REACH, z = at.getZ() + random.nextInt(REACH * 2 + 1) - REACH;
            if (!level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (top <= Welkin.SEA_TOP) {
                continue;
            }
            BlockPos ground = new BlockPos(x, top, z);
            if (!level.getBiome(ground).is(SKY_ISLES)) {
                continue;
            }
            level.addParticle(ParticleTypes.END_ROD, x + random.nextDouble(), top + 0.2, z + random.nextDouble(),
                    (random.nextDouble() - 0.5) * 0.01, 0.03 + random.nextDouble() * 0.03, (random.nextDouble() - 0.5) * 0.01);
        }
    }
}
