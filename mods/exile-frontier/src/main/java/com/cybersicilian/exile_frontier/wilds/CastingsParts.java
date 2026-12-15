package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;

/**
 * The Castings' monster parts (docs/plans/mob-rosters.md, Act 4), each break a verb lost:
 * <ul>
 *   <li><b>Pourer</b>: the {@code ladle} breaks, and it can pour nothing.</li>
 *   <li><b>Mouldmaker</b>: the {@code mould} breaks, and it can stand no Husk up again.</li>
 *   <li><b>Drop Hammer</b>: the {@code ram} breaks, and it cannot stamp.</li>
 * </ul>
 * The Cast Husk and the Clinker have a body and nothing to break (a Husk's plate is its pose, not a part). Models are
 * stand-ins (the family's spec, {@code tools/textures/fauna_specs/castings.py}).
 */
public final class CastingsParts {
    private CastingsParts() {}

    public static final String BODY = "body", LADLE = "ladle", MOULD = "mould", RAM = "ram";
    public static final float MOULDMAKER_SCALE = 1.3F, DROP_HAMMER_SCALE = 1.5F;

    public static final BossParts.Spec CAST_HUSK = spec("cast_husk", 1.0F);
    public static final BossParts.Spec POURER = spec("pourer", 1.0F, BossParts.Zone.breaks(LADLE, 1.0F, 0.3F, 1.0F));
    public static final BossParts.Spec MOULDMAKER = spec("mouldmaker", MOULDMAKER_SCALE, BossParts.Zone.breaks(MOULD, 1.0F, 0.3F, 1.0F));
    public static final BossParts.Spec CLINKER = spec("clinker", 1.0F);
    public static final BossParts.Spec DROP_HAMMER = spec("drop_hammer", DROP_HAMMER_SCALE, BossParts.Zone.breaks(RAM, 1.0F, 0.3F, 1.0F));

    /** A body of cast iron, and one more zone on the bone of its own name when a form has one. */
    private static BossParts.Spec spec(String model, float scale, BossParts.Zone... more) {
        List<BossParts.Hitbox> hitboxes = new ArrayList<>(List.of(BossParts.Hitbox.of(BODY)));
        List<BossParts.Zone> zones = new ArrayList<>(List.of(BossParts.Zone.breaks(BODY, 1.0F, 0.0F, 1.0F)));
        for (BossParts.Zone zone : more) {
            hitboxes.add(BossParts.Hitbox.of(zone.name()));
            zones.add(zone);
        }
        return new BossParts.Spec(ExileFrontier.id(model), scale, List.copyOf(hitboxes), List.copyOf(zones),
                Blocks.IRON_BLOCK.defaultBlockState(), SoundEvents.METAL_HIT, SoundEvents.METAL_BREAK);
    }
}
