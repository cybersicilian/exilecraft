package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.event.EntityTicks;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The reagent wave's instants that act on a place (#2190, {@code tools/alchemy_reagents.py}). Thrown (or burst from a
 * hung bottle), each acts where the bottle breaks ({@link #splash}); drunk, around the drinker, the vitriol flask on the
 * block they look at ({@link #drunk}).
 * <ul>
 *   <li>fumigate (brimstone fumigant, sulfur): vermin within {@link #ROOM} run from the spot, and the room is
 *       {@link SplashMarks.Kind#FUMIGATED} for a day: vermin inside it keep leaving, and Legends' rats don't come.</li>
 *   <li>fireproof (potash wash): blocks within {@link #FIREPROOF_REACH} can't catch fire or burn for seven days
 *       ({@link SplashMarks.Kind#FIREPROOF}, read by {@code FireproofWashMixin}).</li>
 *   <li>dissolve (vitriol flask, green vitriol): the struck block, if {@link #SOLUBLE}, is eaten away, nothing dropped,
 *       unless protection refuses the thrower the break.</li>
 *   <li>salt_wash (brine base): sour ground within {@link #SALT_REACH} turns back, by the pairs whatever sours the land
 *       registers with {@link #sour} (the Dissonance, #13).</li>
 *   <li>flare (firework star): a red burst over the spot; the thrower's company sees it on the compass bar for two
 *       minutes ({@link #flares}).</li>
 * </ul>
 */
public final class ReagentBrews {
    static final String FUMIGATE = "fumigate", FIREPROOF = "fireproof", DISSOLVE = "dissolve", SALT_WASH = "salt_wash",
            FLARE = "flare";
    private static final Set<String> POURS = Set.of(FUMIGATE, FIREPROOF, DISSOLVE, SALT_WASH, FLARE);
    static final int ROOM = 6, FIREPROOF_REACH = 2, SALT_REACH = 3, FLEE_REACH = 16, FLEE_RISE = 7, FUME_EVERY = 40;
    static final long DAY = 24000, FIREPROOF_TICKS = 7 * DAY, FLARE_TICKS = 20 * 120;
    static final int FLARE_RED = 0xE02020, FLARE_FADE = 0xFFB040;
    /** Blocks the vitriol flask eats: soft carbonate stone, ice and webs. */
    public static final TagKey<Block> SOLUBLE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "vitriol_soluble"));

    /** A flare: who threw it, where it burst, and the game tick it fades. */
    public record Flare(UUID by, ResourceKey<Level> dimension, double x, double z, long until) {}

    private static final List<Flare> FLARES = new ArrayList<>(); // server thread only
    /** A soured block and the block it was. */
    private static final Map<Block, Block> SOURS = new ConcurrentHashMap<>();
    /** Mod-installed sour-ground purifiers called per block by {@link #SALT_WASH} (e.g. Frontier's {@code Harmonizers::tune}). */
    private static final List<java.util.function.BiPredicate<ServerLevel, BlockPos>> TUNERS = new CopyOnWriteArrayList<>();

    private ReagentBrews() {}

    static void init() {
        EntityTicks.server(PathfinderMob.class, ReagentBrews::keepOut);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> FLARES.clear());
    }

    /** For whatever sours the land (#13): the salt wash turns {@code sour} back into {@code clean}, keeping its state. */
    public static void sour(Block sour, Block clean) {
        SOURS.put(sour, clean);
    }

    /** Registers a purifier (such as Frontier's {@code Harmonizers::tune}) that {@code salt_wash} calls per block (#3296). */
    public static void tuner(java.util.function.BiPredicate<ServerLevel, BlockPos> tuner) {
        if (tuner != null) TUNERS.add(tuner);
    }

    /** Whether {@code action} acts on a place rather than on whoever stands in the splash. */
    static boolean pours(@Nullable String action) {
        return action != null && POURS.contains(action);
    }

    /** A bottle breaking at {@code at}; {@code struck} is the block it hit, if any. */
    static void splash(ServerLevel level, Vec3 at, @Nullable BlockPos struck, AlchemyComponents.Brew brew, @Nullable ServerPlayer by) {
        for (AlchemyComponents.BrewEffect e : brew.effects()) {
            AlchemyTables.EffectSpec spec = AlchemyTables.effect(e.id());
            if (spec != null && pours(spec.instant())) pour(level, BlockPos.containing(at), struck, spec.instant(), e.grade(), by);
        }
    }

    /** Drunk: around the drinker; the vitriol flask on the block they look at. False when it found nothing to do. */
    static boolean drunk(ServerPlayer p, String action, int grade) {
        HitResult hit = p.pick(p.blockInteractionRange(), 0, false);
        BlockPos struck = hit instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : null;
        return pour(p.serverLevel(), p.blockPosition(), struck, action, grade, p);
    }

    static boolean pour(ServerLevel level, BlockPos at, @Nullable BlockPos struck, String action, int grade, @Nullable ServerPlayer by) {
        switch (action) {
            case FUMIGATE -> {
                SplashMarks.add(level, SplashMarks.Kind.FUMIGATED, at, ROOM, DAY);
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 24,
                        ROOM / 3.0, 0.5, ROOM / 3.0, 0.01);
                for (PathfinderMob m : level.getEntitiesOfClass(PathfinderMob.class, new AABB(at).inflate(ROOM),
                        m -> m.getType().is(NicheActs.VERMIN))) flee(m, Vec3.atCenterOf(at));
                return true;
            }
            case FIREPROOF -> {
                SplashMarks.add(level, SplashMarks.Kind.FIREPROOF, at, FIREPROOF_REACH + grade - 1, FIREPROOF_TICKS);
                return true;
            }
            case DISSOLVE -> {
                return dissolve(level, struck, by);
            }
            case SALT_WASH -> {
                return saltWash(level, at, SALT_REACH + grade - 1);
            }
            case FLARE -> {
                flare(level, at, by);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** Runs from {@code from} toward a spot up to {@link #FLEE_REACH} away. */
    private static void flee(PathfinderMob m, Vec3 from) {
        Vec3 away = DefaultRandomPos.getPosAway(m, FLEE_REACH, FLEE_RISE, from);
        if (away != null) m.getNavigation().moveTo(away.x, away.y, away.z, 1.3);
    }

    /** Every two seconds, vermin standing in a fumigated room leave it. */
    private static void keepOut(PathfinderMob m, ServerLevel level) {
        if (m.tickCount % FUME_EVERY != 0 || !m.getType().is(NicheActs.VERMIN)) return;
        if (SplashMarks.in(level, SplashMarks.Kind.FUMIGATED, m.blockPosition()) && m.getNavigation().isDone()) flee(m, m.position());
    }

    private static boolean dissolve(ServerLevel level, @Nullable BlockPos struck, @Nullable ServerPlayer by) {
        if (struck == null) return false;
        BlockState state = level.getBlockState(struck);
        if (!state.is(SOLUBLE)) return false;
        if (by != null && NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, struck, state, by)).isCanceled()) return false;
        level.destroyBlock(struck, false);
        level.sendParticles(ParticleTypes.SMOKE, struck.getX() + 0.5, struck.getY() + 0.5, struck.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
        level.playSound(null, struck, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 1.6f);
        return true;
    }

    public static boolean saltWash(ServerLevel level, BlockPos at, int reach) {
        if (SOURS.isEmpty() && TUNERS.isEmpty()) return false;
        int turned = 0;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-reach, -reach, -reach), at.offset(reach, reach, reach))) {
            boolean tuned = false;
            for (var tuner : TUNERS) {
                if (tuner.test(level, p)) {
                    tuned = true;
                    break;
                }
            }
            if (tuned) {
                turned++;
                continue;
            }
            BlockState state = level.getBlockState(p);
            Block clean = SOURS.get(state.getBlock());
            if (clean == null) continue;
            level.setBlockAndUpdate(p, clean.withPropertiesOf(state));
            turned++;
        }
        return turned > 0;
    }

    private static void flare(ServerLevel level, BlockPos at, @Nullable ServerPlayer by) {
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(new FireworkExplosion(FireworkExplosion.Shape.LARGE_BALL,
                IntList.of(FLARE_RED), IntList.of(FLARE_FADE), true, true))));
        level.addFreshEntity(new FireworkRocketEntity(level, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, rocket));
        if (by != null) {
            long now = level.getGameTime();
            FLARES.add(new Flare(by.getUUID(), level.dimension(), at.getX() + 0.5, at.getZ() + 0.5, now + FLARE_TICKS));
        }
    }

    /** One expiry pass and index per company update, instead of a global scan per viewer and party member. */
    public static Map<UUID, List<Flare>> liveFlares(long now) {
        if (FLARES.isEmpty()) return Map.of();
        FLARES.removeIf(f -> f.until() <= now);
        Map<UUID, List<Flare>> byOwner = new HashMap<>();
        for (var f : FLARES.reversed()) byOwner.computeIfAbsent(f.by(), ignored -> new ArrayList<>()).add(f);
        return byOwner;
    }
}
