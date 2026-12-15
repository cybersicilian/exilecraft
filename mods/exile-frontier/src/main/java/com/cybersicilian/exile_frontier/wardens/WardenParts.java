package com.cybersicilian.exile_frontier.wardens;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;

/**
 * The Artificer automata's monster parts (#3486), each break a verb lost:
 * <ul>
 *   <li><b>Winder</b>: the {@code key} in its back. One good blow breaks it, and the Winder runs down where it
 *   stands, for good.</li>
 *   <li><b>Watchlamp</b>: the {@code lamp}. A blow on it starts its count over; broken, it can only walk at you.</li>
 *   <li><b>Usher</b>: the gripping {@code arm}. A blow on it makes it let go; broken, it carries nobody.</li>
 *   <li><b>Doorward</b>: the {@code cell} on its back, a weak spot. Broken or pulled, the Doorward goes cold for
 *   good. Its plated front is no zone: which blows it turns is decided by where they come from
 *   ({@link WardenEntity#turns}), and it does not break.</li>
 * </ul>
 * The bodies never break. One model for the family (a stand-in, {@code tools/textures/artificer_wardens.py}):
 * {@code geo/entity/vigilator}, drawn at each form's scale; a form's skin leaves the parts it does not carry clear.
 */
public final class WardenParts {
    private WardenParts() {}

    public static final String BODY = "body", KEY = "key", LAMP = "lamp", ARM = "arm", CELL = "cell";
    public static final float WINDER_SCALE = 0.45F, WATCHLAMP_SCALE = 1.45F, USHER_SCALE = 1.25F, DOORWARD_SCALE = 1.4F;
    /** How much of a blow the Doorward's plated front lets through. */
    public static final float PLATE_LETS = 0.05F;

    public static final BossParts.Spec WINDER = spec(WINDER_SCALE, BossParts.Zone.breaks(KEY, 1.0F, 0.1F, 1.0F));
    public static final BossParts.Spec WATCHLAMP = spec(WATCHLAMP_SCALE,
            BossParts.Zone.breaks(LAMP, 1.5F, 0.25F, 1.0F).chips(Blocks.GLASS.defaultBlockState()));
    public static final BossParts.Spec USHER = spec(USHER_SCALE, BossParts.Zone.breaks(ARM, 1.0F, 0.3F, 1.0F));
    public static final BossParts.Spec DOORWARD = spec(DOORWARD_SCALE,
            BossParts.Zone.breaks(CELL, 1.5F, 0.2F, 1.0F).chips(Blocks.GLASS.defaultBlockState()));

    private static BossParts.Spec spec(float scale, BossParts.Zone part) {
        return new BossParts.Spec(ExileFrontier.id("vigilator"), scale,
                List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(part.name())),
                List.of(BossParts.Zone.breaks(BODY, 1.0F, 0.0F, 1.0F), part),
                Blocks.CUT_COPPER.defaultBlockState(), SoundEvents.COPPER_HIT, SoundEvents.COPPER_BREAK);
    }
}
