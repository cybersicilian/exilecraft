package org.thecelestialworkshop.celestisynth.common.registry;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.thecelestialworkshop.celestisynth.Celestisynth;
import org.thecelestialworkshop.celestisynth.api.animation.player.PlayerAnimationContainer;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Celestisynth's player animations. Upstream kept them in a custom registry; the port keeps a fixed table, since
 * nothing else adds to it. The files live in {@code assets/celestisynth/player_animations/}, so any mod (Better Combat,
 * Exile Core techniques) can play them as {@code celestisynth:cs_*}.
 */
public final class CSPlayerAnimations {
    private static final Map<ResourceLocation, PlayerAnimationContainer> BY_ID = new LinkedHashMap<>();

    public static final PlayerAnimationContainer CLEAR = addAnimation("cs_clear");
    public static final PlayerAnimationContainer ANIM_SOLARIS_SPIN = addAnimation("cs_solaris_spin");
    public static final PlayerAnimationContainer ANIM_CRESCENTIA_STRIKE = addAnimation("cs_crescentia_strike");
    public static final PlayerAnimationContainer ANIM_CRESCENTIA_THROW = addAnimation("cs_crescentia_throw");
    public static final PlayerAnimationContainer ANIM_BREEZEBREAKER_NORMAL_SINGLE = addAnimation("cs_breezebreaker_normal_single");
    public static final PlayerAnimationContainer ANIM_BREEZEBREAKER_NORMAL_DOUBLE = addAnimation("cs_breezebreaker_normal_double");
    public static final PlayerAnimationContainer ANIM_BREEZEBREAKER_SHIFT_RIGHT = addAnimation("cs_breezebreaker_shift_right");
    public static final PlayerAnimationContainer ANIM_BREEZEBREAKER_SHIFT_LEFT = addAnimation("cs_breezebreaker_shift_left");
    public static final PlayerAnimationContainer ANIM_BREEZEBREAKER_JUMP = addAnimation("cs_breezebreaker_jump");
    public static final PlayerAnimationContainer ANIM_BREEZEBREAKER_JUMP_ATTACK = addAnimation("cs_breezebreaker_jump_attack");
    public static final PlayerAnimationContainer ANIM_BREEZEBREAKER_SPRINT_ATTACK = addAnimation("cs_breezebreaker_sprint_attack");
    public static final PlayerAnimationContainer ANIM_POLTERGEIST_SMASH = addAnimation("cs_poltergeist_smash");
    public static final PlayerAnimationContainer ANIM_POLTERGEIST_RETREAT = addAnimation("cs_poltergeist_retreat");
    public static final PlayerAnimationContainer ANIM_AQUAFLORA_PIERCE_RIGHT = addAnimation("cs_aquaflora_pierce_right");
    public static final PlayerAnimationContainer ANIM_AQUAFLORA_BASH = addAnimation("cs_aquaflora_bash");
    public static final PlayerAnimationContainer ANIM_AQUAFLORA_ASSASSINATE = addAnimation("cs_aquaflora_assassinate");
    public static final PlayerAnimationContainer ANIM_RAINFALL_AIM_LEFT = addAnimation("cs_rainfall_aim_left");
    public static final PlayerAnimationContainer ANIM_RAINFALL_AIM_RIGHT = addAnimation("cs_rainfall_aim_right");
    public static final PlayerAnimationContainer ANIM_FROSTBOUND_TRIPLE_SLASH = addAnimation("cs_frostbound_triple_slash");
    public static final PlayerAnimationContainer ANIM_FROSTBOUND_CRYOGENESIS = addAnimation("cs_frostbound_cryogenesis");
    public static final PlayerAnimationContainer ANIM_KERES_CHARGE = addAnimation("cs_keres_charge");
    public static final PlayerAnimationContainer ANIM_KERES_SMASH = addAnimation("cs_keres_smash");
    public static final PlayerAnimationContainer ANIM_KERES_SLASH = addAnimation("cs_keres_slash");
    public static final PlayerAnimationContainer ANIM_KERES_SLASH_1 = addAnimation("cs_keres_slash_1");
    public static final PlayerAnimationContainer ANIM_KERES_SLASH_2 = addAnimation("cs_keres_slash_2");
    public static final PlayerAnimationContainer ANIM_KERES_REND = addAnimation("cs_keres_rend");

    private CSPlayerAnimations() {
    }

    public static PlayerAnimationContainer addAnimation(String id) {
        ResourceLocation rl = Celestisynth.prefix(id);
        PlayerAnimationContainer container = new PlayerAnimationContainer(rl);
        BY_ID.put(rl, container);
        return container;
    }

    public static @Nullable PlayerAnimationContainer byId(ResourceLocation id) {
        return BY_ID.get(id);
    }
}
