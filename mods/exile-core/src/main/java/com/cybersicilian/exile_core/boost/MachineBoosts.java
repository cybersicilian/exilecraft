package com.cybersicilian.exile_core.boost;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.factory.MachineBoost;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Drive shards and echo cores (#1116): one upgrade slot on any machine an {@link Adapter} accepts, holding up to three
 * drive shards or one echo core ({@link MachineBoost} has the numbers). The slot is an attachment on the machine's
 * block entity, so it saves and goes with the block entity. Right-click a machine with a shard or a core to seat it;
 * use a screwdriver on it ({@link #SCREWDRIVERS}, #2690) to unscrew the slot's plate and take its contents back (the
 * screwdriver wears by one); breaking the machine drops them.
 *
 * <p>Each mod's machines join through an adapter, which applies power and output in that mod's own terms (Create:
 * stress through {@code KineticStressMixin}; Oritech: its speed and efficiency multipliers). An adapter whose machines
 * have no speed multiplier of their own asks for {@link Adapter#extraTicks()}: such a machine's ticker runs again as
 * often as the boost's speed asks, here, once per level tick. Pollution is the pollution table's: a boosted machine's
 * row scales with {@link MachineBoost#pollution()}, plus the table's {@code boost_per_minute} for the extra draw.
 */
public final class MachineBoosts {
    /** How one mod's machines take a boost. */
    public interface Adapter {
        /** Whether this block entity is a machine of this mod that can hold a boost. */
        boolean accepts(BlockEntity be);

        /** Whether speed comes from extra ticks (the mod has no speed multiplier to scale). */
        default boolean extraTicks() { return false; }

        /** Told after the slot changed, so the mod can refresh what it caches (Create's network stress). */
        default void changed(BlockEntity be) {}
    }

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    /** Screwdrivers ({@code #exile_core:tools/screwdrivers}; the Tinkers screwdriver, #2333): what opens the slot. */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> SCREWDRIVERS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "tools/screwdrivers"));
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    public static final DeferredItem<BoostItem> DRIVE_SHARD = ITEMS.register("drive_shard",
            () -> new BoostItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON), false));
    public static final DeferredItem<BoostItem> ECHO_CORE = ITEMS.register("echo_core",
            () -> new BoostItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant(), true));

    static final Codec<MachineBoost> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(0, MachineBoost.MAX_SHARDS).optionalFieldOf("shards", 0).forGetter(MachineBoost::shards),
            Codec.BOOL.optionalFieldOf("echo", false).forGetter(MachineBoost::echo)
    ).apply(i, MachineBoost::new));

    /** The slot on a machine's block entity; {@link MachineBoost#NONE} when empty. */
    public static final Supplier<AttachmentType<MachineBoost>> SLOT = ATTACHMENTS.register("machine_boost",
            () -> AttachmentType.builder(() -> MachineBoost.NONE).serialize(CODEC).build());

    private static final List<Adapter> ADAPTERS = new CopyOnWriteArrayList<>();
    /** Machines with extra ticks owed, per level: position to the fraction of a tick carried over. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, Double>> RUSHED = new ConcurrentHashMap<>();

    private MachineBoosts() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                e.accept(DRIVE_SHARD);
                e.accept(ECHO_CORE);
            }
        });
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(MachineBoostGameTest.class));
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener(MachineBoosts::onUse);
        game.addListener((BlockEvent.BreakEvent e) -> {
            if (e.getLevel() instanceof ServerLevel level) dropSlot(level, e.getPos());
        });
        game.addListener((ChunkEvent.Load e) -> {
            if (e.getLevel() instanceof ServerLevel level && e.getChunk() instanceof LevelChunk c) track(level, c);
        });
        game.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level) rush(level);
        });
        game.addListener((ServerStoppedEvent e) -> RUSHED.clear());
    }

    /** Adds a mod's machines; compat code calls this when its mod is loaded. */
    public static void addAdapter(Adapter a) { ADAPTERS.add(a); }

    /** For GameTests that stand a vanilla block in for a machine. */
    static void removeAdapter(Adapter a) { ADAPTERS.remove(a); }

    @Nullable
    public static Adapter adapter(BlockEntity be) {
        for (Adapter a : ADAPTERS) if (a.accepts(be)) return a;
        return null;
    }

    /** The boost on this block entity ({@link MachineBoost#NONE} if none). Cheap: no attachment means no lookup. */
    public static MachineBoost get(@Nullable BlockEntity be) {
        if (be == null || !be.hasData(SLOT)) return MachineBoost.NONE;
        return be.getData(SLOT);
    }

    /** Seats or clears the slot; tells the adapter and, for a ticked-faster machine, the rush list. */
    public static void set(BlockEntity be, MachineBoost boost) {
        if (boost.empty()) be.removeData(SLOT); else be.setData(SLOT, boost);
        be.setChanged();
        Adapter a = adapter(be);
        if (a != null) a.changed(be);
        if (be.getLevel() instanceof ServerLevel level) {
            Map<BlockPos, Double> m = RUSHED.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
            if (a != null && a.extraTicks() && boost.shards() > 0) m.putIfAbsent(be.getBlockPos().immutable(), 0.0);
            else m.remove(be.getBlockPos());
        }
    }

    /** Puts {@code stack} (a shard or a core) into the machine's slot; false (nothing taken) if it won't fit. */
    public static boolean seat(BlockEntity be, ItemStack stack) {
        if (!(stack.getItem() instanceof BoostItem item) || adapter(be) == null) return false;
        MachineBoost now = get(be);
        MachineBoost next = item.echo() ? now.withEcho() : now.withShard();
        if (next == null) return false;
        set(be, next);
        stack.shrink(1);
        return true;
    }

    /** Empties the slot and returns what it held. */
    public static List<ItemStack> takeOut(BlockEntity be) {
        MachineBoost b = get(be);
        if (b.empty()) return List.of();
        set(be, MachineBoost.NONE);
        return b.echo() ? List.of(new ItemStack(ECHO_CORE.get())) : List.of(new ItemStack(DRIVE_SHARD.get(), b.shards()));
    }

    /**
     * Unscrews the slot's plate with {@code driver} (a screwdriver) and hands {@code who} what it held; the screwdriver
     * wears by one. False, and nothing worn, when it is no screwdriver or the slot is empty.
     */
    public static boolean unscrew(BlockEntity be, ItemStack driver, com.cybersicilian.exile_core.work.Worker who) {
        if (!driver.is(SCREWDRIVERS) || get(be).empty()) return false;
        for (ItemStack s : takeOut(be)) who.receive(s);
        Beats.beat(who, WorkBeat.CRANK, "mechanical");
        who.use(driver);
        return true;
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || !(e.getLevel() instanceof ServerLevel level)) return;
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        BlockEntity be = level.getBlockEntity(e.getPos());
        if (be == null) return;
        ItemStack held = e.getItemStack();
        Vec3 at = Vec3.atCenterOf(e.getPos());
        if (held.getItem() instanceof BoostItem) {
            if (adapter(be) == null) return;   // not a machine: the item does nothing here
            if (seat(be, held)) Cue.burst(level, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.4f, ParticleTypes.ELECTRIC_SPARK, 8);
            else Cue.no(p, e.getPos(), Why.FULL);   // full, or the other kind is seated
        } else if (unscrew(be, held, com.cybersicilian.exile_core.work.Worker.of(p))) {
            level.playSound(null, e.getPos(), SoundEvents.CHAIN_STEP, net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 1.6f);
            Cue.burst(level, at, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.6f, 0.8f, ParticleTypes.SMOKE, 4);
        } else {
            return;
        }
        p.swing(InteractionHand.MAIN_HAND, true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    private static void dropSlot(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null || get(be).empty()) return;
        for (ItemStack s : takeOut(be)) Block.popResource(level, pos, s);
    }

    private static void track(ServerLevel level, LevelChunk chunk) {
        for (BlockEntity be : chunk.getBlockEntities().values()) {
            if (get(be).shards() == 0) continue;
            Adapter a = adapter(be);
            if (a != null && a.extraTicks()) {
                RUSHED.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>()).putIfAbsent(be.getBlockPos().immutable(), 0.0);
            }
        }
    }

    /** Extra ticks for rushed machines whose mod has no speed multiplier: speed 1.5 is one extra tick every other. */
    static void rush(ServerLevel level) {
        Map<BlockPos, Double> m = RUSHED.get(level.dimension());
        if (m == null || m.isEmpty()) return;
        for (Map.Entry<BlockPos, Double> e : m.entrySet()) {
            BlockPos pos = e.getKey();
            if (!level.isLoaded(pos) || !level.shouldTickBlocksAt(pos)) continue;
            BlockEntity be = level.getBlockEntity(pos);
            MachineBoost b = get(be);
            if (be == null || b.shards() == 0) {
                m.remove(pos);
                continue;
            }
            double carry = e.getValue() + b.speed() - 1;
            BlockEntityTicker<BlockEntity> ticker = ticker(level, be);
            for (; carry >= 1 && ticker != null; carry--) ticker.tick(level, pos, be.getBlockState(), be);
            e.setValue(carry);
        }
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static BlockEntityTicker<BlockEntity> ticker(ServerLevel level, BlockEntity be) {
        BlockState state = be.getBlockState();
        return (BlockEntityTicker<BlockEntity>) state.getTicker(level, (BlockEntityType<BlockEntity>) be.getType());
    }

    /** The block entity whose ticker is running on this thread, while it holds an echo core (Create's output hook). */
    private static final ThreadLocal<BlockEntity> ECHOING = new ThreadLocal<>();

    /** Marks {@code be} as ticking (null when its tick ends); only an echo-cored machine is remembered. */
    public static void ticking(@Nullable BlockEntity be) { ECHOING.set(be != null && get(be).echo() ? be : null); }

    /** Whether an echo-cored machine is ticking on this thread, so the recipe it rolls now doubles. */
    public static boolean echoTicking() { return ECHOING.get() != null; }

    /** Doubles each stack's count up to its stack size, for an echo core's output. */
    public static List<ItemStack> doubled(List<ItemStack> out) {
        return out.stream().map(s -> com.cybersicilian.exile_core.matter.SpecimenMachines.sample(s)
                ? s.copy() : s.copyWithCount(Math.min(s.getMaxStackSize(), s.getCount() * (int) MachineBoost.ECHO_OUTPUT))).toList();
    }
}
