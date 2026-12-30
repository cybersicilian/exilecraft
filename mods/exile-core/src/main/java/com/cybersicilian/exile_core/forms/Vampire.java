package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.world.weather.Sky;
import java.util.function.BiPredicate;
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
 *
 * <p>With Vampirism loaded the form is bridged ({@link Forms#bridge}, compat/vampirism/VampirismForms, #3056): Vampirism
 * keeps the sun, the blood and the bite, so the sun and thirst here stand down, the crouching feed becomes Vampirism's
 * bite, and each of its drinks trains the Vampire skill and answers the feeding perks as a drink here would.
 */
public final class Vampire {
    public static final String FORM = "vampire";
    /** A day (in game ticks) without feeding brings on the thirst. */
    static final long THIRST_TICKS = 24000L;
    /** One drink a second at most. */
    static final long FEED_GAP = 20L;
    static final float FEED_DAMAGE = 4f, FEED_HEAL = 4f;
    static final int SUN_FIRE_SECONDS = 3, THIRST_HOLD_TICKS = 60;
    /** Vampirism's bite, when it keeps the vampire; true when the bite began. */
    private static BiPredicate<ServerPlayer, LivingEntity> modBite;
    /** Listeners notified whenever a vampire feeds (Heartseeker blood charge, #3310). */
    private static final java.util.List<java.util.function.Consumer<ServerPlayer>> FED = new java.util.concurrent.CopyOnWriteArrayList<>();

    private Vampire() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Vampire::onTick);
        NeoForge.EVENT_BUS.addListener(Vampire::onFeed);
    }

    /** Hands the crouching feed to another mod's bite (#3056). */
    public static void biteWith(BiPredicate<ServerPlayer, LivingEntity> bite) { modBite = bite; }

    /** Registers a listener invoked whenever a vampire feeds, via Exile Core or Vampirism (#3310). */
    public static void onFed(java.util.function.Consumer<ServerPlayer> listener) { FED.add(listener); }

    /** Whether open daytime sky reaches this player's eyes, regardless of headgear. */
    public static boolean underSun(ServerPlayer p) {
        Level level = p.level();
        if (!LocalSky.dayAt(level, p.blockPosition()) || Sky.rainingNear(level, p.blockPosition()) || p.isInWaterRainOrBubble()) return false;
        return level.canSeeSky(BlockPos.containing(p.getX(), p.getEyeY(), p.getZ()));
    }

    /**
     * Shroud and Daywalker: bare-headed with {@code vampire.shroud}, or at Vampire 99 ({@link VampireUnlocks#daywalker},
     * #1108), open sun only weakens you instead of burning you.
     */
    public static boolean shrouded(ServerPlayer p) {
        return Forms.has(p, FORM) && p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                && (ExileSkills.has(p, com.cybersicilian.exile_core.skills.VampirePerks.SHROUD) || VampireUnlocks.daywalker(p));
    }

    /** Whether the sun reaches this player to burn them: daytime, clear, open sky, bare-headed and not shrouded. */
    static boolean inSun(ServerPlayer p) {
        if (!underSun(p)) return false;
        if (shrouded(p)) return false;
        return p.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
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
        return !Forms.bridged(FORM) && Forms.has(p, FORM) && Forms.state(p).thirsty(p.level().getGameTime(), THIRST_TICKS);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || Forms.bridged(FORM)
                || p.isCreative() || p.isSpectator()) return;
        boolean saving = com.cybersicilian.exile_core.skills.Overachiever.appetite(p) < 1;
        if (!saving && p.tickCount % 20 != 0 || !Forms.has(p, FORM)) return;
        if (saving) {
            FormState state = Forms.state(p);
            long now = p.level().getGameTime();
            if (now > state.lastFed && !state.thirsty(now - 1, THIRST_TICKS)) state.trainingTicks++;
        }
        if (p.tickCount % 20 != 0) return;
        if (inSun(p)) p.igniteForSeconds(SUN_FIRE_SECONDS);
        else if (underSun(p) && shrouded(p)) p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, THIRST_HOLD_TICKS, 0, true, false));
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
        if (Forms.bridged(FORM) && (modBite == null || !modBite.test(p, target))) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (Forms.bridged(FORM)) return;   // Vampirism's bite has begun; its drinks come back through drankByBite
        feed(p, target);
    }

    /**
     * Another mod's vampire drank from {@code target} (Vampirism's bite, #3056): the Vampire skill trains and the feeding
     * perks answer, at most once a second, and the skill's {@code vampire.feed_heal} heals on top of the mod's blood.
     */
    public static void drankByBite(ServerPlayer p, LivingEntity target) {
        if (!Forms.has(p, FORM)) return;
        FormState s = Forms.state(p);
        long now = p.level().getGameTime();
        if (now - s.lastFed < FEED_GAP) return;
        s.fed(now);
        float heal = FEED_HEAL * (float) ExileSkills.bonus(p, "vampire.feed_heal");
        if (heal > 0) p.heal(heal);
        com.cybersicilian.exile_core.skills.VampirePerks.fed(p, target, FEED_DAMAGE, FEED_HEAL, Vampire::drinkable);
        ActXpTable.award(p, Forms.act("feed"), null, 0);
        for (var l : FED) l.accept(p);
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
        s.fed(now);
        target.hurt(p.damageSources().playerAttack(p), FEED_DAMAGE);
        float heal = FEED_HEAL * (float) (1 + ExileSkills.bonus(p, "vampire.feed_heal"));
        p.heal(heal);
        com.cybersicilian.exile_core.skills.VampirePerks.fed(p, target, FEED_DAMAGE, heal, Vampire::drinkable);   // Hemorrhage, Sanguine Tide, thralls (#2421)
        if (wasThirsty) {   // the thirst's own weakness lifts at once; anything else's runs its course
            p.removeEffect(MobEffects.WEAKNESS);
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        }
        ActXpTable.award(p, Forms.act("feed"), null, 0);
        for (var l : FED) l.accept(p);
        return true;
    }
}
