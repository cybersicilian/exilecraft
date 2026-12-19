package com.cybersicilian.exile_core.trinket;

import com.cybersicilian.exile.rules.gadget.Trinkets;
import com.cybersicilian.exile.rules.gadget.Trinkets.Verb;
import com.cybersicilian.exile_core.body.BodyTemperature;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Hearth Pebble ({@link Pieces}): a stone that holds what it sat by. Worn beside a lit fire it takes the fire's
 * warmth; worn in snow it takes the cold; either lasts five minutes away from its source and is felt from inside, as
 * a warm or a cool drink is ({@link BodyTemperature#warmFor}, {@link BodyTemperature#coolFor}). So it is warmed at
 * the hearth before a cold road, or chilled in a snowbank before a desert one. What it holds is on the stone.
 */
public final class Hearth {
    private static final int EVERY = 20;

    private Hearth() {}

    static void init() { NeoForge.EVENT_BUS.addListener(Hearth::onTick); }

    private static void onTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && (p.tickCount + p.getId()) % EVERY == 0) second(p);
    }

    /** One second of a worn pebble: it takes from what is near, fades otherwise, and gives what it holds. */
    public static void second(ServerPlayer p) {
        ItemStack pebble = Pieces.worn(p, Verb.HEARTH);
        if (pebble.isEmpty()) return;
        BlockPos at = p.blockPosition();
        int held = pebble.getOrDefault(Pieces.HELD_HEAT.get(), 0);
        int next = Trinkets.hearth(held, BodyTemperature.fireNear(p.level(), at), inSnow(p.level(), at));
        if (next != held) {
            if (next == 0) pebble.remove(Pieces.HELD_HEAT.get());
            else pebble.set(Pieces.HELD_HEAT.get(), next);
        }
        if (next > 0) BodyTemperature.warmFor(p, EVERY + 10);
        else if (next < 0) BodyTemperature.coolFor(p, EVERY + 10);
    }

    /** Standing in snow, or on snow or ice. */
    static boolean inSnow(Level level, BlockPos at) {
        BlockState in = level.getBlockState(at), on = level.getBlockState(at.below());
        return in.is(Blocks.SNOW) || in.is(Blocks.POWDER_SNOW) || on.is(BlockTags.SNOW) || on.is(BlockTags.ICE);
    }
}
