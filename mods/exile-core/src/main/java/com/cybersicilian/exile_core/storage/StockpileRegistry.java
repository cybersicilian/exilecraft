package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.storage.client.RopeGuide;
import com.cybersicilian.exile_core.storage.client.StockpileClient;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The roped stockpile (Ian, 29 Nov 2026: "instead of stockpile stakes, we can place sticks and use cordage"): stick
 * posts planted by using a stick while standing, cordage strung post to post ({@link Ropes}), piles of up to
 * {@code per_cell} blocks in a cell ({@link StockpilePileBlock}), the stake view's messages and the watcher that keeps
 * sizes and tallies live. Kept apart from {@link StorageRegistry}, which another line of work owns; the old stake
 * block stays registered there so old worlds load, and turns into a post ({@link StockpileStakeBlockEntity}).
 */
public final class StockpileRegistry {
    private StockpileRegistry() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    /** What ties stockpile posts: plant fibre cordage, string and the like. */
    public static final TagKey<Item> CORDAGE = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "cordage"));

    public static final DeferredBlock<StickPostBlock> STICK_POST = BLOCKS.registerBlock("stick_post", StickPostBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.3f).sound(SoundType.WOOD).noOcclusion()
                    .pushReaction(PushReaction.DESTROY).ignitedByLava());
    public static final Supplier<BlockEntityType<StickPostBlockEntity>> STICK_POST_BE = BLOCK_ENTITIES.register("stick_post",
            () -> BlockEntityType.Builder.of(StickPostBlockEntity::new, STICK_POST.get()).build(null));

    public static final DeferredBlock<StockpilePileBlock> PILE = BLOCKS.registerBlock("stockpile_pile", StockpilePileBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.4f).sound(SoundType.GRAVEL).noOcclusion()
                    .pushReaction(PushReaction.BLOCK));
    public static final Supplier<BlockEntityType<StockpilePileBlockEntity>> PILE_BE = BLOCK_ENTITIES.register("stockpile_pile",
            () -> BlockEntityType.Builder.of(StockpilePileBlockEntity::new, PILE.get()).build(null));

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        Ropes.ATTACHMENTS.register(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(StockpilePayloads.HeldRope.TYPE, StockpilePayloads.HeldRope.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> RopeGuide.held(msg)))
                .playToServer(StockpilePayloads.ReleaseRope.TYPE, StockpilePayloads.ReleaseRope.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> {
                            if (ctx.player() instanceof ServerPlayer sp) Ropes.release(sp);
                        }))
                .versioned("2")
                .playToClient(StockpilePayloads.View.TYPE, StockpilePayloads.View.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> StockpileClient.openView(msg)))
                .playToServer(StockpilePayloads.Take.TYPE, StockpilePayloads.Take.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> {
                            if (ctx.player() instanceof ServerPlayer sp) StockpileView.take(sp, msg);
                        })));
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(StockpileGameTest.class));
        NeoForge.EVENT_BUS.register(new StockpileWatcher());
        NeoForge.EVENT_BUS.register(new StockpileEvents());
        Ropes.listen();
    }
}
