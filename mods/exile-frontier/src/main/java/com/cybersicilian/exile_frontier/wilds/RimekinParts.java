package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Rimekin's monster parts (docs/plans/mob-rosters.md, Act 3), each break a verb lost:
 * <ul>
 *   <li><b>Icebreaker</b>: the {@code horns} break, and it cannot charge.</li>
 *   <li><b>Rime Mother</b>: the {@code crown} of icicles breaks, and her breath chills no one.</li>
 * </ul>
 * The Rimeling and the Whiteout have a body and nothing to break. Each form has its own model
 * ({@code geo/entity/<form>}, {@code tools/textures/mobs.py}).
 */
public final class RimekinParts {
    private RimekinParts() {}

    public static final String BODY = "body", HORNS = "horns", CROWN = "crown";
    public static final float RIMELING_SCALE = 0.6F, RIME_MOTHER_SCALE = 2.0F;

    public static final BossParts.Spec RIMELING = spec("rimeling", RIMELING_SCALE, Blocks.ICE.defaultBlockState(),
            SoundEvents.GLASS_HIT, SoundEvents.GLASS_BREAK);
    public static final BossParts.Spec WHITEOUT = spec("whiteout", 1.0F, Blocks.SNOW_BLOCK.defaultBlockState(),
            SoundEvents.SNOW_HIT, SoundEvents.SNOW_BREAK);
    public static final BossParts.Spec ICEBREAKER = spec("icebreaker", 1.0F, Blocks.PACKED_ICE.defaultBlockState(),
            SoundEvents.GLASS_HIT, SoundEvents.GLASS_BREAK, BossParts.Zone.breaks(HORNS, 1.0F, 0.3F, 1.0F));
    public static final BossParts.Spec RIME_MOTHER = spec("rime_mother", RIME_MOTHER_SCALE, Blocks.PACKED_ICE.defaultBlockState(),
            SoundEvents.GLASS_HIT, SoundEvents.GLASS_BREAK, BossParts.Zone.breaks(CROWN, 1.0F, 0.25F, 1.0F));

    /** A body, and one more zone on the bone of its own name when a form has one ({@code RingParts}' rule). */
    private static BossParts.Spec spec(String model, float scale, BlockState debris, SoundEvent crack, SoundEvent shatter,
            BossParts.Zone... more) {
        List<BossParts.Hitbox> hitboxes = new java.util.ArrayList<>(List.of(BossParts.Hitbox.of(BODY)));
        List<BossParts.Zone> zones = new java.util.ArrayList<>(List.of(BossParts.Zone.breaks(BODY, 1.0F, 0.0F, 1.0F)));
        for (BossParts.Zone zone : more) {
            hitboxes.add(BossParts.Hitbox.of(zone.name()));
            zones.add(zone);
        }
        return new BossParts.Spec(ExileFrontier.id(model), scale, List.copyOf(hitboxes), List.copyOf(zones), debris, crack, shatter);
    }
}
