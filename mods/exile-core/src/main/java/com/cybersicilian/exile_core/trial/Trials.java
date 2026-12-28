package com.cybersicilian.exile_core.trial;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Boss trials (docs/bosses/trials.md): an operator tool for playing a boss in survival with any gear and skills, unable
 * to die, while {@link FightLog} records how hard it was. A player's two switches live in their persistent data:
 * <b>immortal</b> (a death is cancelled and counted: they stand up whole, harmful effects and fire gone) and
 * <b>record</b> (the boss fights they trade blows in are logged). {@code /exile trial on} sets both
 * ({@link TrialCommands}). Everything else a fight feels like stays real: limb damage, hunger, knockback, the boss's
 * finishers. {@code /kill} still kills. A recording player's ordinary fights are tallied too ({@link MobTally}, #2477).
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class Trials {
    private static final String TAG = "exile_core.trial";

    private Trials() {}

    private static CompoundTag state(Player p) {
        CompoundTag data = p.getPersistentData();
        if (!data.contains(TAG, Tag.TAG_COMPOUND)) data.put(TAG, new CompoundTag());
        return data.getCompound(TAG);
    }

    private static boolean flag(Player p, String key) {
        return p.getPersistentData().getCompound(TAG).getBoolean(key);
    }

    public static boolean immortal(Player p) {
        return flag(p, "immortal");
    }

    public static boolean recording(Player p) {
        return flag(p, "record");
    }

    static void setImmortal(Player p, boolean on) {
        state(p).putBoolean("immortal", on);
    }

    static void setRecording(Player p, boolean on) {
        state(p).putBoolean("record", on);
    }

    static boolean backedUp(Player p) {
        return flag(p, "backed_up");
    }

    static void setBackedUp(Player p, boolean on) {
        state(p).putBoolean("backed_up", on);
    }

    static int averted(Player p) {
        return p.getPersistentData().getCompound(TAG).getInt("averted");
    }

    /** Sets a player on their feet as a fresh life: every part whole, no fire, no harmful effect. */
    static void revive(ServerPlayer p) {
        ExileBody.keepAlive(p, p.getMaxHealth());
        ExileBody.restore(p, 10_000F);
        p.setHealth(p.getMaxHealth());
        p.clearFire();
        p.setTicksFrozen(0);
        List<Holder<MobEffect>> harmful = p.getActiveEffects().stream().map(MobEffectInstance::getEffect)
                .filter(e -> e.value().getCategory() == MobEffectCategory.HARMFUL).toList();
        harmful.forEach(p::removeEffect);
    }

    // ---- events --------------------------------------------------------------------------------------------------

    /** First of all: an immortal player's death is cancelled, counted and undone (not {@code /kill}). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void cheatDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !immortal(p) || p.isSpectator()) return;
        DamageSource src = event.getSource();
        if (src.is(DamageTypes.GENERIC_KILL)) return;
        event.setCanceled(true);
        FightLog.fell(p, src, false);
        MobTally.died(p, src);   // an averted death counts as a death to the creature
        revive(p);
        if (src.is(DamageTypes.FELL_OUT_OF_WORLD)) {
            LivingEntity boss = FightLog.bossOf(p);
            ServerLevel level = p.serverLevel();
            BlockPos at = boss != null && boss.level() == level ? boss.blockPosition().above(2) : level.getSharedSpawnPos();
            p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p.getYRot(), p.getXRot());
            p.fallDistance = 0;
        }
        int n = averted(p) + 1;
        state(p).putInt("averted", n);
        Cue.no(p, Why.DONE);   // death refused: the knock at their hands; the count shows on the trial screen (TrialView)
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void died(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide) return;
        FightLog.died(event.getEntity(), event.getSource());
        MobTally.died(event.getEntity(), event.getSource());
    }

    /** Last of all, so the size is what every other mod left: First Aid takes a player's hit over from here. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void incoming(LivingIncomingDamageEvent event) {
        if (event.getAmount() > 0 && event.getEntity() instanceof ServerPlayer p) {
            FightLog.incoming(p, event.getSource(), event.getAmount());
            MobTally.taken(p, event.getSource(), event.getAmount());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void dealt(LivingDamageEvent.Post event) {
        if (event.getNewDamage() > 0 && !event.getEntity().level().isClientSide && !(event.getEntity() instanceof Player)) {
            FightLog.dealt(event.getEntity(), event.getSource(), event.getNewDamage());
            MobTally.dealt(event.getEntity(), event.getSource(), event.getNewDamage());
        }
    }

    @SubscribeEvent
    public static void healed(LivingHealEvent event) {
        if (event.getAmount() > 0 && !event.getEntity().level().isClientSide) FightLog.healed(event.getEntity(), event.getAmount());
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide()) FightLog.spawned(event.getEntity());
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        FightLog.tick(event.getServer());
        MobTally.tick(event.getServer());
        BossCallCommand.tick(event.getServer());
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        FightLog.closeAll("server_stopped");
        MobTally.write(event.getServer());
        BossCallCommand.reset();
    }

    /** The switches outlive a real death (a recording player who is not immortal). */
    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        CompoundTag old = event.getOriginal().getPersistentData().getCompound(TAG);
        if (!old.isEmpty()) event.getEntity().getPersistentData().put(TAG, old.copy());
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        TrialCommands.register(event.getDispatcher());
        BossCallCommand.register(event.getDispatcher());
    }
}
