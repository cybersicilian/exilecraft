package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The wild fauna's monster parts (#2487), each break a verb lost:
 * <ul>
 *   <li><b>Wall skinks</b>: the {@code legs} break, and it can neither climb nor leap; the {@code throat} is a weak
 *   spot, and destroyed, the Gloom Skink has no tongue to snare with.</li>
 *   <li><b>Rootlings</b>: the {@code claws} break, and the Stump Brute cannot heave; a Rootling's bite is halved.</li>
 *   <li><b>Thornbacks</b>: the {@code quills} break, and the curled ball pricks nobody and the Quillcaster has nothing
 *   to throw.</li>
 *   <li><b>Stonewasps</b>: the Warder's {@code plate} lets a twentieth of a blow through and breaks by the blows it
 *   turns; broken, its front is as soft as its back.</li>
 *   <li><b>Ash kites</b>: the {@code wings} break, and it flies at half speed and cannot carry a stone up.</li>
 * </ul>
 * The bodies never break. Each form has its own model ({@code geo/entity/<form>}, {@code tools/textures/mobs.py}), drawn
 * at its scale; a Mender is cut to the Rootling's hitboxes.
 */
public final class WildParts {
    private WildParts() {}

    public static final String BODY = "body", LEGS = "legs", THROAT = "throat", CLAWS = "claws", QUILLS = "quills",
            PLATE = "plate", WINGS = "wings";
    public static final float LEAPER_SCALE = 1.15F, GLOOM_SCALE = 1.5F, BRUTE_SCALE = 2.0F, QUILLCASTER_SCALE = 1.1F,
            GRUB_SCALE = 0.5F, WARDER_SCALE = 1.3F, ASHPICKER_SCALE = 0.5F, BONEBREAKER_SCALE = 1.4F;
    /** How much of a blow the Warder's whole plate lets through. */
    public static final float PLATE_LETS = 0.05F;

    public static final BossParts.Spec WALL_SKINK = skink("wall_skink", 1.0F), CANYON_LEAPER = skink("canyon_leaper", LEAPER_SCALE), GLOOM_SKINK = skink("gloom_skink", GLOOM_SCALE);
    public static final BossParts.Spec ROOTLING = rootling("rootling", 1.0F), STUMP_BRUTE = rootling("stump_brute", BRUTE_SCALE);
    public static final BossParts.Spec THORNBACK = thornback("thornback", 1.0F), QUILLCASTER = thornback("quillcaster", QUILLCASTER_SCALE);
    /** The grub and the spitter carry no plate worth the name: only the Warder's is a zone. */
    public static final BossParts.Spec GRUB = wasp("stonewasp_grub", GRUB_SCALE, false), SPITTER = wasp("stonewasp_spitter", 1.0F, false), WARDER = wasp("stonewasp_warder", WARDER_SCALE, true);
    public static final BossParts.Spec ASHPICKER = kite("ashpicker", ASHPICKER_SCALE), PYRE_KITE = kite("pyre_kite", 1.0F), BONEBREAKER = kite("bonebreaker", BONEBREAKER_SCALE);

    private static BossParts.Spec skink(String form, float scale) {
        return spec(form, scale, List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(LEGS), BossParts.Hitbox.of(THROAT)),
                List.of(body(), BossParts.Zone.breaks(LEGS, 1.0F, 0.25F, 1.0F), BossParts.Zone.weak(THROAT, 1.5F)),
                Blocks.MOSSY_COBBLESTONE.defaultBlockState(), SoundEvents.TURTLE_EGG_CRACK, SoundEvents.TURTLE_EGG_BREAK);
    }

    private static BossParts.Spec rootling(String form, float scale) {
        return spec(form, scale, List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(CLAWS)),
                List.of(body(), BossParts.Zone.breaks(CLAWS, 1.0F, 0.25F, 1.0F)),
                Blocks.ROOTED_DIRT.defaultBlockState(), SoundEvents.ROOTED_DIRT_HIT, SoundEvents.ROOTED_DIRT_BREAK);
    }

    private static BossParts.Spec thornback(String form, float scale) {
        return spec(form, scale, List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(QUILLS)),
                List.of(body(), BossParts.Zone.breaks(QUILLS, 1.0F, 0.3F, 1.0F)),
                Blocks.DEAD_BUSH.defaultBlockState(), SoundEvents.BAMBOO_HIT, SoundEvents.BAMBOO_BREAK);
    }

    /**
     * The Warder's plate is a zone with no hitbox of its own: which blows it turns is decided by where they come
     * from ({@link StonewaspEntity#hurt}), and those land on it through {@code BossParts.hurtAway}.
     */
    private static BossParts.Spec wasp(String form, float scale, boolean plated) {
        return spec(form, scale, List.of(BossParts.Hitbox.of(BODY)),
                plated ? List.of(body(), BossParts.Zone.breaks(PLATE, PLATE_LETS, 0.6F, 1.0F).chips(Blocks.BLACKSTONE.defaultBlockState()))
                        : List.of(body()),
                Blocks.HONEYCOMB_BLOCK.defaultBlockState(), SoundEvents.DEEPSLATE_HIT, SoundEvents.DEEPSLATE_BREAK);
    }

    private static BossParts.Spec kite(String form, float scale) {
        return spec(form, scale, List.of(BossParts.Hitbox.of(BODY), BossParts.Hitbox.of(WINGS)),
                List.of(body(), BossParts.Zone.breaks(WINGS, 1.0F, 0.25F, 1.0F)),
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
