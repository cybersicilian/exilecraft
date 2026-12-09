package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Hugging's and Licking's perks (#2421). A hug and a lick are {@link NicheActs}' (sneak-use with an empty hand, on a
 * player or a block); it calls {@link #hugged} and {@link #licked}. The rest are sneak-uses of their own:
 * <ul>
 *   <li><b>Pep Talk</b>: a hug refills your friend's stamina.</li>
 *   <li><b>Long Embrace</b>: a hug given after standing still two seconds knits your friend's hurts by two hearts.</li>
 *   <li><b>Shoulder to Cry On</b>: a hug clears your friend's fear and, with First Aid, numbs their wound pain for a
 *       minute (its morphine).</li>
 *   <li><b>Bear Hug</b>: sneak-use an empty hand on a foe (not a boss) and you hold it two seconds (once every ten).</li>
 *   <li><b>Frozen Pole</b>: lick ice and you stick fast three seconds: you can't move, and nothing can knock you back.</li>
 *   <li><b>Lick Your Wounds</b>: any lick stops a cut bleeding.</li>
 *   <li><b>Toad Lick</b>: sneak-use an empty hand on a frog for a ten-second vision in which hostiles within 32 blocks
 *       glow (once a minute).</li>
 *   <li><b>Tastes Like Victory</b>: within ten seconds of a kill, sneak-use your melee weapon in the air to lick it;
 *       your next melee hit lands as a critical (half again).</li>
 * </ul>
 */
public final class HugLickPerks {
    public static final String PEP_TALK = "hugging.pep_talk", LONG_EMBRACE = "hugging.long_embrace",
            SHOULDER = "hugging.shoulder_to_cry_on", BEAR_HUG = "hugging.bear_hug", FROZEN_POLE = "licking.frozen_pole",
            LICK_WOUNDS = "licking.lick_your_wounds", TOAD_LICK = "licking.toad_lick", VICTORY = "licking.tastes_like_victory";
    static final int HOLD = 40, HOLD_EVERY = 200, STUCK = 60, VISION = 200, VISION_EVERY = 1200, AFTER_KILL = 200, NUMB = 1200;
    static final float EMBRACE_KNIT = 4F, CRIT = 1.5F;
    static final double VISION_RANGE = 32;
    private static final String STUCK_UNTIL = "exile_frozen_pole", KILLED_AT = "exile_last_kill", PRIMED = "exile_victory_lick";
    private static final ResourceLocation MORPHINE = ResourceLocation.fromNamespaceAndPath("firstaid", "morphine");

    private HugLickPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HugLickPerks::onUseEntity);
        NeoForge.EVENT_BUS.addListener(HugLickPerks::onUseItem);
        NeoForge.EVENT_BUS.addListener(HugLickPerks::onKill);
        NeoForge.EVENT_BUS.addListener(HugLickPerks::onHit);
        NeoForge.EVENT_BUS.addListener(HugLickPerks::onKnockback);
    }

    /** A hug given (NicheActs, once an hour for each friend). */
    public static void hugged(ServerPlayer p, ServerPlayer friend) {
        if (ExileSkills.has(p, PEP_TALK)) Stamina.refill(friend);
        if (StillnessPerks.stillTicks(p) >= 40 && ExileSkills.has(p, LONG_EMBRACE)) ExileBody.knit(friend, EMBRACE_KNIT);
        if (ExileSkills.has(p, SHOULDER)) {
            clear(friend, "fear");
            BuiltInRegistries.MOB_EFFECT.getHolder(MORPHINE).ifPresent(h -> friend.addEffect(new MobEffectInstance(h, NUMB, 0)));
        }
    }

    /** A lick given (NicheActs, rationed there). */
    public static void licked(ServerPlayer p, BlockState state) {
        if (ExileSkills.has(p, LICK_WOUNDS)) clear(p, "bleeding");
        if (state.is(BlockTags.ICE) && ExileSkills.has(p, FROZEN_POLE)) {
            p.getPersistentData().putLong(STUCK_UNTIL, p.level().getGameTime() + STUCK);
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STUCK, 9, false, true));
            p.level().playSound(null, p.blockPosition(), SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 1.0F, 1.6F);
        }
    }

    /** Takes off every effect whose id ends in {@code tail}. */
    private static void clear(LivingEntity who, String tail) {
        List<MobEffectInstance> off = new ArrayList<>();
        for (MobEffectInstance fx : who.getActiveEffects()) {
            if (fx.getEffect().unwrapKey().map(k -> k.location().getPath().endsWith(tail)).orElse(false)) off.add(fx);
        }
        for (MobEffectInstance fx : off) who.removeEffect(fx.getEffect());
    }

    /** Bear Hug and Toad Lick. */
    private static void onUseEntity(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || !e.getItemStack().isEmpty() || !NicheActs.real(p)) return;
        Entity target = e.getTarget();
        if (target instanceof Mob foe && foe instanceof Enemy && !foe.getType().is(Tags.EntityTypes.BOSSES)
                && ExileSkills.has(p, BEAR_HUG) && NicheActs.rationed(p, "bear_hug", HOLD_EVERY)) {
            foe.getNavigation().stop();
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, HOLD, 9), p);
            foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, HOLD, 9), p);
            p.level().playSound(null, foe.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
        } else if (frog(target) && ExileSkills.has(p, TOAD_LICK) && NicheActs.rationed(p, "toad_lick", VISION_EVERY)) {
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, VISION / 2, 0, false, false));
            for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(VISION_RANGE), m -> m instanceof Enemy && m.isAlive())) {
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, VISION, 0, false, false));
            }
        }
    }

    private static boolean frog(Entity e) {
        return e instanceof net.minecraft.world.entity.animal.frog.Frog
                || BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().endsWith("frog");
    }

    /** Tastes Like Victory: the lick itself. */
    private static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || e.getHand() != InteractionHand.MAIN_HAND
                || CombatEvents.classOf(e.getItemStack()) != Skill.WARRIOR) return;
        var data = p.getPersistentData();
        if (!data.contains(KILLED_AT) || p.level().getGameTime() - data.getLong(KILLED_AT) > AFTER_KILL || !ExileSkills.has(p, VICTORY)) return;
        data.remove(KILLED_AT);
        data.putBoolean(PRIMED, true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    private static void onKill(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p) {
            p.getPersistentData().putLong(KILLED_AT, p.level().getGameTime());
        }
    }

    /** Tastes Like Victory: the primed blow. */
    private static void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p || e.getEntity() == p) return;
        var data = p.getPersistentData();
        if (!data.getBoolean(PRIMED)) return;
        data.remove(PRIMED);
        e.setAmount(e.getAmount() * CRIT);
        p.level().playSound(null, e.getEntity().blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Frozen Pole: nothing moves you while you're stuck. */
    private static void onKnockback(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.getPersistentData().contains(STUCK_UNTIL)
                && p.level().getGameTime() < p.getPersistentData().getLong(STUCK_UNTIL)) {
            e.setCanceled(true);
        }
    }
}
