package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.holder.HolderLines;
import com.cybersicilian.exile_core.holder.HolderType;
import com.mojang.serialization.MapCodec;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Pinned packets (docs/holders.md): sneak-use a seed packet on the top of a fence post and it stays there, pinned like
 * a gardener's marker. It names the plot's line: a ripe crop of its kind within {@link #REACH} blocks is replanted
 * from the packet's selected line when it is harvested, and the packet pays the seed.
 * <ul>
 *   <li>Harvested by a replanting harvester (RightClickHarvest, Create): the crop left standing takes the pinned
 *   line's genes, and the seed the harvester took back drops beside it.</li>
 *   <li>Broken: the pinned line's seed is planted in the empty farmland.</li>
 *   <li>An empty packet replants nothing. Right-click the pin with an empty hand to take the packet back; breaking it
 *   drops the packet.</li>
 *   <li>Seed Vault ({@code farming.seed_vault}, Ian's re-aim of 2026-12-11, #3036): a packet pinned by a farmer who
 *   holds the perk is vaulted. It replants from its line and pays no seed, so the pinned line never runs out.</li>
 * </ul>
 * Hired farmhands (Exile Command's fields) ask {@link #draw}.
 */
public final class PinnedPackets {
    /** How far a pin reaches, sideways; one block up or down. */
    public static final int REACH = 4;

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileGenomics.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileGenomics.MODID);

    public static final DeferredBlock<PinBlock> PIN = BLOCKS.register("pinned_packet",
            () -> new PinBlock(BlockBehaviour.Properties.of().noCollission().instabreak().sound(net.minecraft.world.level.block.SoundType.GRASS).noOcclusion()));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Pin>> PIN_ENTITY = BLOCK_ENTITIES.register("pinned_packet",
            () -> BlockEntityType.Builder.of(Pin::new, PIN.get()).build(null));

    /** Crops harvested this tick that a pin covers, checked once the harvester is done. */
    private static final Map<Level, Map<BlockPos, Pending>> PENDING = new ConcurrentHashMap<>();

    record Pending(BlockPos pin, Block crop, ItemStack reserved, Item seed) {}

    private PinnedPackets() {}

    static void register(net.neoforged.bus.api.IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, PinnedPackets::onPin);
        NeoForge.EVENT_BUS.addListener(PinnedPackets::onLevelTick);
    }

    /** Sneak-use a packet on a fence post's top: it is pinned there. */
    static void onPin(PlayerInteractEvent.RightClickBlock e) {
        Player p = e.getEntity();
        ItemStack held = e.getItemStack();
        if (!p.isShiftKeyDown() || !held.is(ExileGenomics.SEED_PACKET.get()) || e.getFace() != Direction.UP) return;
        Level level = e.getLevel();
        BlockPos post = e.getPos(), at = post.above();
        if (!level.getBlockState(post).is(BlockTags.FENCES) || !level.getBlockState(at).canBeReplaced()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (level.isClientSide) return;
        level.setBlock(at, PIN.get().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof Pin pin) {
            pin.vaulted = p instanceof net.minecraft.server.level.ServerPlayer farmer
                    && com.cybersicilian.exile_core.event.NicheActs.real(farmer)
                    && com.cybersicilian.exile_core.skills.ExileSkills.has(farmer, com.cybersicilian.exile_core.skills.FarmPerks.SEED_VAULT);
            pin.set(held.copy());
            held.shrink(held.getCount());
            if (pin.vaulted && level instanceof ServerLevel server) com.cybersicilian.exile_core.cue.Cue.done(server, at);
        }
        level.playSound(null, at, SoundEvents.BUNDLE_INSERT, SoundSource.BLOCKS, 0.8F, 1.2F);
    }

    /**
     * From {@link CropHarvest}: a ripe crop of {@code seed}'s kind at {@code pos} was harvested. If a pin covers it, the
     * crop is replanted from the pin once the harvester is done.
     */
    static void harvested(ServerLevel level, BlockPos pos, BlockState crop, Item seed, java.util.List<ItemStack> drops) {
        find(level, pos, seed).ifPresent(pin -> {
            // Keep the actual first seed, including the food components on a clonal crop.
            ItemStack reserved = drops.stream().filter(s -> !s.isEmpty() && s.is(seed)).findFirst()
                    .map(s -> s.copyWithCount(1)).orElse(ItemStack.EMPTY);
            PENDING.computeIfAbsent(level, l -> new ConcurrentHashMap<>())
                    .put(pos.immutable(), new Pending(pin, crop.getBlock(), reserved, seed));
        });
    }

    /** A real planting before the queued replant settles the plot without spending a second seed. */
    static void placed(ServerLevel level, BlockPos pos) {
        Map<BlockPos, Pending> due = PENDING.get(level);
        if (due != null) due.remove(pos);
    }

    static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        Map<BlockPos, Pending> due = PENDING.remove(level);
        if (due != null) due.forEach((pos, p) -> replant(level, pos, p));
    }

    static void replant(ServerLevel level, BlockPos pos, Pending p) {
        BlockState now = level.getBlockState(pos);
        boolean standing = now.is(p.crop()) && now.getBlock() instanceof CropBlock c && c.getAge(now) == 0;
        boolean empty = now.isAir() && level.getBlockState(pos.below()).is(Blocks.FARMLAND);
        if (!standing && !empty) return;
        if (empty && !(p.seed() instanceof BlockItem)) return;
        ItemStack seed = drawAt(level, p.pin(), p.seed());
        if (seed.isEmpty()) return;
        if (standing) {   // the harvester replanted from the drops: the pin's line grows instead, and its seed comes back
            if (!p.reserved().isEmpty()) Block.popResource(level, pos, p.reserved());
        } else {
            BlockState planted = ((BlockItem) p.seed()).getBlock().defaultBlockState();
            if (!planted.canSurvive(level, pos) || !level.setBlock(pos, planted, Block.UPDATE_ALL)) {
                if (level.getBlockEntity(p.pin()) instanceof Pin pin && !pin.vaulted) Block.popResource(level, pos, seed);
                return;
            }
            now = planted;
        }
        CropGenetics.planted(level, pos, now, seed);
    }

    /** The nearest pin within reach of {@code crop} whose packet holds {@code seed}'s kind. */
    static Optional<BlockPos> find(Level level, BlockPos crop, Item seed) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos q : BlockPos.betweenClosed(crop.offset(-REACH, -1, -REACH), crop.offset(REACH, 1, REACH))) {
            if (!level.getBlockState(q).is(PIN.get()) || !(level.getBlockEntity(q) instanceof Pin pin) || !pin.holds(seed)) continue;
            double d = q.distSqr(crop);
            if (d < bestD) {
                bestD = d;
                best = q.immutable();
            }
        }
        return Optional.ofNullable(best);
    }

    /**
     * One seed of the pinned line for a crop of {@code seed}'s kind at {@code crop}, taken from the nearest pin; or
     * empty. For farmhands (#2713, through {@code CropTraits.pinnedSeed}): the farmhand plants it itself, so a replant
     * its harvest queued for this spot is dropped and the pin pays once.
     */
    public static ItemStack draw(ServerLevel level, BlockPos crop, Item seed) {
        ItemStack one = find(level, crop, seed).map(pin -> drawAt(level, pin, seed)).orElse(ItemStack.EMPTY);
        if (!one.isEmpty()) placed(level, crop);
        return one;
    }

    /** Harvesters that do their own replanting settle the pin here, before spending a loose seed. */
    static boolean plantPinned(ServerLevel level, BlockPos pos, BlockState young, Item seed) {
        BlockState before = level.getBlockState(pos);
        if ((!before.isAir() && !before.is(young.getBlock())) || !young.canSurvive(level, pos)) return false;
        if (CropGenetics.seedItem(level, pos, young) != seed) return false;
        // CropHarvest already searched the 9 x 3 x 9 area for bred crops, including misses.
        Pending pending = PENDING.getOrDefault(level, Map.of()).get(pos);
        BlockPos at;
        if (pending != null && pending.seed() == seed && pending.crop() == young.getBlock()) at = pending.pin();
        else if (CropGenetics.bred(level, young)) return false;
        else at = find(level, pos, seed).orElse(null);
        if (at == null || !(level.getBlockEntity(at) instanceof Pin pin)) return false;
        ItemStack original = pin.packet;
        ItemStack one = drawAt(level, at, seed);
        if (one.isEmpty()) return false;
        if (!level.setBlockAndUpdate(pos, young)) {
            if (!pin.vaulted) pin.set(original);
            return false;
        }
        placed(level, pos);
        CropGenetics.planted(level, pos, young, one);
        return true;
    }

    static ItemStack drawAt(Level level, BlockPos pinPos, Item seed) {
        if (!(level.getBlockEntity(pinPos) instanceof Pin pin) || !pin.holds(seed)) return ItemStack.EMPTY;
        Optional<HolderType> type = HolderType.of(level.registryAccess(), pin.packet.getItem());
        if (type.isEmpty()) return ItemStack.EMPTY;
        HolderLines.Mutable m = new HolderLines.Mutable(HolderItem.lines(pin.packet), type.get());
        ItemStack one = m.takeSelected(1);
        if (pin.vaulted) return one;   // Seed Vault: the line is copied, never spent
        ItemStack packet = pin.packet.copy();
        if (m.isEmpty()) packet = ItemStack.EMPTY;
        else packet.set(com.cybersicilian.exile_core.holder.Holders.LINES.get(), m.toImmutable());
        pin.set(packet);
        return one;
    }

    /** The pin: a packet on a post. Drawn by the client's block entity renderer; the block itself has no model. */
    public static final class PinBlock extends BaseEntityBlock {
        static final MapCodec<PinBlock> CODEC = simpleCodec(PinBlock::new);
        static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 9, 11);

        public PinBlock(Properties p) {
            super(p);
        }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() {
            return CODEC;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Pin(pos, state);
        }

        @Override
        protected RenderShape getRenderShape(BlockState state) {
            return RenderShape.ENTITYBLOCK_ANIMATED;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override
        protected boolean canSurvive(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).is(BlockTags.FENCES);
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction dir, BlockState other, net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos otherPos) {
            return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
        }

        /** Right-click with an empty hand: the packet comes back. */
        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof Pin pin)) return InteractionResult.PASS;
            if (!level.isClientSide) {
                ItemStack packet = pin.packet.copy();
                pin.set(ItemStack.EMPTY);
                level.removeBlock(pos, false);
                if (!packet.isEmpty() && !player.addItem(packet)) Block.popResource(level, pos, packet);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
            if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof Pin pin && !pin.packet.isEmpty())
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, pin.packet.copy());
            super.onRemove(state, level, pos, next, moved);
        }
    }

    /** The packet on the pin. Synced to clients so the renderer shows it. */
    public static final class Pin extends BlockEntity {
        ItemStack packet = ItemStack.EMPTY;
        /** Pinned by a Seed Vault farmer: it replants without paying a seed. */
        boolean vaulted;

        public Pin(BlockPos pos, BlockState state) {
            super(PIN_ENTITY.get(), pos, state);
        }

        public ItemStack packet() {
            return packet;
        }

        public boolean vaulted() {
            return vaulted;
        }

        /** Marks the pin as a Seed Vault farmer's (or not), as pinning does. */
        public void vault(boolean on) {
            vaulted = on;
            setChanged();
        }

        boolean holds(Item seed) {
            HolderLines c = HolderItem.lines(packet);
            return !c.isEmpty() && c.kind().equals(BuiltInRegistries.ITEM.getKey(seed).toString());
        }

        public void set(ItemStack stack) {
            packet = stack;
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            if (!packet.isEmpty()) tag.put("packet", packet.save(registries));
            if (vaulted) tag.putBoolean("vaulted", true);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            packet = tag.contains("packet") ? ItemStack.parseOptional(registries, tag.getCompound("packet")) : ItemStack.EMPTY;
            vaulted = tag.getBoolean("vaulted");
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            return saveWithoutMetadata(registries);
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
