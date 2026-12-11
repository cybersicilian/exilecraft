package com.cybersicilian.exile_genomics.library;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.holder.HolderItem;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_genomics.ExileGenomics;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The seed library (#2684; docs/holders.md § Seed library): a cabinet of drawers that keeps seeds and saplings of
 * every kind, past what a seed packet holds, each line whole (genome, line name, components).
 * <ul>
 *   <li>Use it with a seed packet or with anything a packet takes ({@code #exile_genomics:packetable}) to put it in.</li>
 *   <li>Sneak-use it with an empty hand to empty every packet and loose seed you carry into it.</li>
 *   <li>Use it with an empty hand (or holding anything else) and its lines stand up on a board over it
 *   ({@code client/SeedShelf}): a picture and count per line, searchable from the plate, the genes written beside the
 *   name while you carry a Breeder's Loupe. Use a line to take a seed packet of it; sneak-use for one loose stack.</li>
 *   <li>Hoppers, funnels and pipes feed it loose seeds, and whole packets; nothing is pulled out of it.</li>
 *   <li>Broken, it drops everything packed in seed packets.</li>
 * </ul>
 */
public final class SeedLibrary {
    /** How close you must stand to take from the board. */
    private static final double REACH_SQR = 8 * 8;
    static final TagKey<Item> PACKETABLE = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileGenomics.MODID, "packetable"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileGenomics.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileGenomics.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileGenomics.MODID);

    public static final DeferredBlock<SeedLibraryBlock> BLOCK = BLOCKS.register("seed_library", () -> new SeedLibraryBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).ignitedByLava()));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SeedLibraryEntity>> ENTITY = BLOCK_ENTITIES.register("seed_library",
            () -> BlockEntityType.Builder.of(SeedLibraryEntity::new, BLOCK.get()).build(null));

    private SeedLibrary() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) ->
                e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ENTITY.get(), (be, side) -> be.hopper()));
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(LibraryPayloads.View.TYPE, LibraryPayloads.View.CODEC, (m, ctx) -> ctx.enqueueWork(
                        () -> com.cybersicilian.exile_genomics.library.client.SeedShelf.accept(m)))
                .playToServer(LibraryPayloads.Take.TYPE, LibraryPayloads.Take.CODEC, (m, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer sp) take(sp, m);
                })));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(ITEM.get());
        });
    }

    /** Whether the library takes {@code stack} loose: what a seed packet takes, and not a holder. */
    static boolean takes(ItemStack stack) {
        return !stack.isEmpty() && stack.is(PACKETABLE) && !HolderItem.is(stack);
    }

    /** Whether {@code held} is something the library takes in a hand use. */
    static boolean accepts(ItemStack held) {
        return takes(held) || held.is(ExileGenomics.SEED_PACKET.get());
    }

    /** Empty-hand use: stand the board up, or say it is empty. */
    static void open(ServerPlayer player, SeedLibraryEntity library) {
        if (library.isEmpty()) {
            Cue.no(player, library.getBlockPos(), Why.EMPTY);
            return;
        }
        player.level().playSound(null, library.getBlockPos(), SoundEvents.CHISELED_BOOKSHELF_PICKUP, SoundSource.BLOCKS, 0.6f, 1f);
        send(player, library, true);
    }

    /** Use with a packet or a seed in hand: as much of it as fits goes in. */
    static void put(ServerPlayer player, SeedLibraryEntity library, ItemStack held) {
        int n = held.is(ExileGenomics.SEED_PACKET.get()) ? library.insertPacket(held) : library.insert(held);
        done(player, library, n);
    }

    /** Sneak-use with an empty hand: every packet and loose seed in your own 36 slots goes in, as far as it fits. */
    static void putAll(ServerPlayer player, SeedLibraryEntity library) {
        int n = 0;
        for (ItemStack s : player.getInventory().items) {
            if (s.is(ExileGenomics.SEED_PACKET.get())) n += library.insertPacket(s);
            else if (takes(s)) n += library.insert(s);
        }
        if (n > 0) player.getInventory().setChanged();
        done(player, library, n);
    }

    private static void done(ServerPlayer player, SeedLibraryEntity library, int moved) {
        BlockPos pos = library.getBlockPos();
        if (moved == 0) {
            Cue.no(player, pos, Why.FULL);
            return;
        }
        player.level().playSound(null, pos, SoundEvents.CHISELED_BOOKSHELF_INSERT, SoundSource.BLOCKS, 0.6f, 1.1f);
        send(player, library, false);
    }

    static void take(ServerPlayer player, LibraryPayloads.Take msg) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = msg.pos();
        if (player.isSpectator() || !level.isLoaded(pos) || player.distanceToSqr(pos.getCenter()) > REACH_SQR) return;
        if (!(level.getBlockEntity(pos) instanceof SeedLibraryEntity library)) return;
        int index = -1;
        List<com.cybersicilian.exile_core.holder.HolderLines.Line> lines = library.lines();
        for (int i = 0; i < lines.size(); i++) if (lines.get(i).matches(msg.item())) { index = i; break; }
        ItemStack got = index < 0 ? ItemStack.EMPTY
                : msg.stack() ? library.take(index, lines.get(index).item().getMaxStackSize()) : library.takePacket(index);
        if (got.isEmpty()) {
            Cue.no(player, pos, Why.EMPTY);
        } else {
            if (!player.getInventory().add(got) && !got.isEmpty()) player.drop(got, false);
            level.playSound(null, pos, SoundEvents.BUNDLE_REMOVE_ONE, SoundSource.BLOCKS, 0.6f, 1f);
        }
        send(player, library, false);
    }

    private static void send(ServerPlayer player, SeedLibraryEntity library, boolean show) {
        ToClient.send(player, new LibraryPayloads.View(library.getBlockPos(), show, List.copyOf(library.lines())));
    }
}
