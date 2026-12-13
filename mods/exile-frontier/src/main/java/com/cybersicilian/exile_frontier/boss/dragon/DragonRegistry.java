package com.cybersicilian.exile_frontier.boss.dragon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.layer.LayerFight;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import com.cybersicilian.exile_frontier.mixin.EnderDragonPhaseInvoker;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.EndPlatformFeature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Ender Dragon rework's own registers (docs/bosses/11-ender-dragon.md; #2295): the Seal winch, the Seal Shard,
 * dragon membrane and the Seal harness made of them (#3455), the dragon phase the fight flies it in, and the
 * listeners that lay {@link DragonSeal} over the End's dragon, keep its body from breaking the island, keep endermen
 * out, drop no experience and bring the fallen back on the landing platform. Its trophy is Exile Tinkers' Perch
 * Crystal, which rides on the fight's loot table. {@code ExileFrontier} calls {@link #register}.
 */
public final class DragonRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    /** The one phase the Seal's dragon flies in; made on both sides, in the same order, as vanilla's own are. */
    public static final EnderDragonPhase<SealPhase> SEAL_PHASE = EnderDragonPhaseInvoker.exileFrontier$create(SealPhase.class, "ExileSeal");

    public static final DeferredBlock<SealWinchBlock> SEAL_WINCH = BLOCKS.registerBlock("seal_winch", SealWinchBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F).noLootTable()
                    .sound(SoundType.CHAIN).pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> SEAL_WINCH_ITEM = ITEMS.registerSimpleBlockItem("seal_winch", SEAL_WINCH);
    /** The Seal Shard: the core. Hardmode's key (the boss ladder sets the flag on the kill). */
    public static final DeferredItem<Item> SEAL_SHARD = ITEMS.registerSimpleItem("seal_shard", new Item.Properties().rarity(Rarity.EPIC));
    /** Dragon membrane: Act 8's boss material (maille; Exile Tinkers' material of the same name, trait Wingbeat). */
    public static final DeferredItem<Item> DRAGON_MEMBRANE = ITEMS.registerSimpleItem("dragon_membrane", new Item.Properties().rarity(Rarity.RARE));
    /** The Seal harness: a Seal Shard strapped in dragon membrane; buckled on, it opens a place in the accessory pool. */
    public static final DeferredItem<SealHarnessItem> SEAL_HARNESS = ITEMS.registerItem("seal_harness", SealHarnessItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    private DragonRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(DragonRegistry::tab);
        LayerFights.kind(DragonSeal.KIND, DragonSeal::new);
        NeoForge.EVENT_BUS.register(DragonRegistry.class);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(SEAL_WINCH_ITEM.get());
        event.accept(SEAL_SHARD.get());
        event.accept(DRAGON_MEMBRANE.get());
        event.accept(SEAL_HARNESS.get());
    }

    /** The End's dragon, new or read from disk with no fight kept for it, gets the Seal's fight; endermen stay out. */
    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.END) return;
        if (event.getEntity() instanceof EnderDragon dragon) {
            if (LayerFights.of(dragon, DragonSeal.class) == null) DragonSeal.begin(level, dragon);
        } else if (event.getEntity() instanceof EnderMan man && !event.loadedFromDisk()) {
            for (LayerFight fight : LayerFights.of(level).all()) {
                if (fight instanceof DragonSeal seal && seal.live() && seal.holds(man.position())) {
                    event.setCanceled(true);
                    return;
                }
            }
        }
    }

    /** A fitted Seal harness's pool slot is a transient modifier: set again once a second, and so after login and death. */
    @SubscribeEvent
    public static void harnessed(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) SealHarnessItem.pool(player);
    }

    /** Its body breaks only what players placed in the cylinder. */
    @SubscribeEvent
    public static void destroyed(LivingDestroyBlockEvent event) {
        if (!(event.getEntity() instanceof EnderDragon dragon)) return;
        DragonSeal seal = LayerFights.of(dragon, DragonSeal.class);
        if (seal != null && !seal.placed.forget(event.getPos())) event.setCanceled(true);
    }

    /** Vanilla's 12,000 experience is not dropped: Exile Core gives character experience on boss kills. */
    @SubscribeEvent
    public static void experience(LivingExperienceDropEvent event) {
        if (event.getEntity() instanceof EnderDragon) event.setDroppedExperience(0);
    }

    /** Who dies in a live fight comes back on the End's landing platform. */
    @SubscribeEvent
    public static void fell(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.serverLevel().dimension() != Level.END) return;
        for (LayerFight fight : LayerFights.of(player.serverLevel()).all()) {
            if (fight instanceof DragonSeal seal && seal.live() && seal.holds(player.position())) seal.fallen.add(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel end = player.server.getLevel(Level.END);
        if (end == null) return;
        for (LayerFight fight : LayerFights.of(end).all()) {
            if (!(fight instanceof DragonSeal seal) || !seal.fallen.remove(player.getUUID()) || !seal.live()) continue;
            BlockPos platform = ServerLevel.END_SPAWN_POINT;
            EndPlatformFeature.createEndPlatform(end, platform.below(), true);
            player.teleportTo(end, platform.getX() + 0.5, platform.getY(), platform.getZ() + 0.5, 90.0F, 0.0F);
            return;
        }
    }
}
