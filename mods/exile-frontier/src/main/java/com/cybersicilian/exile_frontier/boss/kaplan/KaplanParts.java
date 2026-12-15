package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Kaplan's monster parts (docs/bosses/23-kaplan.md § Model, the Parts table; #2067), posed from his GeckoLib files at
 * the rig's scale of 2. Each zone is one verb:
 * <ul>
 *   <li><b>Body, legs, left hand</b> take blows as he does and never break; they crack and wound with his health
 *   (no bone carries their names, so his body's cracks show there, and his flesh wounds and weeps embers). On his
 *   feet his clips key no legs: the thigh and shin hitboxes stand on the legs as the model solves them to the stride's
 *   feet, and the rest of him is lowered with them ({@link KaplanLegs#solver}).</li>
 *   <li><b>The clamp's earth</b>, a slab a layer: half damage while its own <b>hoop</b> holds. A hoop breaks at
 *   {@link #HOOP} of his health; its slab of burning earth falls from that side onto the deck ({@link #slab}), and the
 *   earth it banded takes full damage. Phase 3 sheds the cap and middle layers and phase 4 the base, hoops and all
 *   ({@link #shed}): their hitboxes go with them.</li>
 *   <li><b>The mask</b> takes half again and breaks at {@link #MASK}: his bare face under it takes double.</li>
 *   <li><b>The axe's beard</b> breaks at {@link #BEARD}. <b>The axe head</b> clangs: sparks, no damage.</li>
 *   <li><b>The fire</b> on his back, banked under the earth (half damage) until phase 4, then double.</li>
 * </ul>
 * A hoop broken by blows drops a Bellwood billet and the beard Kaplan's Beard ({@link KaplanDrops}); a hoop shed with
 * its layer drops nothing.
 *
 * <p>Three zones are parts only for a while, and lie broken (quietly) the rest of the fight so blows pass through to
 * the hand under them ({@link #rest}): <b>the hold</b> on his left hand while the Grab has a player (break it,
 * {@link KaplanHand#GRAB_FREE} of his health, and they drop free), and <b>the grips</b> of both hands while he hangs
 * from the dais lip in the Last Fall ({@link KaplanLastFall#GRIP} each: break both, and the beard, and he lets go).
 */
final class KaplanParts {
    private KaplanParts() {
    }

    /** Hoop, mask and beard breaks, as shares of his health (the plan's table). */
    static final float HOOP = 0.03F, MASK = 0.05F, BEARD = 0.04F;
    /** A share no blow reaches before he dies: a zone that only the fight itself breaks ({@link BossParts#shatter}). */
    private static final float SCRIPTED = 10.0F;
    /** The slab's wait in the air, its half width on the deck, the keys' reach and cut, and how long it burns. */
    private static final int SLAB_FALL = 20, SLAB_BURN = 100;
    private static final double SLAB_HALF = 2.5, SLAB_KEYS = 3.0;
    private static final float SLAB_KEY_CUT = 0.5F;
    /** The clamp's three layers, base to cap: each one's slab bones and its hoop. */
    private static final List<String> LAYERS = List.of("base", "mid", "cap");

    private static BossParts.Zone plain(String name, float hitzone) {
        return BossParts.Zone.breaks(name, hitzone, 0.0F, 0.0F);
    }

    private static String hoop(int layer) {
        return "hoop_" + layer;
    }

    private static BossParts.Spec spec() {
        List<BossParts.Hitbox> boxes = new ArrayList<>(List.of(
                BossParts.Hitbox.of("torso", "body"), BossParts.Hitbox.of("hips", "body"),
                BossParts.Hitbox.of("hood", "body"), BossParts.Hitbox.of("mask", "mask", "bare_face"),
                BossParts.Hitbox.of("left_upper_arm", "body"), BossParts.Hitbox.of("right_upper_arm", "body"),
                BossParts.Hitbox.of("left_forearm", "body"), BossParts.Hitbox.of("right_forearm", "body"),
                BossParts.Hitbox.of("left_hand", KaplanHand.HOLD_ZONE, KaplanLastFall.GRIP_LEFT, "hand"),
                BossParts.Hitbox.of("right_hand", KaplanLastFall.GRIP_RIGHT, "body"),
                BossParts.Hitbox.of("left_thigh", "legs"), BossParts.Hitbox.of("right_thigh", "legs"),
                BossParts.Hitbox.of("left_shin", "legs"), BossParts.Hitbox.of("right_shin", "legs"),
                BossParts.Hitbox.of("fire", "fire_banked", "fire"),
                BossParts.Hitbox.of("axe_head"), BossParts.Hitbox.of("axe_beard")));
        List<BossParts.Zone> zones = new ArrayList<>(List.of(plain("body", 1.0F), plain("legs", 1.0F),
                plain("hand", 1.0F), BossParts.Zone.breaks("mask", 1.5F, MASK, 0.0F), plain("bare_face", 2.0F),
                BossParts.Zone.breaks("axe_beard", 1.0F, BEARD, 0.0F).chips(Blocks.IRON_BLOCK.defaultBlockState()),
                plain("axe_head", 0.0F), BossParts.Zone.breaks("fire_banked", 0.5F, SCRIPTED, 0.0F),
                plain("fire", 2.0F)));
        for (int i = 0; i < LAYERS.size(); i++) {
            String layer = LAYERS.get(i);
            boxes.add(BossParts.Hitbox.of("clamp_" + layer, "earth_" + layer + "_bound", "earth_" + layer));
            boxes.add(BossParts.Hitbox.of(hoop(i)));
            zones.add(BossParts.Zone.breaks("earth_" + layer + "_bound", 0.5F, SCRIPTED, 0.0F));
            zones.add(BossParts.Zone.breaks("earth_" + layer, 1.0F, SCRIPTED, 0.0F));
            zones.add(BossParts.Zone.breaks(hoop(i), 1.0F, HOOP, 0.0F).chips(Blocks.IRON_BLOCK.defaultBlockState()));
        }
        // Last in the list: a zone's saved cracks go by its place in it, and these three came after the rest.
        zones.add(BossParts.Zone.breaks(KaplanHand.HOLD_ZONE, 1.0F, KaplanHand.GRAB_FREE, 0.0F));
        zones.add(BossParts.Zone.breaks(KaplanLastFall.GRIP_LEFT, 1.0F, KaplanLastFall.GRIP, 0.0F));
        zones.add(BossParts.Zone.breaks(KaplanLastFall.GRIP_RIGHT, 1.0F, KaplanLastFall.GRIP, 0.0F));
        return new BossParts.Spec(ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "kaplan"), 2.0F,
                List.copyOf(boxes), List.copyOf(zones), Blocks.BLACKSTONE.defaultBlockState(),
                BossSound.event("entity.kaplan.hit"), BossSound.event("entity.kaplan.part_break"), KaplanLegs::solver);
    }

    static final BossParts.Spec SPEC = spec();

    /**
     * Server, as his phase is set: the layers phase 3 and 4 shed go quietly, hoops and earth (the Fall is the moment, not
     * the shed), and in phase 4 the fire is bare.
     */
    static void shed(BossParts parts, int phase) {
        for (int i = 0; i < LAYERS.size(); i++) {
            if (phase < (i == 0 ? 4 : 3)) continue;
            String layer = LAYERS.get(i);
            parts.shatter(hoop(i), true);
            parts.shatter("earth_" + layer + "_bound", true);
            parts.shatter("earth_" + layer, true);
        }
        if (phase >= 4) parts.shatter("fire_banked", true);
    }

    /** Server: the hold and the grips lie broken until the Grab or the hang makes parts of them. */
    static void rest(BossParts parts) {
        parts.shatter(KaplanHand.HOLD_ZONE, true);
        parts.shatter(KaplanLastFall.GRIP_LEFT, true);
        parts.shatter(KaplanLastFall.GRIP_RIGHT, true);
    }

    /** Server: a zone broke by a blow ({@code onPartBroken}). */
    static void broken(KaplanEntity him, String zone, Vec3 at) {
        if (!(him.level() instanceof ServerLevel level)) return;
        if (zone.equals(KaplanHand.HOLD_ZONE)) { // his hand broken open: whoever it held drops free
            him.hand().freed(level);
            return;
        }
        if (zone.equals(KaplanLastFall.GRIP_LEFT) || zone.equals(KaplanLastFall.GRIP_RIGHT)) { // a hand off the lip
            level.sendParticles(KaplanEntity.FX.get("ember"), at.x, at.y, at.z, 40, 1.0, 0.6, 1.0, 0.15);
            BossSound.play(level, at, "entity.kaplan.roar", 5.0F, 0.6F);
            return;
        }
        for (int i = 0; i < LAYERS.size(); i++) {
            if (!zone.equals(hoop(i))) continue;
            him.parts().shatter("earth_" + LAYERS.get(i) + "_bound", true);
            slab(him, level, at);
            KaplanDrops.drop(him, level, at, KaplanDrops.BELLWOOD_BILLET.get());
            return;
        }
        if (zone.equals("mask")) { // his face bared: the ember eyes flare
            level.sendParticles(KaplanEntity.FX.get("ember"), at.x, at.y, at.z, 30, 0.8, 0.6, 0.8, 0.15);
            BossSound.play(level, at, "entity.kaplan.roar", 4.0F, 0.5F);
        } else if (zone.equals("axe_beard")) {
            level.sendParticles(KaplanEntity.FX.get("lava_spark"), at.x, at.y, at.z, 24, 0.5, 0.5, 0.5, 0.25);
            KaplanDrops.drop(him, level, at, KaplanDrops.KAPLANS_BEARD.get());
        }
    }

    /**
     * A hoop gone: the slab it banded falls from that side onto the deck under it, marked there while it falls. Whoever
     * is under it is set burning ({@link #SLAB_BURN} ticks), and keys within {@link #SLAB_KEYS} take
     * {@link #SLAB_KEY_CUT} of their health.
     */
    private static void slab(KaplanEntity him, ServerLevel level, Vec3 from) {
        if (!him.fighting()) return;
        Vec3 at = new Vec3(from.x, him.arena().walkY(), from.z);
        level.sendParticles(KaplanEntity.FX.get("char_flake"), from.x, from.y, from.z, 40, 1.5, 1.0, 1.5, 0.1);
        him.actors().tells.add(SLAB_FALL, new GroundMark(at, SLAB_HALF, KaplanEntity.FX.get("ember")), () -> {
            AABB under = new AABB(at, at).inflate(SLAB_HALF, 0.0, SLAB_HALF).expandTowards(0.0, 3.0, 0.0);
            for (Player p : level.getEntitiesOfClass(Player.class, under, p -> p.isAlive() && !p.isSpectator())) {
                p.igniteForTicks(SLAB_BURN);
            }
            for (SpanKey k : him.actors().keys(level)) {
                if (k.position().distanceTo(at) <= SLAB_KEYS) k.strike(SLAB_KEY_CUT);
            }
            him.actors().embers.spill(level, at, SLAB_HALF, SLAB_BURN); // burning earth on the deck, 5 by 5
            level.sendParticles(KaplanEntity.FX.get("ember"), at.x, at.y + 0.3, at.z, 60, SLAB_HALF, 0.2, SLAB_HALF, 0.05);
            BossSound.play(level, at, "entity.kaplan.slab_fall", 3.0F, 0.6F);
            BossSound.play(level, at, "entity.kaplan.slab_crumble", 4.0F, 0.5F);
        });
    }
}
