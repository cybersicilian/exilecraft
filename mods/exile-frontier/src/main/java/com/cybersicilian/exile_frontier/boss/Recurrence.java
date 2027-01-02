package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.Tempered;
import com.cybersicilian.exile.rules.boss.RecurrenceTrials;
import com.cybersicilian.exile_frontier.boss.cannon.CannonTrials;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_frontier.boss.archon.ArchonEntity;
import com.cybersicilian.exile_frontier.boss.archon.ArchonKeyItem;
import com.cybersicilian.exile_frontier.boss.archon.ArchonRegistry;
import com.cybersicilian.exile_frontier.boss.cannon.CannonChargers;
import com.cybersicilian.exile_frontier.boss.cannon.CannonData;
import com.cybersicilian.exile_frontier.boss.cannon.CannonRegistry;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackEngineEntity;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackPiers;
import com.cybersicilian.exile_frontier.foundry.ColdRoom;
import com.cybersicilian.exile_frontier.foundry.CryoWake;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.mojang.brigadier.CommandDispatcher;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The Recurrence, Act 10's post-finale tier (#182): the pack's boss rush. Every boss on the ladder, in ladder order, back to back, at
 * one arena. The run holds the night and a thunderstorm while it lasts, so the bosses that need them (the Tolling
 * Ring, the Gale Orrery) stay. Bosses called by the Recurrence drop nothing; the reward is at the end.
 *
 * <p>Each death is an Iteration as usual (you wake in your pod and walk back), and the third death among the
 * group ends the run. A group that clears it learns <b>Recall</b>: {@code /recall} steps you back into your own
 * cryopod at will, from anywhere, once every {@link #RECALL_COOLDOWN} ticks. A new verb, not a number.
 *
 * <p>A run starts at the Stellar Cannon (#1114): once the Archon has fallen and his Key has set the Wake Hall's pods
 * to the Recurrence ({@link ArchonKeyItem}, #3224), a Starseed set in one of the crown's woken, empty chargers starts it, and the run is fought on the Kneeling Ring at the Cannon's foot, due east of the
 * bore ({@link #loadStarseed}). A run that is lost, abandoned or stopped gives the Starseed back at the arena; a run
 * that is won spends it, so a second Recurrence takes a second Starseed. An operator can still start one with
 * {@code /recurrence start}, and that run's arena is where they stand (it wants open sky).
 *
 * <p>A rung whose boss has a returned form is fought in that form ({@link #returned}): the Mossback Engine's rung is
 * the Starborn Mossback Engine, with its Lodestar (Ian, 2026-12-14). Its broken legs still drop no Starborn Plate.
 *
 * <p>A rung whose verb needs its home ground brings it along (#2950): the Regent stamps its flues, the Mossback Engine
 * stands the shrine's four piers ({@link MossbackPiers}), and the Splinter Matriarch strings her web on crystal posts
 * of her own where no wall is near. Props the Recurrence stands are {@link FightBlocks}: what stood there is noted
 * first and put back when the rung falls or the run ends.
 *
 * <p>The last rung is the Archon (#3224, docs/bosses/22-archon.md § Build plan). His fight needs his lanes and pods, so
 * for that rung the group wakes in the Cold Room's wall pods, with no Iteration added, and he steps out of the twelfth
 * pod again ({@link #summonArchon}). The rung is left out in a world where he has not fallen yet (an operator's run).
 */
public final class Recurrence extends SavedData {
    private static final String NAME = "exile_frontier_recurrence";
    /** Marks a boss the Recurrence called, so it drops nothing. */
    public static final String TAG = "exile_frontier.recurrence";
    /** One raw charge per clear. Tinkers melts it before the ingot can be cast. */
    public static final ResourceLocation INFINITE_POTENTIAL = CannonRegistry.INFINITE_POTENTIAL.getId();
    /**
     * The Starseed (#1114): Re:Avaritia's Infinity Catalyst under the pack's name, fused from one singularity of
     * every pack metal. By id, since Re:Avaritia is not a dependency of this mod.
     */
    public static final ResourceLocation STARSEED = ResourceLocation.fromNamespaceAndPath("avaritia", "infinity_catalyst");
    /** The hint subject fired on {@link CannonChargers#HINT} when a Starseed is set in a charger. */
    public static final String SEEDED = "starseed";
    /** How far from the bore's axis the seeded run's arena lies: the middle of the Kneeling Ring (40 to 50 out). */
    static final int KNEELING_RING = 45;
    /** A seeded run gives its group this long to come down from the crown before the first shape gathers. */
    static final int DESCENT = 400;
    private static final int MAX_DEATHS = 3;
    private static final int PAUSE = 100;
    private static final double GROUP_REACH = 32.0;
    /** Nobody of the group this close to the arena for {@link #ABANDON} ticks and the run lets go. */
    private static final double ARENA_REACH = 96.0;
    private static final int ABANDON = 600;
    static final long RECALL_COOLDOWN = 20L * 60 * 10;

    /**
     * The ladder, in order: the main rungs (docs/bosses/README.md), sides left out. New rungs join here as their bosses
     * land, each with its summon branch in {@link #summon} if its verb needs props (#2950). Kaplan waits on his Span.
     * The Archon is last, and fought in his own room ({@link #summonArchon}).
     */
    private static final List<Supplier<? extends EntityType<? extends Mob>>> LADDER = List.<Supplier<? extends EntityType<? extends Mob>>>of(
            FrontierRegistries.TOLLING_RING,
            FrontierRegistries.SPLINTER_MATRIARCH,
            FrontierRegistries.MOSSBACK_ENGINE,
            FrontierRegistries.FOUNDRY_KEEPER,
            FrontierRegistries.SLAG_REGENT,
            FrontierRegistries.GALE_ORRERY,
            FrontierRegistries.ARCHON);

    private boolean active;
    private boolean won;
    private int challenges;
    private UUID companion;
    private boolean companionFell;

    public static boolean running(MinecraftServer server) { return get(server).active; }
    public static boolean hasWon(MinecraftServer server) {
        var run = get(server);
        return run.won || !run.recall.isEmpty();
    }

    public static boolean evolved(Mob mob) {
        return mob.getPersistentData().getBoolean("exile_frontier.recurrence_evolved");
    }
    /** An offering taken from the player or a machine, returned if the run ends short of the last rung. */
    private boolean seeded;
    /** A machine has no party to recall or move to the Cold Room. The current arena must tick. */
    private boolean automated;
    private BlockPos arena = BlockPos.ZERO;
    /** The Cold Room's centre once the run has gone down to it for its last rung; null before. */
    private @org.jetbrains.annotations.Nullable BlockPos room;
    private final Set<UUID> group = new HashSet<>();
    private int stage;
    private int deaths;
    private UUID boss;
    private boolean bossFell;
    private int pause;
    private int away;
    private final Set<UUID> recall = new HashSet<>();
    private final Map<UUID, Long> lastRecall = new HashMap<>();
    /** The arena props the Recurrence stood for this rung, with what stood there before. */
    private final List<FightBlocks> props = new ArrayList<>();

    public static Recurrence get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Recurrence::new, Recurrence::load, null), NAME);
    }

    public static boolean hasRecall(MinecraftServer server, UUID player) {
        return get(server).recall.contains(player);
    }

    // ---- the run ----------------------------------------------------------------------------------------------

    boolean start(ServerPlayer starter) {
        return start(starter, starter.blockPosition());
    }

    /** Starts a run fought at {@code at}, for everyone standing near {@code starter}. */
    boolean start(ServerPlayer starter, BlockPos at) {
        return begin(starter.serverLevel(), at, starter);
    }

    private boolean begin(ServerLevel level, BlockPos at, @org.jetbrains.annotations.Nullable ServerPlayer starter) {
        if (active) return false;
        active = true;
        seeded = false;
        automated = starter == null;
        arena = at;
        room = null;
        group.clear();
        for (ServerPlayer p : level.players()) {
            if (starter != null && !p.isSpectator() && p.distanceTo(starter) <= GROUP_REACH) {
                group.add(p.getUUID());
            }
        }
        stage = 0;
        deaths = 0;
        boss = null;
        bossFell = false;
        companion = null;
        companionFell = false;
        challenges = 0;
        pause = PAUSE;
        away = 0;
        setDirty();
        if (!automated || level.isPositionEntityTicking(arena)) holdTheStorm(level, arena);
        level.playSound(null, arena, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 4.0F, 0.4F);
        broadcast(level.getServer(), Component.translatable("exile_frontier.recurrence.start", LADDER.size()));
        return true;
    }

    private void tick(MinecraftServer server) {
        if (!active) {
            return;
        }
        ServerLevel level = server.overworld();
        // A machine never loads chunks on its own. Wait for the fight to be ticking before advancing it.
        if (automated && !level.isPositionEntityTicking(stand())) return;
        if (server.getTickCount() % 20 == 0) {
            holdTheStorm(level, arena);
        }
        if (automated || anyoneNear(level)) {
            away = 0;
        } else if (++away > ABANDON) {
            end(server, Component.translatable("exile_frontier.recurrence.abandoned"));
            return;
        }
        if (boss != null) {
            Entity e = level.getEntity(boss);
            if (e == null && !bossFell && !level.isPositionEntityTicking(stand())) return;
            if (companion == null && (challenges & RecurrenceTrials.PAIR) != 0) {
                summonCompanion(level);
                return;
            }
            if (companion != null && !companionFell) {
                Entity partner = level.getEntity(companion);
                if (partner == null || partner.isRemoved()) {
                    if (!level.isPositionEntityTicking(stand())) return;
                    summonCompanion(level);
                    return;
                }
                if ((challenges & RecurrenceTrials.INHERIT) != 0 && partner instanceof FrontierBoss fighter)
                    InheritedMoves.tick(level, fighter, stage);
                if (bossFell) return;
            }
            if (bossFell) {
                companion = null;
                companionFell = false;
                boss = null;
                bossFell = false;
                takeDownProps(level);
                stage++;
                setDirty();
                if (stage >= LADDER.size()) {
                    complete(server);
                    return;
                }
                pause = PAUSE;
                broadcast(server, Component.translatable("exile_frontier.recurrence.next", stage + 1, LADDER.size()));
            } else if (e == null || e.isRemoved()) {
                // It left without falling (fled, or lost track of): the Recurrence calls it back, props and all.
                if (!level.isPositionEntityTicking(stand())) return;
                takeDownProps(level);
                if (companion != null && level.getEntity(companion) instanceof Mob partner) partner.discard();
                companion = null;
                companionFell = false;
                boss = null;
                pause = 40;
                setDirty();
            } else {
                if ((challenges & RecurrenceTrials.INHERIT) != 0 && e instanceof FrontierBoss fighter)
                    InheritedMoves.tick(level, fighter, stage);
                return;
            }
        }
        if (pause > 0) {
            pause--;
            return;
        }
        summon(level);
    }

    private void summon(ServerLevel level) {
        if (LADDER.get(stage) == FrontierRegistries.ARCHON) {
            summonArchon(level);
            return;
        }
        Mob mob = LADDER.get(stage).get().create(level);
        if (mob == null) {
            return;
        }
        boolean flies = mob instanceof TollingRingEntity || mob instanceof GaleOrreryEntity;
        // The Matriarch strings her web round where she stands, so she comes down on the arena's centre.
        boolean centred = flies || mob instanceof SplinterMatriarchEntity;
        mob.moveTo(arena.getX() + 0.5, arena.getY() + (flies ? 14.0 : 0.0), arena.getZ() + 0.5 + (centred ? 0 : 8), 180.0F, 0.0F);
        if (mob instanceof FoundryKeeperEntity keeper) {
            keeper.setArena(arena);
        } else if (mob instanceof SlagRegentEntity regent) {
            regent.setArena(arena);
            regent.flues().build(level, arena); // its lever comes with it (#1130); the stacks crumble when it falls
        } else if (mob instanceof MossbackEngineEntity engine) {
            // Its verb is a burrow into a pier's footing: the shrine's four piers stand round the arena for it.
            engine.setCentre(arena);
            standProps(level, MossbackPiers.boxes(arena), () -> MossbackPiers.build(level, arena));
        }
        returned(mob);
        applyForm(mob);
        mob.getPersistentData().putBoolean(TAG, true);
        mob.setPersistenceRequired();
        ServerPlayer target = nearest(level);
        if (target != null) {
            mob.setTarget(target);
        }
        if (!level.addFreshEntity(mob)) {
            takeDownProps(level);
            pause = 40;
            setDirty();
            return;
        }
        boss = mob.getUUID();
        if ((challenges & RecurrenceTrials.PAIR) != 0) summonCompanion(level);
        setDirty();
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, mob.getX(), mob.getY() + 1.0, mob.getZ(), 80, 1.5, 2.0, 1.5, 0.05);
        level.playSound(null, mob.blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.HOSTILE, 3.0F, 0.6F);
    }

    /**
     * A rung whose boss has a returned form is fought in it (Ian, 2026-12-14; {@link Tempered#recurs}): the Mossback
     * Engine comes Starborn, the Lodestar and all, whatever the world's flags say. Called before the rung joins the
     * world. Like every rung it drops nothing, its Starborn Plates included ({@link Tempering#partBroke} reads
     * {@link #TAG}). The form {@code mob} is now in.
     */
    public static Tempered.Form returned(Mob mob) {
        Tempered.Form form = Tempered.recurs(mob instanceof MossbackEngineEntity);
        if (form.tempered() && mob instanceof MossbackEngineEntity engine) engine.temper();
        return form;
    }

    /**
     * The last rung: the group wakes in the Cold Room's wall pods (the pod's own cycle, no new Iteration), and the
     * twelfth pod lets the Archon out again. From here the run is fought, lost and rewarded in the room. In a world
     * with no Cold Room, or where he has not fallen yet, the rung is left out and the run is complete.
     */
    private void summonArchon(ServerLevel level) {
        MinecraftServer server = level.getServer();
        BlockPos centre = ColdRoom.centre(server);
        if (centre == null || !FoundryData.get(server).hasFlag(ArchonEntity.FLAG)) {
            if (automated || challenges != 0) {
                end(server, Component.translatable("exile_frontier.recurrence.no_archon"));
                return;
            }
            stage++;
            setDirty();
            if (stage >= LADDER.size()) complete(server);
            return;
        }
        if (automated && !level.isPositionEntityTicking(centre)) return;
        ArchonEntity standing = ColdRoom.archon(level, centre);
        if (standing != null) standing.discard(); // one he left standing from a run that ended on him
        room = centre;
        int place = 0;
        ServerPlayer target = null;
        for (UUID id : group) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !p.isAlive() || p.level() != level) continue;
            while (place < ColdRoom.PLACES && (place == ColdRoom.DOOR || !ColdRoom.wakeIn(p, centre, place))) place++;
            place++;
            if (target == null) target = p;
        }
        ArchonEntity archon = ColdRoom.wake(level, centre, target);
        if (archon == null) return;
        archon.getPersistentData().putBoolean(TAG, true);
        applyForm(archon);
        boss = archon.getUUID();
        if ((challenges & RecurrenceTrials.PAIR) != 0) summonCompanion(level);
        setDirty();
    }

    private void applyForm(Mob mob) {
        if ((challenges & RecurrenceTrials.EVOLVED) != 0)
            mob.getPersistentData().putBoolean("exile_frontier.recurrence_evolved", true);
    }

    /** The two airborne bosses need no additional floor props. A lost companion is replaced alone. */
    private void summonCompanion(ServerLevel level) {
        boolean ring = room != null || LADDER.get(stage) == FrontierRegistries.GALE_ORRERY;
        Mob partner = (ring ? FrontierRegistries.TOLLING_RING : FrontierRegistries.GALE_ORRERY).get().create(level);
        if (partner == null) return;
        BlockPos center = stand();
        partner.moveTo(center.getX() + 8.5, center.getY() + (room == null ? 14.0 : 10.0), center.getZ() + 0.5, 90, 0);
        if (!level.noCollision(partner, partner.getBoundingBox())) return;
        partner.getPersistentData().putBoolean(TAG, true);
        applyForm(partner);
        partner.setPersistenceRequired();
        var target = nearest(level);
        if (target != null) partner.setTarget(target);
        if (level.addFreshEntity(partner)) {
            companion = partner.getUUID();
            companionFell = false;
            setDirty();
        }
    }

    /** Where the run stands now: the Cold Room once it has gone down for its last rung, else its arena. */
    private BlockPos stand() {
        return room != null ? room : arena;
    }

    /** Notes what stands in {@code boxes}, then lets {@code build} stand the rung's props there. */
    private void standProps(ServerLevel level, List<BoundingBox> boxes, Runnable build) {
        for (BoundingBox box : boxes) {
            FightBlocks noted = new FightBlocks(box);
            noted.take(level);
            props.add(noted);
        }
        build.run();
        setDirty();
    }

    /** Puts back what stood where this rung's props went. */
    private void takeDownProps(ServerLevel level) {
        if (props.isEmpty()) {
            return;
        }
        for (FightBlocks noted : props) {
            noted.restore(level);
        }
        props.clear();
        setDirty();
    }

    // ---- the Starseed ---------------------------------------------------------------------------------------------

    public static boolean isStarseed(ItemStack stack) {
        return !stack.isEmpty() && STARSEED.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /**
     * The rule for a Starseed offered to a charger, apart from the world: what refuses it, if anything. The Archon's
     * Key must have set the Wake Hall's pods to the Recurrence (which takes his fall, #3224), the charger must be
     * awake and hold no key, and no run may be under way.
     */
    public static Optional<Why> seedRefusal(boolean podsSet, boolean awake, boolean holdsKey, boolean running) {
        if (!podsSet) return Optional.of(Why.TIME);
        if (!awake) return Optional.of(Why.MISSING);
        if (holdsKey) return Optional.of(Why.FULL);
        if (running) return Optional.of(Why.BUSY);
        return Optional.empty();
    }

    /**
     * A player sets a Starseed in a charger's cradle on the Stellar Cannon's crown ({@link CannonChargers#use} has
     * already found the cradle). The charger takes it and the Recurrence starts; a refusal is cued at the cradle.
     */
    public static InteractionResult loadStarseed(ServerLevel level, ServerPlayer player, BlockPos cradle, ItemStack held) {
        if (level.dimension() != Level.OVERWORLD) {
            return InteractionResult.PASS;
        }
        MinecraftServer server = level.getServer();
        Recurrence r = get(server);
        Optional<Why> refusal = r.refusal(server, cradle);
        if (refusal.isPresent()) {
            if (refusal.get() == Why.TIME && FoundryData.get(server).hasFlag(ArchonEntity.FLAG)) {
                // He has fallen, but the pods are not set yet: the cradle shows the key it waits on.
                Cue.want(player, cradle, new ItemStack(ArchonRegistry.ARCHON_KEY.get()));
            } else if (refusal.get() == Why.MISSING) {
                Cue.want(player, cradle, Cue.of(CannonRegistry.STAR_MATTER));
            } else {
                Cue.no(player, cradle, refusal.get());
            }
            return InteractionResult.SUCCESS;
        }
        r.launch(level, cradle, player);
        held.consume(1, player);
        Cue.done(level, cradle);
        ExileHints.fire(player, CannonChargers.HINT, SEEDED);
        return InteractionResult.SUCCESS;
    }

    private Optional<Why> refusal(MinecraftServer server, BlockPos cradle) {
        CannonData.Charger charger = CannonData.get(server).charger(cradle);
        return seedRefusal(ArchonKeyItem.podsSet(server), charger.awake(), charger.loaded(), active);
    }

    /** The input face takes one seed at the instant a run starts. Simulation has no side effects. */
    public static ItemStack insertStarseed(ServerLevel level, BlockPos cradle, ItemStack stack, boolean simulate) {
        if (!isStarseed(stack) || level.dimension() != Level.OVERWORLD || !level.isLoaded(cradle)
                || !CannonChargers.isCradle(level, cradle) || !CannonChargers.inCannon(level, cradle)) return stack;
        MinecraftServer server = level.getServer();
        Recurrence run = get(server);
        if (run.refusal(server, cradle).isPresent()) return stack;
        BlockPos room = ColdRoom.centre(server);
        if (room == null || !FoundryData.get(server).hasFlag(ArchonEntity.FLAG)) return stack;
        if (!simulate) run.launch(level, cradle, null);
        return stack.copyWithCount(stack.getCount() - 1);
    }

    private void launch(ServerLevel level, BlockPos cradle, @org.jetbrains.annotations.Nullable ServerPlayer player) {
        begin(level, seededArena(level, cradle), player);
        challenges = hasWon(level.getServer()) ? CannonTrials.get(level.getServer()).mask(cradle) : 0;
        seeded = player == null || !player.getAbilities().instabuild;
        pause = DESCENT;
        setDirty();
        level.playSound(null, cradle, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 2.0F, 0.5F);
        level.sendParticles(ParticleTypes.END_ROD, cradle.getX() + 0.5, cradle.getY() + 1.2, cradle.getZ() + 0.5,
                60, 0.6, 1.2, 0.6, 0.08);
    }

    /**
     * Where a seeded run is fought: the Kneeling Ring at the Cannon's foot, due east of the bore, on the ground that
     * stands there. The crown itself is a ring round an open bore 180 blocks deep, so nothing is called onto it. The
     * bore's axis is the centre of the Cannon's own bounds; with no Cannon found the cradle's own spot is used.
     */
    static BlockPos seededArena(ServerLevel level, BlockPos cradle) {
        Optional<Structure> cannon = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getOptional(CannonChargers.STELLAR_CANNON);
        if (cannon.isEmpty()) {
            return cradle;
        }
        StructureStart start = level.structureManager().getStructureAt(cradle, cannon.get());
        if (!start.isValid()) {
            return cradle;
        }
        BlockPos axis = start.getBoundingBox().getCenter();
        return ringSpot(level, axis.getX(), axis.getZ());
    }

    /** The spot on the Kneeling Ring due east of an axis, at the height of the ground there. */
    static BlockPos ringSpot(ServerLevel level, int axisX, int axisZ) {
        int x = axisX + KNEELING_RING;
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, axisZ), axisZ);
    }

    private void complete(MinecraftServer server) {
        seeded = false; // a won run spends its Starseed
        recall.addAll(group);
        for (UUID id : group) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) {
                // learned: a chime, and a note in the Ledger (what Recall is and how to use it)
                p.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.2f);
                com.cybersicilian.exile_core.hints.ExileHints.fire(p, "exile_frontier:recall", "learned");
            }
        }
        won = true;
        dropReward(server.overworld(), stand(), INFINITE_POTENTIAL, RecurrenceTrials.reward(challenges));
        end(server, Component.translatable("exile_frontier.recurrence.complete", deaths));
    }

    /** Drops one protected, glowing, non-despawning reward item at {@code at} if {@code itemId} is registered. */
    static boolean dropReward(ServerLevel level, BlockPos at, ResourceLocation itemId) {
        return dropReward(level, at, itemId, 1);
    }

    static boolean dropReward(ServerLevel level, BlockPos at, ResourceLocation itemId, int count) {
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(itemId);
        if (item.isEmpty()) {
            return false;
        }
        ItemEntity drop = new ItemEntity(level, at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5, new ItemStack(item.get(), count));
        drop.setDeltaMovement(0.0, 0.2, 0.0);
        drop.setUnlimitedLifetime();
        drop.setInvulnerable(true);
        drop.setGlowingTag(true);
        level.addFreshEntity(drop);
        level.sendParticles(ParticleTypes.END_ROD, at.getX() + 0.5, at.getY() + 1.2, at.getZ() + 0.5, 48, 1.0, 1.0, 1.0, 0.08);
        level.playSound(null, at, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.2F, 1.0F);
        return true;
    }

    private void end(MinecraftServer server, Component message) {
        ServerLevel level = server.overworld();
        if (boss != null) {
            Entity e = level.getEntity(boss);
            if (e != null) {
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 1.0, e.getZ(), 60, 1.5, 2.0, 1.5, 0.05);
                e.discard();
            }
        }
        if (companion != null && level.getEntity(companion) instanceof Mob partner) partner.discard();
        companion = null;
        companionFell = false;
        challenges = 0;
        takeDownProps(level);
        if (seeded) {
            // The run ended short of its last rung: the Cannon hands the Starseed back where the run was fought.
            seeded = false;
            dropReward(level, stand(), STARSEED);
        }
        active = false;
        automated = false;
        room = null;
        boss = null;
        group.clear();
        setDirty();
        Sky.clearStorms(level, arena);
        broadcast(server, message);
    }

    /** The night and the storm hold while a run lasts. */
    private static void holdTheStorm(ServerLevel level, BlockPos arena) {
        // The arena's own night: under the local sky a vanilla clock hour is not night everywhere (#2695).
        if (!com.cybersicilian.exile_core.sky.LocalSky.nightAt(level, arena)) {
            com.cybersicilian.exile_core.sky.LocalSky.bringNight(level, arena);
        }
        // Over the arena, not the world: under Weather, Storms & Tornadoes storms are local (Core's Sky).
        if (!Sky.thunderingAt(level, arena)) {
            Sky.summonThunder(level, arena);
        }
    }

    private boolean anyoneNear(ServerLevel level) {
        for (UUID id : group) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null && p.level() == level && p.blockPosition().closerThan(stand(), ARENA_REACH)) {
                return true;
            }
        }
        return false;
    }

    private ServerPlayer nearest(ServerLevel level) {
        ServerPlayer best = null;
        for (UUID id : group) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null && p.level() == level && p.isAlive()
                    && (best == null || p.distanceToSqr(arena.getCenter()) < best.distanceToSqr(arena.getCenter()))) {
                best = p;
            }
        }
        return best;
    }

    private static void broadcast(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }

    // ---- Recall -----------------------------------------------------------------------------------------------

    /** 0 if the player may Recall now, else the ticks left on the cooldown; -1 if they haven't learned it. */
    long recallWait(ServerPlayer player) {
        if (!recall.contains(player.getUUID())) {
            return -1;
        }
        long now = player.getServer().overworld().getGameTime();
        long last = lastRecall.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2);
        return Math.max(0, last + RECALL_COOLDOWN - now);
    }

    void recalled(ServerPlayer player) {
        lastRecall.put(player.getUUID(), player.getServer().overworld().getGameTime());
        setDirty();
    }

    // ---- events -----------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        get(event.getServer()).tick(event.getServer());
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        Recurrence r = get(level.getServer());
        if (!r.active) {
            return;
        }
        if (event.getEntity().getUUID().equals(r.companion)) {
            r.companionFell = true;
            r.setDirty();
        } else if (event.getEntity().getUUID().equals(r.boss)) {
            r.bossFell = true;
            r.setDirty();
        } else if (event.getEntity() instanceof ServerPlayer p && r.group.contains(p.getUUID())) {
            r.deaths++;
            r.setDirty();
            if (r.deaths >= MAX_DEATHS) {
                r.end(level.getServer(), Component.translatable("exile_frontier.recurrence.failed", r.stage + 1));
            } else {
                broadcast(level.getServer(), Component.translatable("exile_frontier.recurrence.death",
                        p.getDisplayName(), MAX_DEATHS - r.deaths));
            }
        }
    }

    @SubscribeEvent
    public static void drops(LivingDropsEvent event) {
        if (event.getEntity().getPersistentData().getBoolean(TAG)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("recurrence")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("start").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    if (player.level().dimension() != Level.OVERWORLD) {
                        ctx.getSource().sendFailure(Component.translatable("exile_frontier.recurrence.overworld"));
                        return 0;
                    }
                    if (!get(ctx.getSource().getServer()).start(player)) {
                        ctx.getSource().sendFailure(Component.translatable("exile_frontier.recurrence.running"));
                        return 0;
                    }
                    return 1;
                }))
                .then(Commands.literal("stop").executes(ctx -> {
                    Recurrence r = get(ctx.getSource().getServer());
                    if (!r.active) {
                        ctx.getSource().sendFailure(Component.translatable("exile_frontier.recurrence.idle"));
                        return 0;
                    }
                    r.end(ctx.getSource().getServer(), Component.translatable("exile_frontier.recurrence.stopped"));
                    return 1;
                })));
        dispatcher.register(Commands.literal("recall").executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            Recurrence r = get(ctx.getSource().getServer());
            long wait = r.recallWait(player);
            if (wait < 0) {
                ctx.getSource().sendFailure(Component.translatable("exile_frontier.recall.unknown"));
                return 0;
            }
            if (wait > 0) {
                ctx.getSource().sendFailure(Component.translatable("exile_frontier.recall.cooldown", (wait + 19) / 20));
                return 0;
            }
            if (!CryoWake.recall(player)) {
                ctx.getSource().sendFailure(Component.translatable("exile_frontier.recall.no_pod"));
                return 0;
            }
            r.recalled(player);
            return 1;
        }));
    }

    // ---- save -------------------------------------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("Active", active);
        tag.putBoolean("Won", won);
        tag.putInt("Challenges", challenges);
        if (companion != null) tag.putUUID("Companion", companion);
        tag.putBoolean("CompanionFell", companionFell);
        tag.putBoolean("Seeded", seeded);
        tag.putBoolean("Automated", automated);
        tag.putLong("Arena", arena.asLong());
        if (room != null) {
            tag.putLong("Room", room.asLong());
        }
        tag.putInt("Stage", stage);
        tag.putInt("Deaths", deaths);
        tag.putBoolean("BossFell", bossFell);
        tag.putInt("Pause", pause);
        if (boss != null) {
            tag.putUUID("Boss", boss);
        }
        tag.put("Group", uuids(group));
        tag.put("Recall", uuids(recall));
        CompoundTag last = new CompoundTag();
        lastRecall.forEach((id, t) -> last.putLong(id.toString(), t));
        tag.put("LastRecall", last);
        ListTag stood = new ListTag();
        for (FightBlocks noted : props) {
            CompoundTag one = noted.save();
            BoundingBox b = noted.box();
            one.putIntArray("Box", new int[] {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()});
            stood.add(one);
        }
        tag.put("Props", stood);
        return tag;
    }

    private static Recurrence load(CompoundTag tag, HolderLookup.Provider registries) {
        Recurrence r = new Recurrence();
        r.active = tag.getBoolean("Active");
        r.won = tag.getBoolean("Won");
        r.challenges = tag.getInt("Challenges") & RecurrenceTrials.ALL;
        r.companion = tag.hasUUID("Companion") ? tag.getUUID("Companion") : null;
        r.companionFell = tag.getBoolean("CompanionFell");
        r.seeded = tag.getBoolean("Seeded");
        r.automated = tag.getBoolean("Automated");
        r.arena = BlockPos.of(tag.getLong("Arena"));
        r.room = tag.contains("Room") ? BlockPos.of(tag.getLong("Room")) : null;
        r.stage = tag.getInt("Stage");
        r.deaths = tag.getInt("Deaths");
        r.bossFell = tag.getBoolean("BossFell");
        r.pause = tag.getInt("Pause");
        r.boss = tag.hasUUID("Boss") ? tag.getUUID("Boss") : null;
        readUuids(tag.getList("Group", Tag.TAG_INT_ARRAY), r.group);
        readUuids(tag.getList("Recall", Tag.TAG_INT_ARRAY), r.recall);
        CompoundTag last = tag.getCompound("LastRecall");
        for (String key : last.getAllKeys()) {
            try {
                r.lastRecall.put(UUID.fromString(key), last.getLong(key));
            } catch (IllegalArgumentException ignored) {
                // a hand-edited key; drop it
            }
        }
        for (Tag t : tag.getList("Props", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) t;
            int[] b = one.getIntArray("Box");
            if (b.length != 6) {
                continue;
            }
            FightBlocks noted = new FightBlocks(new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]));
            noted.load(one, registries.lookupOrThrow(Registries.BLOCK));
            if (noted.taken()) {
                r.props.add(noted);
            }
        }
        return r;
    }

    private static ListTag uuids(Set<UUID> ids) {
        ListTag list = new ListTag();
        for (UUID id : ids) {
            list.add(NbtUtils.createUUID(id));
        }
        return list;
    }

    private static void readUuids(ListTag list, Set<UUID> into) {
        for (Tag t : new ArrayList<>(list)) {
            into.add(NbtUtils.loadUUID(t));
        }
    }
}
