package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.sky.LocalSky;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The vampire: taken by choice, from the Sanguine draught, and lifted by the Dawn draught (data:
 * {@code exile/forms/vampire.json}). Like the lich it has no bodily needs, and it pays for that twice. Its verb is to
 * feed: crouch and use an empty hand on a living creature (not a player, not the undead) to drink from it, which hurts
 * the creature and heals the vampire by {@code vampire.feed_heal} more. A day without feeding leaves it weak and slow
 * until it feeds. And the sun burns it: bareheaded under an open daytime sky, it catches fire.
 */
public final class Vampire {
    public static final String FORM = "vampire";
    /** A day (in game ticks) without feeding brings on the thirst. */
    static final long THIRST_TICKS = 24000L;
    /** One drink a second at most. */
    static final long FEED_GAP = 20L;
    static final float FEED_DAMAGE = 4f, FEED_HEAL = 4f;
    static final int SUN_FIRE_SECONDS = 3, THIRST_HOLD_TICKS = 60;

    private Vampire() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Vampire::onTick);
        NeoForge.EVENT_BUS.addListener(Vampire::onFeed);
    }

    /** Whether the sun reaches this player: daytime, clear, an open sky above their head, nothing on it. */
    static boolean inSun(ServerPlayer p) {
        Level level = p.level();
        if (!LocalSky.dayAt(level, p.blockPosition()) || level.isRaining() || p.isInWaterRainOrBubble()) return false;
        if (!p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) return false;
        return level.canSeeSky(BlockPos.containing(p.getX(), p.getEyeY(), p.getZ()));
    }

    /** Whether the sun is burning this vampire now, where anyone near can see it (Legends' prejudice, #3058). */
    public static boolean burning(ServerPlayer p) {
        return Forms.has(p, FORM) && !p.isCreative() && !p.isSpectator() && inSun(p);
    }

    /** Whether this vampire drank within the last {@code ticks} (Legends' prejudice: feeding seen, #3058). */
    public static boolean fedWithin(ServerPlayer p, long ticks) {
        return Forms.has(p, FORM) && p.level().getGameTime() - Forms.state(p).lastFed < ticks;
    }

    /** Whether the vampire has gone a day without feeding. */
    public static boolean thirsty(ServerPlayer p) {
        return Forms.has(p, FORM) && p.level().getGameTime() - Forms.state(p).lastFed > THIRST_TICKS;
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || p.tickCount % 20 != 0) return;
        if (!Forms.has(p, FORM) || p.isCreative() || p.isSpectator()) return;
        if (inSun(p)) p.igniteForSeconds(SUN_FIRE_SECONDS);
        if (thirsty(p)) {
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, THIRST_HOLD_TICKS, 0, true, true));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, THIRST_HOLD_TICKS, 0, true, true));
        }
    }

    /** Whether this vampire may drink from {@code target}: a living creature that has blood (no players, no undead). */
    public static boolean drinkable(LivingEntity target) {
        return target.isAlive() && !(target instanceof Player) && !target.getType().is(EntityTypeTags.UNDEAD);
    }

    private static void onFeed(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (!p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || !Forms.has(p, FORM)) return;
        if (!(e.getTarget() instanceof LivingEntity target) || !drinkable(target)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        feed(p, target);
    }

    /**
     * A vampire drinks from {@code target}, at most once a second: it is hurt, the vampire healed, the thirst slaked.
     * Also Crimson Lash's drink from afar (#2421). False when it was too soon or not drinkable.
     */
    public static boolean feed(ServerPlayer p, LivingEntity target) {
        if (!Forms.has(p, FORM) || !drinkable(target)) return false;
        FormState s = Forms.state(p);
        long now = p.level().getGameTime();
        if (now - s.lastFed < FEED_GAP) return false;
        boolean wasThirsty = thirsty(p);
        s.lastFed = now;
        target.hurt(p.damageSources().playerAttack(p), FEED_DAMAGE);
        float heal = FEED_HEAL * (float) (1 + ExileSkills.bonus(p, "vampire.feed_heal"));
        p.heal(heal);
        com.cybersicilian.exile_core.skills.VampirePerks.fed(p, target, FEED_DAMAGE, heal, Vampire::drinkable);   // Hemorrhage, Sanguine Tide, thralls (#2421)
        if (wasThirsty) {   // the thirst's own weakness lifts at once; anything else's runs its course
            p.removeEffect(MobEffects.WEAKNESS);
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        }
        ActXpTable.award(p, Forms.act("feed"), null, 0);
        return true;
    }
}
