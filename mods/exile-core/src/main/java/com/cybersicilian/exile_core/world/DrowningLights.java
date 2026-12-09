package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * What burns where (#2187, Terraria's Torch God verb as a place rule): a flame in {@code exile_core:drowning_lights}
 * (plain torches and lanterns) goes out when it is set in water, so the Deep's light (#1170) comes from the lights in
 * {@code exile_core:wet_lights} (sea lanterns, glowstone, shroomlight; ambrosium in the Aether, whose own rule puts
 * other flames out). It fizzes and stays in the hand, with a wet mark and a sea lantern's ghost as the answer. In the
 * air of a sealed room at depth (a diving bell) a flame burns as anywhere.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = ExileCore.MODID)
public final class DrowningLights {
    public static final TagKey<Block> DROWNING = tag("drowning_lights");
    public static final TagKey<Block> WET = tag("wet_lights");

    private DrowningLights() {}

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    /** Whether this light, set here, drowns: a flame waterlogged or standing in water. */
    public static boolean drowns(ServerLevel level, BlockPos pos, BlockState placed) {
        if (!placed.is(DROWNING) || placed.is(WET)) return false;
        if (placed.hasProperty(BlockStateProperties.WATERLOGGED) && placed.getValue(BlockStateProperties.WATERLOGGED)) return true;
        return level.getFluidState(pos).is(FluidTags.WATER);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !drowns(level, e.getPos(), e.getPlacedBlock())) return;
        e.setCanceled(true);
        BlockPos pos = e.getPos();
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.4F);
        level.sendParticles(ParticleTypes.BUBBLE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.05);
        if (e.getEntity() instanceof ServerPlayer player) Cue.no(player, pos, Why.WET, new ItemStack(Items.SEA_LANTERN));
    }
}
