package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import java.util.List;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The wave 2 fauna's monster parts (docs/plans/mob-rosters.md), each break a verb lost:
 * <ul>
 *   <li><b>Pitfiller</b>: the {@code hands} break, and it can bring nothing down.</li>
 *   <li><b>Mirejaws</b>: a Gulpjaw's {@code tongue} breaks and it cannot pull; the Sump Matron's {@code belly} is a
 *   weak spot, the way out for whoever she holds.</li>
 *   <li><b>Reedmare</b>: the {@code mane} breaks, and it lets its rider go.</li>
 *   <li><b>Cairn Warden</b>: the {@code head} is a weak spot.</li>
 *   <li><b>Dronehorn</b>: the {@code antlers} break, and it cannot hum.</li>
 * </ul>
 * The rest have a body and nothing to break. Each form has its own model
 * ({@code geo/entity/<form>}, {@code tools/textures/mobs.py}).
 */
public final class RingParts {
    private RingParts() {}

    public static final String BODY = "body", HANDS = "hands", TONGUE = "tongue", BELLY = "belly", MANE = "mane", HEAD = "head",
            ANTLERS = "antlers";
    public static final float PITFILLER_SCALE = 1.5F, GALLOWS_BIRD_SCALE = 1.6F, STRIX_SCALE = 1.3F, TADSHOAL_SCALE = 0.35F,
            SUMP_MATRON_SCALE = 2.0F, CAIRN_WARDEN_SCALE = 1.3F;

    public static final BossParts.Spec PITFILLER = spec("pitfiller", PITFILLER_SCALE, Blocks.GRAVEL.defaultBlockState(),
            SoundEvents.STONE_HIT, SoundEvents.STONE_BREAK, BossParts.Zone.breaks(HANDS, 1.0F, 0.3F, 1.0F));
    public static final BossParts.Spec GALLOWS_BIRD = bird("gallows_bird", GALLOWS_BIRD_SCALE), STRIX = bird("strix", STRIX_SCALE);
    public static final BossParts.Spec TADSHOAL = spec("tadshoal", TADSHOAL_SCALE, Blocks.SLIME_BLOCK.defaultBlockState(),
            SoundEvents.SLIME_BLOCK_HIT, SoundEvents.SLIME_BLOCK_BREAK);
    public static final BossParts.Spec GULPJAW = spec("gulpjaw", 1.0F, Blocks.SLIME_BLOCK.defaultBlockState(),
            SoundEvents.SLIME_BLOCK_HIT, SoundEvents.SLIME_BLOCK_BREAK, BossParts.Zone.breaks(TONGUE, 1.0F, 0.25F, 1.0F));
    public static final BossParts.Spec SUMP_MATRON = spec("sump_matron", SUMP_MATRON_SCALE, Blocks.SLIME_BLOCK.defaultBlockState(),
            SoundEvents.SLIME_BLOCK_HIT, SoundEvents.SLIME_BLOCK_BREAK, BossParts.Zone.weak(BELLY, 1.5F));
    public static final BossParts.Spec REEDMARE = spec("reedmare", 1.0F, Blocks.MOSS_BLOCK.defaultBlockState(),
            SoundEvents.MOSS_HIT, SoundEvents.MOSS_BREAK, BossParts.Zone.breaks(MANE, 1.0F, 0.25F, 1.0F));
    public static final BossParts.Spec HOOKBURR = spec("hookburr", 1.0F, Blocks.HAY_BLOCK.defaultBlockState(),
            SoundEvents.GRASS_HIT, SoundEvents.GRASS_BREAK);
    public static final BossParts.Spec BARROW_THRALL = spec("barrow_thrall", 1.0F, Blocks.BONE_BLOCK.defaultBlockState(),
            SoundEvents.BONE_BLOCK_HIT, SoundEvents.BONE_BLOCK_BREAK);
    public static final BossParts.Spec CAIRN_WARDEN = spec("cairn_warden", CAIRN_WARDEN_SCALE, Blocks.BONE_BLOCK.defaultBlockState(),
            SoundEvents.BONE_BLOCK_HIT, SoundEvents.BONE_BLOCK_BREAK, BossParts.Zone.weak(HEAD, 1.5F));
    public static final BossParts.Spec FLITTERFANG = spec("flitterfang", 1.0F, Blocks.BROWN_WOOL.defaultBlockState(),
            SoundEvents.WOOL_HIT, SoundEvents.WOOL_BREAK);
    public static final BossParts.Spec DRONEHORN = spec("dronehorn", 1.0F, Blocks.AMETHYST_BLOCK.defaultBlockState(),
            SoundEvents.AMETHYST_BLOCK_HIT, SoundEvents.AMETHYST_BLOCK_BREAK, BossParts.Zone.breaks(ANTLERS, 1.0F, 0.3F, 1.0F));

    private static BossParts.Spec bird(String form, float scale) {
        return spec(form, scale, Blocks.BLACK_WOOL.defaultBlockState(), SoundEvents.WOOL_HIT, SoundEvents.WOOL_BREAK);
    }

    /** A body, and one more zone on the bone of its own name when a form has one. */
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
