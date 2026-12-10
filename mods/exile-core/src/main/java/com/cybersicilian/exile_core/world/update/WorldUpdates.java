package com.cybersicilian.exile_core.world.update;

import com.cybersicilian.exile.rules.world.WorldUpdateLedger;
import com.cybersicilian.exile.rules.world.WorldUpdateLedger.Stamp;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.mixin.world.EntitySectionsAccess;
import com.cybersicilian.exile_core.mixin.world.EntityStorageAccess;
import com.mojang.serialization.Codec;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * World updates (#1563): a release that adds world generation reaches land generated before it. The ledger is
 * {@code data/<namespace>/exile/world_updates/*.json} ({@link WorldUpdateFiles}), read once as the server starts, and
 * {@link WorldUpdateLedger} holds the rules. Four hooks carry it:
 * <ul>
 * <li>every chunk generated is stamped with the newest epoch ({@link #EPOCH}, {@code mixin.world.ChunkMapUpdateMixin});
 * <li>a chunk is marked {@link #SETTLED} once it ticks (a player had it in view, or a ticket kept it loaded;
 *     {@code mixin.world.ServerLevelUpdateMixin}) or a builder calls {@link #settle};
 * <li>a stale chunk never settled nor inhabited is dropped as it is read, with the creatures saved with it, so it
 *     generates afresh; {@link RegenScanner} shows Chunky and structure checks the same, so the spawn pregen
 *     regenerates such land in bulk after an update;
 * <li>any other stale chunk keeps its blocks, with blocks of cut mods renamed to their replacements as it is read
 *     ({@link BlockRenames}), and gets the new placed features as it loads ({@link FeatureReplay}).
 * </ul>
 * A chunk generated before stamping existed was never watched, so it is only ever given features, never regenerated.
 */
public final class WorldUpdates {
    public static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    /** On a chunk: the newest world update when it was generated, or when it last caught up. */
    public static final Supplier<AttachmentType<Integer>> EPOCH = TYPES.register("world_epoch",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build());

    /** On a chunk: present once it has been used, so an update never regenerates it. */
    public static final Supplier<AttachmentType<Boolean>> SETTLED = TYPES.register("settled",
            () -> AttachmentType.builder(() -> true).serialize(Codec.BOOL).build());

    private static final String EPOCH_KEY = ExileCore.MODID + ":world_epoch";
    private static final String SETTLED_KEY = ExileCore.MODID + ":settled";
    private static final String ATTACHMENTS = AttachmentHolder.ATTACHMENTS_NBT_KEY;
    private static final AtomicInteger REGENERATED = new AtomicInteger();
    private static final AtomicInteger RENAMED = new AtomicInteger();

    private static volatile WorldUpdateLedger ledger = WorldUpdateLedger.EMPTY;

    /** {@code ChunkMap}, through its mixin: its level. */
    public interface MapLevel {
        ServerLevel exile$level();
    }

    /** {@code ServerLevel}, through its mixin: its entity section manager. */
    public interface LevelEntities {
        PersistentEntitySectionManager<Entity> exile$entities();
    }

    private WorldUpdates() {}

    public static void init(IEventBus modBus) {
        TYPES.register(modBus);
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> {
            ledger = WorldUpdateFiles.load(e.getServer().getResourceManager());
            REGENERATED.set(0);
            RENAMED.set(0);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            if (REGENERATED.get() > 0) {
                ExileCore.LOGGER.info("World updates: {} unused chunks generated afresh this run", REGENERATED.get());
            }
            if (RENAMED.get() > 0) {
                ExileCore.LOGGER.info("World updates: cut mods' blocks renamed in {} chunks this run", RENAMED.get());
            }
            ledger = WorldUpdateLedger.EMPTY;
        });
        FeatureReplay.init();
    }

    /** The ledger the running server read as it started (empty between servers). */
    public static WorldUpdateLedger ledger() { return ledger; }

    public static String dimension(ServerLevel level) { return level.dimension().location().toString(); }

    /**
     * Marks a chunk as used, so a later update places features into it rather than generating it afresh. Anything
     * that builds in the world with no player near calls this (town roads do); ticking chunks are marked already.
     */
    public static void settle(ChunkAccess chunk) {
        if (!chunk.hasData(SETTLED.get())) chunk.setData(SETTLED.get(), true);
    }

    /** Stamps a chunk being generated now with the newest epoch. */
    public static void stamp(ChunkAccess fresh) { fresh.setData(EPOCH.get(), ledger.latest()); }

    /** The epoch a loaded chunk was generated or last caught up under; {@link WorldUpdateLedger#UNSTAMPED} if none. */
    public static int epochOf(ChunkAccess chunk) {
        Integer epoch = chunk.getExistingDataOrNull(EPOCH.get());
        return epoch == null ? WorldUpdateLedger.UNSTAMPED : epoch;
    }

    public static Stamp stampOf(ChunkAccess chunk, long inhabitedTicks) {
        return new Stamp(epochOf(chunk), chunk.hasData(SETTLED.get()), inhabitedTicks);
    }

    /** A stored chunk's stamp, from its full tag or from a {@link #probe()}'s result. */
    static Stamp stampOf(CompoundTag chunk) {
        CompoundTag attachments = chunk.getCompound(ATTACHMENTS);
        int epoch = attachments.contains(EPOCH_KEY, Tag.TAG_INT) ? attachments.getInt(EPOCH_KEY) : WorldUpdateLedger.UNSTAMPED;
        return new Stamp(epoch, attachments.contains(SETTLED_KEY), chunk.getLong("InhabitedTime"));
    }

    /** Reads only what {@link #stampOf(CompoundTag)} needs from a stored chunk. */
    static CollectFields probe() {
        return new CollectFields(new FieldSelector(LongTag.TYPE, "InhabitedTime"),
                new FieldSelector(ATTACHMENTS, IntTag.TYPE, EPOCH_KEY),
                new FieldSelector(ATTACHMENTS, ByteTag.TYPE, SETTLED_KEY));
    }

    /** Whether any stored chunk in this level could be regenerated: lets the read and scan hooks skip all work. */
    public static boolean active(ServerLevel level) { return ledger.latest(dimension(level)) > 0; }

    /** Whether a stored chunk is dropped to generate afresh. Safe off the server thread. */
    static boolean regenerates(ServerLevel level, CompoundTag chunk) {
        return ledger.regenerates(dimension(level), stampOf(chunk));
    }

    /**
     * The chunk read hook: a stale chunk nothing used reads as missing, so it generates afresh, and the creatures
     * saved with it are deleted so the new generation's don't join them. Any other stale chunk has its cut mods'
     * blocks renamed to their replacements ({@link BlockRenames}); the catch-up then stamps it current, and it is
     * saved renamed. Runs on the storage threads.
     */
    public static Optional<CompoundTag> filter(ServerLevel level, ChunkPos pos, Optional<CompoundTag> chunk) {
        if (chunk.isEmpty()) return chunk;
        if (!regenerates(level, chunk.get())) {
            rename(level, pos, chunk.get());
            return chunk;
        }
        PersistentEntitySectionManager<Entity> sections = ((LevelEntities) level).exile$entities();
        if (((EntitySectionsAccess) sections).exile$permanentStorage() instanceof EntityStorage entities) {
            ((EntityStorageAccess) entities).exile$regions().write(pos, null);
        }
        if (REGENERATED.getAndIncrement() == 0) {
            ExileCore.LOGGER.info("World updates: generating unused land in {} afresh under epoch {} (first: {})",
                    dimension(level), ledger.latest(dimension(level)), pos);
        }
        return Optional.empty();
    }

    /** Renames the cut mods' blocks a kept stale chunk still holds, as its updates say. */
    private static void rename(ServerLevel level, ChunkPos pos, CompoundTag chunk) {
        Map<String, String> renames = ledger.renames(dimension(level), stampOf(chunk).epoch());
        if (renames.isEmpty()) return;
        int changed = BlockRenames.apply(chunk, renames);
        if (changed > 0 && RENAMED.getAndIncrement() == 0) {
            ExileCore.LOGGER.info("World updates: renaming cut mods' blocks in old land in {} (first: {})",
                    dimension(level), pos);
        }
    }
}
