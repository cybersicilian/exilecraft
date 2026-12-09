package com.cybersicilian.exile_frontier.moon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;

/**
 * The Moon fauna's monster parts (#2654), each break a verb lost:
 * <ul>
 *   <li><b>Regolith skippers</b>: the {@code legs} break, and it can no longer {@link SkipperPounce pounce}; it
 *   scuttles and bites.</li>
 *   <li><b>Moon rams</b>: the {@code horns} break, and the Moonram's butt no longer launches; the Ringhorn's stamp ring
 *   shrinks to half.</li>
 *   <li><b>Vacuum drifters</b>: the {@code fins} break, and it drifts at half speed.</li>
 *   <li><b>Mare lurker</b>: its {@code maw} is a weak spot, open only while it is up; destroyed, its burst bites for
 *   half.</li>
 * </ul>
 * The bodies never break. Models: {@code geo/entity/regolith_skipper.geo.json}, {@code moon_ram.geo.json},
 * {@code vacuum_drifter.geo.json} and {@code mare_lurker.geo.json}.
 */
public final class MoonParts {
    private MoonParts() {}

    public static final String LEGS = "legs", HORNS = "horns", BODY = "body", FINS = "fins", MAW = "maw";
    public static final float RINGHORN_SCALE = 1.25F, AIRLEECH_SCALE = 0.6F;

    public static final BossParts.Spec SKIPPER = new BossParts.Spec(ExileFrontier.id("regolith_skipper"), 1.0F,
            List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(LEGS)),
            List.of(BossParts.Zone.breaks(BODY, 1.0F, 0.0F, 1.0F), BossParts.Zone.breaks(LEGS, 1.0F, 0.25F, 1.0F)),
            Blocks.WHITE_CONCRETE_POWDER.defaultBlockState(), SoundEvents.BONE_BLOCK_HIT, SoundEvents.BONE_BLOCK_BREAK);

    public static final BossParts.Spec RAM = ram(1.0F);
    /** The Ringhorn: the same model drawn a quarter bigger (its renderer's scale). */
    public static final BossParts.Spec RINGHORN = ram(RINGHORN_SCALE);

    /** The Tidewraith on the drifters' model; the Airleech is the same model drawn at {@link #AIRLEECH_SCALE}. */
    public static final BossParts.Spec DRIFTER = drifter(1.0F);
    public static final BossParts.Spec AIRLEECH = drifter(AIRLEECH_SCALE);

    public static final BossParts.Spec LURKER = new BossParts.Spec(ExileFrontier.id("mare_lurker"), 1.0F,
            List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(MAW)),
            List.of(BossParts.Zone.breaks(BODY, 1.0F, 0.0F, 1.0F), BossParts.Zone.weak(MAW, 2.0F)),
            Blocks.BASALT.defaultBlockState(), SoundEvents.BASALT_HIT, SoundEvents.BASALT_BREAK);

    private static BossParts.Spec drifter(float scale) {
        return new BossParts.Spec(ExileFrontier.id("vacuum_drifter"), scale,
                List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(FINS)),
                List.of(BossParts.Zone.breaks(BODY, 1.0F, 0.0F, 1.0F), BossParts.Zone.breaks(FINS, 1.0F, 0.2F, 1.0F)),
                Blocks.PURPLE_STAINED_GLASS.defaultBlockState(), SoundEvents.SLIME_BLOCK_HIT, SoundEvents.SLIME_BLOCK_BREAK);
    }

    private static BossParts.Spec ram(float scale) {
        return new BossParts.Spec(ExileFrontier.id("moon_ram"), scale,
                List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(HORNS)),
                List.of(BossParts.Zone.breaks(BODY, 1.0F, 0.0F, 1.0F), BossParts.Zone.breaks(HORNS, 1.25F, 0.2F, 1.0F)),
                Blocks.CALCITE.defaultBlockState(), SoundEvents.BONE_BLOCK_HIT, SoundEvents.BONE_BLOCK_BREAK);
    }
}
