package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;

/**
 * The splinterling's monster parts (Ian, 2026-12-03: "it should also have monster parts"), for the brood's
 * {@code PartedMob}: its {@link #SPEC} and what a break does ({@link #broken}). A small mob gets few hitboxes, each a
 * verb:
 * <ul>
 *   <li><b>Back crystal</b>, a weak spot (twice the damage): the Resonance that holds it together. Pop it and the
 *       splinterling falls apart at once, so a good shot clears the brood.</li>
 *   <li><b>Legs</b>, one hitbox down each flank carrying that side's four legs: each blow there takes off a leg (the
 *       model drops it, {@code BossWear}), and every leg lost slows it by {@link #LIMP}. A crippled brood is easy to
 *       outrun, or to finish.</li>
 * </ul>
 * Its chitin cracks along Resonance lines as it is hurt, as its mother's does ({@code bosses.py CRACKS}).
 */
public final class SplinterlingParts {
    private SplinterlingParts() {}

    /** Each leg's health, as a share of the splinterling's: a fair blow takes one off. */
    static final float LEG = 0.15F;
    /** How much slower each lost leg leaves it. */
    static final float LIMP = 0.1F;
    private static final ResourceLocation LIMPING = ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID,
            "splinterling_limp");

    private static final List<String> LEFT = List.of("leg_l2", "leg_l3", "leg_l1", "leg_l4");
    private static final List<String> RIGHT = List.of("leg_r2", "leg_r3", "leg_r1", "leg_r4");

    public static final BossParts.Spec SPEC = new BossParts.Spec(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "splinterling"), 1.0F,
            List.of(BossParts.Hitbox.of("crystal"), new BossParts.Hitbox("leg_l2", LEFT),
                    new BossParts.Hitbox("leg_r2", RIGHT)),
            zones(), Blocks.AMETHYST_BLOCK.defaultBlockState(), SoundEvents.AMETHYST_BLOCK_HIT,
            SoundEvents.AMETHYST_CLUSTER_BREAK);

    private static List<BossParts.Zone> zones() {
        List<BossParts.Zone> out = new ArrayList<>();
        out.add(BossParts.Zone.weak("crystal", 2.0F).chips(Blocks.PURPLE_STAINED_GLASS.defaultBlockState()));
        for (String leg : LEFT) out.add(BossParts.Zone.breaks(leg, 1.0F, LEG, 1.0F));
        for (String leg : RIGHT) out.add(BossParts.Zone.breaks(leg, 1.0F, LEG, 1.0F));
        return out;
    }

    /**
     * Server: what a broken zone does to {@code splinterling} (its {@code onPartBroken}). The crystal gone, it falls
     * apart; a leg gone, it limps slower, by {@link #LIMP} for every leg it has lost.
     */
    public static void broken(Mob splinterling, BossParts parts, String zone) {
        if (zone.equals("crystal")) {
            splinterling.kill();
            return;
        }
        AttributeInstance speed = splinterling.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        long lost = SPEC.zones().stream().filter(z -> !z.name().equals("crystal") && parts.broken(z.name())).count();
        speed.addOrReplacePermanentModifier(new AttributeModifier(LIMPING, -Math.min(0.8F, lost * LIMP),
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
