package com.cybersicilian.exile_frontier.boss.wither;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.layer.LayerFight;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * The Wither rework's own registers (docs/bosses/10-wither.md; #2293): the Tithe Court's blocks and its structure,
 * Tithebone and the Tithe Jaw, and the listeners that lay {@link WitherTithe} over a Wither called on a court's dais,
 * keep the court whole against its blasts, and hold a denied player's healing. {@code ExileFrontier} calls
 * {@link #register}.
 */
public final class WitherRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    private static BlockBehaviour.Properties court(MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).strength(-1.0F, 3600000.0F).noLootTable()
                .sound(SoundType.NETHER_BRICKS).pushReaction(PushReaction.BLOCK);
    }

    /** Tithe brick: the court's floor and walls. Boss-proof and never dug, like Foundry stone. */
    public static final DeferredBlock<Block> TITHE_BRICK = BLOCKS.registerSimpleBlock("tithe_brick", court(MapColor.NETHER));
    /** Tithe soil: the soul furrows and the posts' plates. Soul fire stands on it. */
    public static final DeferredBlock<Block> TITHE_SOIL = BLOCKS.registerSimpleBlock("tithe_soil",
            court(MapColor.COLOR_BROWN).sound(SoundType.SOUL_SOIL));
    /** The dais's middle block, where the steel T is inlaid: a Wither's frame wakes only over one. */
    public static final DeferredBlock<Block> TITHE_DAIS = BLOCKS.registerSimpleBlock("tithe_dais", court(MapColor.COLOR_BLACK));
    public static final DeferredBlock<TithePostBlock> TITHE_POST = BLOCKS.registerBlock("tithe_post", TithePostBlock::new,
            court(MapColor.COLOR_BLACK).lightLevel(s -> s.getValue(TithePostBlock.LIT) ? 10 : 0));
    public static final DeferredBlock<TitheGrateBlock> TITHE_GRATE = BLOCKS.registerBlock("tithe_grate", TitheGrateBlock::new,
            court(MapColor.COLOR_CYAN).noOcclusion().lightLevel(s -> 9).sound(SoundType.CHAIN));

    public static final DeferredItem<BlockItem> TITHE_BRICK_ITEM = ITEMS.registerSimpleBlockItem("tithe_brick", TITHE_BRICK);
    public static final DeferredItem<BlockItem> TITHE_SOIL_ITEM = ITEMS.registerSimpleBlockItem("tithe_soil", TITHE_SOIL);
    public static final DeferredItem<BlockItem> TITHE_DAIS_ITEM = ITEMS.registerSimpleBlockItem("tithe_dais", TITHE_DAIS);
    public static final DeferredItem<BlockItem> TITHE_POST_ITEM = ITEMS.registerSimpleBlockItem("tithe_post", TITHE_POST);
    /** Tithebone, the Wither's ribs: Act 7's boss material (binding and armour; its Tinkers material is Exile Tinkers'). */
    public static final DeferredItem<Item> TITHEBONE = ITEMS.registerSimpleItem("tithebone", new Item.Properties().rarity(Rarity.RARE));
    /** The Tithe Jaw: its trophy, an axe head shaped from the centre jaw. */
    public static final DeferredItem<Item> TITHE_JAW = ITEMS.registerSimpleItem("tithe_jaw",
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    private WitherRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TitheCourt.register(modBus);
        modBus.addListener(WitherRegistry::tab);
        LayerFights.kind(WitherTithe.KIND, WitherTithe::new);
        NeoForge.EVENT_BUS.register(WitherRegistry.class);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(TITHE_BRICK_ITEM.get());
        event.accept(TITHE_SOIL_ITEM.get());
        event.accept(TITHE_DAIS_ITEM.get());
        event.accept(TITHE_POST_ITEM.get());
        event.accept(TITHEBONE.get());
        event.accept(TITHE_JAW.get());
    }

    /** The dais block a frame at {@code skull} stands over (the T's foot is one block above it), or null. */
    public static @Nullable BlockPos daisUnder(Level level, BlockPos skull) {
        for (BlockPos p : BlockPos.betweenClosed(skull.offset(-2, -4, -2), skull.offset(2, -1, 2))) {
            if (level.getBlockState(p).is(TITHE_DAIS.get())) return p.immutable();
        }
        return null;
    }

    /**
     * Whether a Wither's frame may wake where its last skull was set ({@code WitherSkullBlockMixin}): only over a
     * Tithe Court's dais. Anywhere else the skull sits on the sand and the nearest player gets the wrong-place knock.
     */
    public static boolean mayWake(Level level, BlockPos skull) {
        if (daisUnder(level, skull) != null) return true;
        if (level instanceof ServerLevel server) {
            Player near = server.getNearestPlayer(skull.getX() + 0.5, skull.getY() + 0.5, skull.getZ() + 0.5, 8.0, false);
            if (near instanceof ServerPlayer player) Cue.no(player, skull, Why.PLACE);
        }
        return false;
    }

    /** A Wither that wakes over a dais is the court's: the fight is laid over it. */
    @SubscribeEvent
    public static void woke(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!(event.getEntity() instanceof WitherBoss wither)) return;
        if (LayerFights.of(wither, WitherTithe.class) != null) return;
        BlockPos dais = daisUnder(level, wither.blockPosition().above(2));
        if (dais != null) WitherTithe.begin(level, wither, dais);
    }

    /** The court stands through the fight: a blast takes only what players placed. */
    @SubscribeEvent
    public static void exploded(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (LayerFight fight : LayerFights.of(level).all()) {
            if (fight instanceof WitherTithe tithe) event.getAffectedBlocks().removeIf(tithe::keeps);
        }
    }

    /** Its body breaks only what players placed in the court. */
    @SubscribeEvent
    public static void destroyed(LivingDestroyBlockEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        for (LayerFight fight : LayerFights.of(level).all()) {
            if (fight instanceof WitherTithe tithe && tithe.keeps(event.getPos())) {
                event.setCanceled(true);
                return;
            }
        }
    }

    /** A ripened brand and an ash skull deny healing for a while. */
    @SubscribeEvent
    public static void healed(LivingHealEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        for (LayerFight fight : LayerFights.of(player.serverLevel()).all()) {
            if (fight instanceof WitherTithe tithe && tithe.denied(player)) {
                event.setCanceled(true);
                return;
            }
        }
    }
}
