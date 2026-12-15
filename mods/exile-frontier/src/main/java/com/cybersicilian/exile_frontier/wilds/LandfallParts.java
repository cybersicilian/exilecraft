package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Landfall fauna's monster parts (docs/plans/mob-rosters.md), each break a verb lost:
 * <ul>
 *   <li><b>Tide scuttlers</b>: the {@code claws} break, and a Shellpicker can lift nothing and a Mudback cannot dig
 *   itself under again.</li>
 *   <li><b>Ember moths</b>: the {@code wings} break, and a Duskwing is grounded.</li>
 *   <li><b>Knocker</b>: the {@code hands} break, and it has nothing to knock with.</li>
 *   <li><b>Gleaner</b>: no part breaks; it dies to one blow.</li>
 *   <li><b>Gloamhound</b>: the {@code head} is a weak spot, the answer for whoever stands and faces it.</li>
 * </ul>
 * Models are stand-ins ({@code tools/textures/landfall_fauna.py}): {@code geo/entity/tide_scuttler},
 * {@code ember_moth}, {@code knocker}, {@code gleaner} and {@code gloamhound}.
 */
public final class LandfallParts {
    private LandfallParts() {}

    public static final String BODY = "body", CLAWS = "claws", WINGS = "wings", HANDS = "hands", HEAD = "head";
    public static final float SHELLPICKER_SCALE = 0.45F, MUDBACK_SCALE = 1.5F, CINDERMOTH_SCALE = 0.4F;

    public static final BossParts.Spec SHELLPICKER = scuttler(SHELLPICKER_SCALE), MUDBACK = scuttler(MUDBACK_SCALE);
    public static final BossParts.Spec CINDERMOTH = moth(CINDERMOTH_SCALE), DUSKWING = moth(1.0F);
    public static final BossParts.Spec KNOCKER = spec("knocker", 1.0F,
            List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(HANDS)),
            List.of(body(), BossParts.Zone.breaks(HANDS, 1.0F, 0.3F, 1.0F)),
            Blocks.COBBLESTONE.defaultBlockState(), SoundEvents.STONE_HIT, SoundEvents.STONE_BREAK);
    public static final BossParts.Spec GLEANER = spec("gleaner", 1.0F, List.of(BossParts.Hitbox.of(BODY)), List.of(body()),
            Blocks.HAY_BLOCK.defaultBlockState(), SoundEvents.WOOL_HIT, SoundEvents.WOOL_BREAK);
    public static final BossParts.Spec GLOAMHOUND = spec("gloamhound", 1.0F,
            List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(HEAD)),
            List.of(body(), BossParts.Zone.weak(HEAD, 1.5F)),
            Blocks.BLACK_WOOL.defaultBlockState(), SoundEvents.WOOL_HIT, SoundEvents.WOOL_BREAK);

    private static BossParts.Spec scuttler(float scale) {
        return spec("tide_scuttler", scale, List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(CLAWS)),
                List.of(body(), BossParts.Zone.breaks(CLAWS, 1.0F, 0.3F, 1.0F)),
                Blocks.SANDSTONE.defaultBlockState(), SoundEvents.TURTLE_EGG_CRACK, SoundEvents.TURTLE_EGG_BREAK);
    }

    private static BossParts.Spec moth(float scale) {
        return spec("ember_moth", scale, List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(WINGS)),
                List.of(body(), BossParts.Zone.breaks(WINGS, 1.0F, 0.3F, 1.0F)),
                Blocks.GRAY_WOOL.defaultBlockState(), SoundEvents.WOOL_HIT, SoundEvents.WOOL_BREAK);
    }

    private static BossParts.Zone body() {
        return BossParts.Zone.breaks(BODY, 1.0F, 0.0F, 1.0F);
    }

    private static BossParts.Spec spec(String model, float scale, List<BossParts.Hitbox> hitboxes, List<BossParts.Zone> zones,
            BlockState debris, SoundEvent crack, SoundEvent shatter) {
        return new BossParts.Spec(ExileFrontier.id(model), scale, hitboxes, zones, debris, crack, shatter);
    }
}
