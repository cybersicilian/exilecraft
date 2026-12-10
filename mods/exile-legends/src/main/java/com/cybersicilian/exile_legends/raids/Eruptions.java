package com.cybersicilian.exile_legends.raids;

import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Burrowers erupt ({@link Eruption}): the world glue. A raid or invasion hands over each raider that will come up out
 * of the ground; after the eruption's delay a spot is chosen near the wave's goal inside the town, the ground there
 * trembles for its warning (block dust, a dull digging, chittering below), and the raider bursts out and joins its
 * band. With no open ground (a town floored in concrete, or built over) it marches in from the muster instead. Kept in
 * memory only: a restart drops what hasn't come up yet, and a band or invasion that has ended takes its erupters with it.
 */
public final class Eruptions {
    /** MineTorio's concrete: no eruption comes up through it, even under a skin of earth (its own burrower counter). */
    public static final TagKey<Block> STOPS_BURROWERS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_legends", "stops_burrowers"));
    /** Earth an eruption can come up through: never a built floor or a roof. Empty: any floor (#1328). */
    public static final TagKey<Block> BURROWABLE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath("exile_legends", "burrowable"));
    /** MineTorio's biter voice, low, for the chittering under the ground. */
    static final ResourceLocation CHITTER = ResourceLocation.fromNamespaceAndPath("minetorio", "entity.biter.ambient");

    private static final Random RNG = new Random();
    private static final List<Pending> PENDING = new ArrayList<>();

    private Eruptions() {
    }

    /** One raider on its way up. */
    private static final class Pending {
        final UUID owner;
        final ResourceKey<Level> dimension;
        final String entity;
        final BlockPos goal, center, fallback;
        final int warningTicks;
        final BooleanSupplier live;
        final Consumer<Mob> join;
        int ticks;
        boolean chosen;
        BlockPos spot;

        Pending(UUID owner, ResourceKey<Level> dimension, String entity, BlockPos goal, BlockPos center, BlockPos fallback,
                Eruption e, BooleanSupplier live, Consumer<Mob> join) {
            this.owner = owner;
            this.dimension = dimension;
            this.entity = entity;
            this.goal = goal;
            this.center = center;
            this.fallback = fallback;
            this.warningTicks = e.warningSeconds() * 20;
            this.ticks = (e.delaySeconds() + e.warningSeconds()) * 20;
            this.live = live;
            this.join = join;
        }
    }

    /**
     * Queues {@code entity} to erupt for {@code owner} (a raid's or an invasion run's id) near {@code goal} inside the
     * town round {@code center}, or to come from {@code fallback} with no open ground. {@code live} says whether its
     * band still fights; {@code join} tags the raider into it, just before it enters the world.
     */
    public static void schedule(ServerLevel level, UUID owner, String entity, BlockPos goal, BlockPos center, BlockPos fallback,
                                Eruption e, BooleanSupplier live, Consumer<Mob> join) {
        PENDING.add(new Pending(owner, level.dimension(), entity, goal, center, fallback, e, live, join));
    }

    /** Raiders of {@code owner} still on their way up (a band isn't beaten while they are). */
    public static int pending(UUID owner) {
        int n = 0;
        for (Pending p : PENDING) if (p.owner.equals(owner)) n++;
        return n;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            ServerLevel level = event.getServer().getLevel(p.dimension);
            if (level == null || !p.live.getAsBoolean()) {
                it.remove();
                continue;
            }
            p.ticks--;
            if (!p.chosen && p.ticks <= p.warningTicks) {
                p.chosen = true;
                p.spot = spot(level, p).orElse(null);
                if (p.spot == null) { // nowhere open: it comes with the others
                    it.remove();
                    spawn(level, p, p.fallback, false);
                    continue;
                }
            }
            if (p.spot != null && p.ticks > 0 && p.ticks % 10 == 0) tremor(level, p.spot, p.ticks % 40 == 0);
            if (p.ticks <= 0) {
                it.remove();
                spawn(level, p, p.spot != null ? p.spot : p.fallback, p.spot != null);
            }
        }
    }

    public static void onStopping(ServerStoppingEvent event) {
        PENDING.clear();
    }

    private static Optional<BlockPos> spot(ServerLevel level, Pending p) {
        return Eruption.spot(p.goal.getX(), p.goal.getZ(), p.center.getX(), p.center.getZ(), SettlementData.TOWN_RADIUS, RNG,
                (x, z) -> open(level, x, z)).map(xz -> surface(level, xz[0], xz[1]));
    }

    /**
     * Whether an eruption can come up at this column: ticking, earth on top ({@link #BURROWABLE}) with room for a
     * biter above, and no concrete ({@link #STOPS_BURROWERS}) on top or in the two blocks under it.
     */
    public static boolean open(ServerLevel level, int x, int z) {
        BlockPos at = surface(level, x, z);
        if (!level.isPositionEntityTicking(at)) return false;
        BlockPos ground = at.below();
        for (int d = 0; d < 3; d++) if (level.getBlockState(ground.below(d)).is(STOPS_BURROWERS)) return false;
        BlockState top = level.getBlockState(ground);
        if (earthOnly() && !top.is(BURROWABLE)) return false;
        if (!top.getFluidState().isEmpty() || !top.isFaceSturdy(level, ground, Direction.UP)) return false;
        return level.getBlockState(at).getCollisionShape(level, at).isEmpty()
                && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty();
    }

    /** Whether eruptions keep to earth: the {@link #BURROWABLE} tag has entries (empty it to let them through any floor). */
    private static boolean earthOnly() {
        return BuiltInRegistries.BLOCK.getTag(BURROWABLE).map(t -> t.size() > 0).orElse(false);
    }

    private static BlockPos surface(ServerLevel level, int x, int z) {
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    /** The warning: the ground's dust kicked up, its dull knock, and now and then a chitter from below. */
    private static void tremor(ServerLevel level, BlockPos at, boolean voice) {
        BlockState ground = level.getBlockState(at.below());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.getX() + 0.5, at.getY() + 0.1,
                at.getZ() + 0.5, 14, 0.6, 0.05, 0.6, 0.1);
        level.playSound(null, at, ground.getSoundType().getHitSound(), SoundSource.HOSTILE, 1.4F, 0.5F);
        if (voice) level.playSound(null, at, chitter(), SoundSource.HOSTILE, 1.2F, 0.45F + RNG.nextFloat() * 0.1F);
    }

    /** MineTorio's biter voice, or a silverfish's without it. */
    static SoundEvent chitter() {
        return BuiltInRegistries.SOUND_EVENT.getOptional(CHITTER).orElse(SoundEvents.SILVERFISH_AMBIENT);
    }

    private static void spawn(ServerLevel level, Pending p, BlockPos at, boolean burst) {
        Optional<EntityType<?>> type = EntityType.byString(p.entity);
        if (type.isEmpty() || !(type.get().create(level) instanceof Mob m)) return;
        m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, RNG.nextFloat() * 360F, 0F);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        for (EquipmentSlot slot : EquipmentSlot.values()) m.setDropChance(slot, 0F);
        p.join.accept(m);
        level.addFreshEntityWithPassengers(m);
        if (!burst) return;
        BlockState ground = level.getBlockState(at.below());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.getX() + 0.5, at.getY() + 0.3,
                at.getZ() + 0.5, 40, 0.7, 0.3, 0.7, 0.15);
        level.playSound(null, at, ground.getSoundType().getBreakSound(), SoundSource.HOSTILE, 1.5F, 0.5F);
        level.playSound(null, at, chitter(), SoundSource.HOSTILE, 2F, 0.7F);
    }
}
