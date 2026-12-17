package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The canopy fauna's monster parts (docs/plans/mob-rosters.md, wave 3; {@link CanopyFauna}):
 * <ul>
 *   <li><b>Strangler</b>: the {@code vine} breaks, and it drops whoever it holds and can hoist no one.</li>
 * </ul>
 * The Thorn Piper and the Coppermite have a body and nothing to break. Each form has its own model
 * ({@code geo/entity/<form>}, {@code tools/textures/mobs.py}).
 */
public final class CanopyParts {
    private CanopyParts() {}

    public static final String BODY = "body", VINE = "vine";
    public static final float COPPERMITE_SCALE = 0.6F;

    public static final BossParts.Spec STRANGLER = spec("strangler", 1.0F, Blocks.VINE.defaultBlockState(),
            SoundEvents.VINE_HIT, SoundEvents.VINE_BREAK, BossParts.Zone.breaks(VINE, 1.0F, 0.3F, 1.0F));
    public static final BossParts.Spec THORN_PIPER = spec("thorn_piper", 1.0F, Blocks.MOSS_BLOCK.defaultBlockState(),
            SoundEvents.MOSS_HIT, SoundEvents.MOSS_BREAK);
    public static final BossParts.Spec COPPERMITE = spec("coppermite", COPPERMITE_SCALE, Blocks.COPPER_BLOCK.defaultBlockState(),
            SoundEvents.COPPER_HIT, SoundEvents.COPPER_BREAK);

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
