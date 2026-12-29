package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Exploration's perks on studied creatures (#2421). A creature is studied once its bestiary page has reached stage
 * {@value #STUDIED} ({@link Bestiary#stage}); bosses ({@code #c:bosses}) answer to neither perk.
 * <ul>
 *   <li><b>Monster Lore</b>: a studied creature that has you as its target gives its next attack away. When it closes to
 *       striking reach, or starts to draw a bow or charge a crossbow, a flash of sparks over it and a click show you
 *       (and only you) it is about to strike. Once a creature has shown it, it shows again after
 *       {@value #TELL_REST} ticks.</li>
 *   <li><b>Calls and Lures</b>: blow a goat horn (the call) and the nearest studied creature within
 *       {@value #LURE_RADIUS} blocks comes to you, walking to where you are for up to {@value #LURE_TICKS} ticks.</li>
 * </ul>
 */
public final class LorePerks {
    public static final String MONSTER_LORE = "exploration.monster_lore", CALLS_AND_LURES = "exploration.calls_and_lures";
    /** The bestiary stage at which a creature counts as studied. */
    static final int STUDIED = 1;
    /** Monster Lore: ticks between looks, how far round the player, and the rest between one creature's tells. */
    static final int TELL_EVERY = 4, TELL_RADIUS = 24, TELL_REST = 30;
    /** Calls and Lures: how far the call carries, how long the creature keeps coming, how often it is re-sent, its pace. */
    static final int LURE_RADIUS = 48, LURE_TICKS = 300, LURE_RESEND = 20;
    static final double LURE_SPEED = 1.1, ARRIVED = 3;

    /** Monster Lore: when each creature last gave its attack away (game time). Weak: a creature gone is forgotten. */
    private static final Map<Mob, Long> TOLD = new WeakHashMap<>();
    /** Calls and Lures: each lured creature, keyed by its id, with who called it and until when. */
    private static final Map<UUID, Lure> LURED = new HashMap<>();

    private record Lure(Mob mob, UUID caller, long until) {}

    private LorePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(LorePerks::onTick);
        NeoForge.EVENT_BUS.addListener(LorePerks::onHorn);
        NeoForge.EVENT_BUS.addListener(LorePerks::onServerTick);
    }

    static boolean studied(ServerPlayer p, Mob mob) {
        return !mob.getType().is(Tags.EntityTypes.BOSSES) && Bestiary.stage(p, BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType())) >= STUDIED;
    }

    // ---- Monster Lore ----

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % TELL_EVERY != 0 || !NicheActs.real(p)) return;
        if (!ExileSkills.has(p, MONSTER_LORE)) return;
        ServerLevel level = p.serverLevel();
        var hunters = level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(TELL_RADIUS), m -> m.isAlive() && m.getTarget() == p);
        if (hunters.isEmpty()) return;
        long now = level.getGameTime();
        for (Mob mob : hunters) {
            if (!(mob.isWithinMeleeAttackRange(p) || mob.isUsingItem())) continue;
            Long last = TOLD.get(mob);
            if (last != null && now - last < TELL_REST || !studied(p, mob)) continue;
            TOLD.put(mob, now);
            Vec3 over = mob.getEyePosition().add(0, 0.5, 0);
            level.sendParticles(p, ParticleTypes.CRIT, false, over.x, over.y, over.z, 10, 0.25, 0.15, 0.25, 0.05);
            p.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.HOSTILE, 0.8F, 1.6F);
        }
    }

    // ---- Calls and Lures ----

    /** The horn sounds (vanilla plays it); the nearest studied creature in earshot starts toward the caller. */
    private static void onHorn(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !e.getItemStack().is(Items.GOAT_HORN)
                || p.getCooldowns().isOnCooldown(Items.GOAT_HORN) || !ExileSkills.has(p, CALLS_AND_LURES)) return;
        ServerLevel level = p.serverLevel();
        level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(LURE_RADIUS), m -> m.isAlive() && !m.isPassenger() && studied(p, m))
                .stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(p)))
                .ifPresent(mob -> {
                    LURED.put(mob.getUUID(), new Lure(mob, p.getUUID(), level.getGameTime() + LURE_TICKS));
                    send(mob, p);
                    level.sendParticles(p, ParticleTypes.NOTE, true, mob.getX(), mob.getEyeY() + 0.6, mob.getZ(), 3, 0.3, 0.2, 0.3, 1);
                });
    }

    /** Lured creatures are sent on again now and then, since their own goals pull them off the path. */
    private static void onServerTick(ServerTickEvent.Post e) {
        if (LURED.isEmpty()) return;
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % LURE_RESEND != 0) return;
        for (Iterator<Lure> it = LURED.values().iterator(); it.hasNext(); ) {
            Lure lure = it.next();
            ServerPlayer caller = server.getPlayerList().getPlayer(lure.caller());
            Mob mob = lure.mob();
            if (caller == null || !mob.isAlive() || mob.level() != caller.level() || mob.level().getGameTime() > lure.until()
                    || mob.distanceToSqr(caller) < ARRIVED * ARRIVED) {
                it.remove();
                continue;
            }
            send(mob, caller);
        }
    }

    private static void send(Mob mob, ServerPlayer to) {
        mob.getNavigation().moveTo(to.getX(), to.getY(), to.getZ(), LURE_SPEED);
    }
}
