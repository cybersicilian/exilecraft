package com.cybersicilian.exile_commons.law.watch;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.character.Folk;
import com.cybersicilian.exile.rules.crime.InmateRules;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownFolk;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The other prisoner (docs/crime/watch.md § The other prisoner; Ian, 2026-12-14: "spawn an NPC prisoner in occupied
 * cells", #1501). While a player serves a sentence in a cell, online and inside it, the cell holds one more prisoner: a
 * townsperson ({@link TownspersonEntity}, drawn by the one character engine) who is on no town's ledger, so the town's
 * head count, beds, shops and day never see them. Used, they talk (and pass on Cellmate's rumour); with Yard Rules
 * they go for whoever strikes their cellmate. When the sentence ends, by any road, or the cell empties, they go.
 *
 * <p>Like a coach stop's carter ({@code world/CoachYard}) they are the town's, so they take no harm. Unlike the carter
 * they are never kept: one that loads from disk is dropped as it loads ({@link #onJoin}), and one stands up again only
 * while its cell is occupied, so a crash, a restart or an unloaded chunk cannot leave a prisoner behind. They are made
 * as townspeople, never as villagers or golems, so {@code VillagerConversion} has nothing to convert.
 */
public final class Inmates {
    /** Persistent data on the prisoner: the cell's floor spot, packed. Its presence marks an inmate. */
    static final String CELL = "exile_commons:inmate_cell";
    /** Doing Time's branch perk (docs/progression/skills-niche-6.md): fellow prisoners side with you in a fight. */
    static final String YARD_RULES = "doing_time.yard_rules";
    private static final int TEND_TICKS = 20;

    /** A cell: its level and the floor spot its prisoners are set down on (two players held together share both). */
    private record Key(String dimension, long inside) {}

    /** The prisoner kept in one cell: its body, how often it has been asked to talk, and whether it died there. */
    private static final class Kept {
        @Nullable UUID body;
        int asked;
        boolean dead;
    }

    private static final Map<Key, Kept> KEPT = new HashMap<>();

    private Inmates() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (e.getServer().getTickCount() % TEND_TICKS == 0) tend(e.getServer());
        });
        NeoForge.EVENT_BUS.addListener(Inmates::onJoin);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Inmates::onInteract);   // before any townsperson's own talk
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Inmates::onInteractAt);
        NeoForge.EVENT_BUS.addListener(Inmates::onAttack);
        NeoForge.EVENT_BUS.addListener(Inmates::onStruck);
        NeoForge.EVENT_BUS.addListener(Inmates::onDeath);
    }

    /** Forgets every cell's prisoner (a server stopped): their bodies are dropped when they next load. */
    static void clear() {
        KEPT.clear();
    }

    static boolean isInmate(Entity e) {
        return e.getPersistentData().contains(CELL);
    }

    private static Key key(WatchData.Sentence s) {
        return new Key(s.dimension, s.inside.asLong());
    }

    // ---- Keeping -----------------------------------------------------------------------------------------------------

    /**
     * Sees to every cell: one that holds a serving player gets its prisoner (once; a dead one is not replaced while
     * the same stay lasts), one that no longer does loses it, and a prisoner lets go of a foe that has left the cell.
     */
    static void tend(MinecraftServer server) {
        WatchData data = WatchData.get(server);
        if (KEPT.isEmpty() && data.sentences().isEmpty()) return;
        Map<Key, WatchData.Sentence> occupied = new HashMap<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p instanceof FakePlayer || !p.isAlive()) continue;
            WatchData.Sentence s = data.sentence(Characters.id(p)).orElse(null);
            boolean inside = s != null && p.level().dimension().location().toString().equals(s.dimension)
                    && s.holds(p.blockPosition());
            if (InmateRules.kept(s != null, true, inside)) occupied.putIfAbsent(key(s), s);
        }
        for (Iterator<Map.Entry<Key, Kept>> it = KEPT.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Key, Kept> e = it.next();
            if (occupied.containsKey(e.getKey())) continue;
            body(server, e.getKey(), e.getValue()).ifPresent(Entity::discard);
            it.remove();
        }
        occupied.forEach((key, s) -> {
            ServerLevel level = level(server, key.dimension());
            if (level == null) return;
            Kept kept = KEPT.computeIfAbsent(key, k -> new Kept());
            Optional<TownspersonEntity> body = body(server, key, kept);
            if (body.isEmpty()) {
                if (!kept.dead) kept.body = stand(level, s).map(Entity::getUUID).orElse(null);
                return;
            }
            LivingEntity foe = body.get().getTarget();
            if (foe != null && !InmateRules.keepsAfter(foe.isAlive(), foe.level() == level,
                    Math.sqrt(foe.distanceToSqr(Vec3.atBottomCenterOf(s.inside))))) {
                body.get().setTarget(null);
            }
        });
    }

    /** The prisoner in {@code s}'s cell, if one stands there now. */
    static Optional<TownspersonEntity> in(ServerLevel level, WatchData.Sentence s) {
        Key key = key(s);
        Kept kept = KEPT.get(key);
        return kept == null ? Optional.empty() : body(level.getServer(), key, kept);
    }

    private static Optional<TownspersonEntity> body(MinecraftServer server, Key key, Kept kept) {
        ServerLevel level = level(server, key.dimension());
        if (level == null || kept.body == null) return Optional.empty();
        return level.getEntity(kept.body) instanceof TownspersonEntity t && t.isAlive() ? Optional.of(t) : Optional.empty();
    }

    @Nullable
    private static ServerLevel level(MinecraftServer server, String dimension) {
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    /**
     * Stands a prisoner up in {@code s}'s cell: one of the keeping town's own kind, in no trade's clothes, on a free
     * floor spot beside the player's. Empty when the cell has no second place to stand or the level refuses the body.
     */
    private static Optional<TownspersonEntity> stand(ServerLevel level, WatchData.Sentence s) {
        Optional<BlockPos> spot = spot(level, s);
        if (spot.isEmpty()) return Optional.empty();
        TownspersonEntity inmate = CommonsRegistries.TOWNSPERSON.get().create(level);
        if (inmate == null) return Optional.empty();
        BlockPos at = spot.get();
        inmate.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360f, 0);
        SettlementData.get(level.getServer()).town(s.keeper).ifPresent(town -> {
            inmate.setVillage(town.village);
            inmate.setSpecies(Folk.next(TownFolk.mix(level.getServer(), town), Map.of()));
        });
        inmate.setCustomName(Component.translatableWithFallback("exile_commons.watch.inmate", "Prisoner"));
        inmate.getPersistentData().putLong(CELL, s.inside.asLong());
        inmate.setInvulnerable(true);
        inmate.restrictTo(s.inside, InmateRules.ROAM);   // no home, so no day of their own: they keep to the cell
        if (inmate.getNavigation() instanceof GroundPathNavigation walk) walk.setCanOpenDoors(false);
        inmate.goalSelector.addGoal(0, new MeleeAttackGoal(inmate, 0.8, true));   // idle until Yard Rules names a foe
        return level.addFreshEntity(inmate) ? Optional.of(inmate) : Optional.empty();
    }

    /** A free floor spot in the cell other than the player's own, nearest it. */
    private static Optional<BlockPos> spot(ServerLevel level, WatchData.Sentence s) {
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(s.min, s.max)) {
            if (p.equals(s.inside) || !level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()
                    || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
            if (best == null || p.distSqr(s.inside) < best.distSqr(s.inside)) best = p.immutable();
        }
        return Optional.ofNullable(best);
    }

    // ---- Talk and the yard -------------------------------------------------------------------------------------------

    /**
     * Using the prisoner: a cellmate with Doing Time's Cellmate who hasn't had this sentence's rumour gets it now
     * ({@link Jail#rumour}); anyone else gets the next of the prisoner's own lines.
     */
    static void talk(ServerPlayer p, TownspersonEntity inmate) {
        ServerLevel level = p.serverLevel();
        long cell = inmate.getPersistentData().getLong(CELL);
        WatchData.Sentence s = WatchData.get(level.getServer()).sentence(Characters.id(p))
                .filter(o -> o.inside.asLong() == cell && o.dimension.equals(level.dimension().location().toString()))
                .orElse(null);
        if (s != null && Jail.rumour(p, s)) return;
        Kept kept = KEPT.get(new Key(level.dimension().location().toString(), cell));
        int asked = kept == null ? 0 : kept.asked++;
        Cue.say(inmate, Component.translatable("exile_commons.watch.inmate.say." + InmateRules.line(cell, asked)));
    }

    /**
     * Yard Rules: {@code p}, struck by {@code striker} while serving in their cell, has the cell's prisoner go for the
     * striker. True when the prisoner took their side.
     */
    static boolean side(ServerPlayer p, LivingEntity striker) {
        ServerLevel level = p.serverLevel();
        WatchData data = WatchData.get(level.getServer());
        WatchData.Sentence s = data.sentence(Characters.id(p)).orElse(null);
        if (s == null || !level.dimension().location().toString().equals(s.dimension) || !s.holds(p.blockPosition())) return false;
        TownspersonEntity inmate = in(level, s).orElse(null);
        if (inmate == null) return false;
        boolean yardMate = striker instanceof ServerPlayer o && ExileSkills.has(o, YARD_RULES)
                && data.sentence(Characters.id(o)).filter(os -> key(os).equals(key(s)) && os.holds(o.blockPosition())).isPresent();
        if (!InmateRules.sides(true, ExileSkills.has(p, YARD_RULES), striker == inmate || striker == p, yardMate)) return false;
        inmate.setTarget(striker);
        ExileXp.awardFirst(p, Skill.named("doing_time"), 5.0, "yard_rules");
        return true;
    }

    // ---- Events ------------------------------------------------------------------------------------------------------

    /** A prisoner is never kept: one saved by a stop or a crash is dropped as it loads. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() && !e.getLevel().isClientSide() && isInmate(e.getEntity())) e.setCanceled(true);
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (!isInmate(e.getTarget())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getHand() == InteractionHand.MAIN_HAND && e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)
                && e.getTarget() instanceof TownspersonEntity inmate) {
            talk(p, inmate);
        }
    }

    private static void onInteractAt(PlayerInteractEvent.EntityInteractSpecific e) {
        if (!isInmate(e.getTarget())) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** The town's prisoner takes no harm from a hand, as its carter takes none. */
    private static void onAttack(AttackEntityEvent e) {
        if (isInmate(e.getTarget())) e.setCanceled(true);
    }

    private static void onStruck(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || e.getNewDamage() <= 0f) return;
        if (e.getSource().getEntity() instanceof LivingEntity striker) side(p, striker);
    }

    /** A prisoner killed outright (a command, a creative hand) is not replaced while the same stay lasts. */
    private static void onDeath(LivingDeathEvent e) {
        if (!isInmate(e.getEntity())) return;
        UUID id = e.getEntity().getUUID();
        for (Kept k : KEPT.values()) if (id.equals(k.body)) k.dead = true;
    }
}
