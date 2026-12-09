package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;

/**
 * The Tolling Ring's body as hitboxes ({@link TollingRingEntity}'s parts, moved here from the entity in #2592): every
 * bell on the hoop, plain (1.0), so a hit on one is a hit on the Ring. The six that ever break off (cracked, their
 * Resonance showing) break at 7.5% of its health taken on them; bells 3 and 7 never come loose, but are destroyed at
 * full damage like every part (20%, {@link BossParts#WEAK_SPAN}). The frame is parts too: the eight hoop segments and
 * the four spokes crack by their own hits and are destroyed at {@link #FRAME_SHARE}.
 */
final class TollingRingFrame {
    /** The spokes from the hub to the hoop, at 0, 90, 180 and 270 degrees. */
    static final int SPOKES = 4;
    /**
     * A hoop segment's or spoke's health, as a share of the Ring's: the Slag Regent's plates' 6%, so a group can cut a
     * segment while its bell is out on one sortie.
     */
    private static final float FRAME_SHARE = 0.06F;

    static final BossParts.Spec PARTS = new BossParts.Spec(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "tolling_ring"), 1.0F, hitboxes(), zones(),
            Blocks.RAW_COPPER_BLOCK.defaultBlockState(), SoundEvents.BELL_BLOCK, SoundEvents.ANVIL_DESTROY);

    private TollingRingFrame() {
    }

    private static List<BossParts.Hitbox> hitboxes() {
        List<BossParts.Hitbox> out = new ArrayList<>();
        for (int i = 0; i < TollingRingBells.COUNT; i++) out.add(BossParts.Hitbox.of(TollingRingEntity.bell(i)));
        for (int i = 0; i < TollingRingBells.COUNT; i++) out.add(BossParts.Hitbox.of(TollingRingEntity.hoop(i)));
        for (int i = 0; i < SPOKES; i++) out.add(BossParts.Hitbox.of(TollingRingEntity.spoke(i)));
        return out;
    }

    private static List<BossParts.Zone> zones() {
        List<BossParts.Zone> out = new ArrayList<>();
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            String bell = TollingRingEntity.bell(i);
            boolean breaks = TollingRingBells.brokenAt(i) != Integer.MAX_VALUE;
            out.add(breaks ? BossParts.Zone.breaks(bell, 1.0F, 0.075F, 0.0F) : BossParts.Zone.weak(bell, 1.0F));
        }
        // The frame: plain iron (1.0), each bar destroyed once FRAME_SHARE of the Ring's health has landed on it.
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            out.add(BossParts.Zone.breaks(TollingRingEntity.hoop(i), 1.0F, FRAME_SHARE, 0.0F));
        }
        for (int i = 0; i < SPOKES; i++) out.add(BossParts.Zone.breaks(TollingRingEntity.spoke(i), 1.0F, FRAME_SHARE, 0.0F));
        return out;
    }
}
