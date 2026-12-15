package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Cinder court's monster parts (docs/plans/mob-rosters.md, wave 4), each break a verb lost:
 * <ul>
 *   <li><b>Scoria Back</b>: the {@code vents} on its shell break, by blows or at once by water, and it cannot vent;
 *   the break stuns it.</li>
 *   <li><b>Fire Eater</b>: the {@code jaw} breaks, and it cannot eat fire.</li>
 * </ul>
 * The Emberling and the Soot Chanter have a body and nothing to break. Models are stand-ins: the three salamanders
 * share {@code cinder_salamander} at three scales, the Scoria Back has its own.
 */
public final class CinderParts {
    private CinderParts() {}

    public static final String BODY = "body", VENTS = "vents", JAW = "jaw";
    public static final float EMBERLING_SCALE = 0.5F, SCORIA_BACK_SCALE = 1.5F, FIRE_EATER_SCALE = 1.8F;

    public static final BossParts.Spec EMBERLING = spec("cinder_salamander", EMBERLING_SCALE, Blocks.MAGMA_BLOCK.defaultBlockState(),
            SoundEvents.NETHERRACK_HIT, SoundEvents.NETHERRACK_BREAK);
    public static final BossParts.Spec SOOT_CHANTER = spec("cinder_salamander", 1.0F, Blocks.COAL_BLOCK.defaultBlockState(),
            SoundEvents.NETHERRACK_HIT, SoundEvents.NETHERRACK_BREAK);
    public static final BossParts.Spec SCORIA_BACK = spec("scoria_back", SCORIA_BACK_SCALE, Blocks.BASALT.defaultBlockState(),
            SoundEvents.BASALT_HIT, SoundEvents.BASALT_BREAK, BossParts.Zone.breaks(VENTS, 1.0F, 0.25F, 1.0F));
    public static final BossParts.Spec FIRE_EATER = spec("cinder_salamander", FIRE_EATER_SCALE, Blocks.MAGMA_BLOCK.defaultBlockState(),
            SoundEvents.NETHERRACK_HIT, SoundEvents.NETHERRACK_BREAK, BossParts.Zone.breaks(JAW, 1.0F, 0.25F, 1.0F));

    /** A body, and one more zone on the bone of its own name when a form has one. */
    private static BossParts.Spec spec(String model, float scale, BlockState debris, SoundEvent crack, SoundEvent shatter,
            BossParts.Zone... more) {
        List<BossParts.Hitbox> hitboxes = new ArrayList<>(List.of(BossParts.Hitbox.of(BODY)));
        List<BossParts.Zone> zones = new ArrayList<>(List.of(BossParts.Zone.breaks(BODY, 1.0F, 0.0F, 1.0F)));
        for (BossParts.Zone zone : more) {
            hitboxes.add(BossParts.Hitbox.of(zone.name()));
            zones.add(zone);
        }
        return new BossParts.Spec(ExileFrontier.id(model), scale, List.copyOf(hitboxes), List.copyOf(zones), debris, crack, shatter);
    }
}
