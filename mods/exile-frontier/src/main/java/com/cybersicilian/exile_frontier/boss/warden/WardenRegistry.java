package com.cybersicilian.exile_frontier.boss.warden;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.layer.LayerFight;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Warden rework's own registers (docs/bosses/09-warden.md; #2292): the Sculk Tuning Bell, the listener bud, its
 * carapace and its trophy, and the listeners that carry thrown things and shots to its {@link WardenFight}.
 * {@code ExileFrontier} calls {@link #register}.
 */
public final class WardenRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    public static final DeferredBlock<SculkTuningBellBlock> SCULK_TUNING_BELL = BLOCKS.registerBlock("sculk_tuning_bell",
            SculkTuningBellBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(3.0F, 1200.0F)
                    .sound(SoundType.SCULK_SHRIEKER).lightLevel(s -> s.getValue(SculkTuningBellBlock.DARK) ? 0 : 6)
                    .pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> SCULK_TUNING_BELL_ITEM = ITEMS.registerSimpleBlockItem("sculk_tuning_bell",
            SCULK_TUNING_BELL, new Item.Properties().rarity(Rarity.RARE));
    /**
     * A listener bud: a sculk bud the fight sprouts, doubling the noise of anyone within five blocks. One hit breaks it
     * (and is loud). A block, not a mob: it never moves and has no blow of its own (DESIGN-CALLS).
     */
    public static final DeferredBlock<Block> LISTENER_BUD = BLOCKS.registerSimpleBlock("listener_bud",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).instabreak().noLootTable().noOcclusion()
                    .sound(SoundType.SCULK_SENSOR).lightLevel(s -> 4).pushReaction(PushReaction.DESTROY));
    /** Warden carapace: Act 6's boss material (binding and armour; its Tinkers material is Exile Tinkers'). */
    public static final DeferredItem<Item> WARDEN_CARAPACE = ITEMS.registerSimpleItem("warden_carapace",
            new Item.Properties().rarity(Rarity.RARE));
    /** The Tendril Guard: its trophy, a crossguard drawn from its tendrils. */
    public static final DeferredItem<Item> TENDRIL_GUARD = ITEMS.registerSimpleItem("tendril_guard",
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    private static final ResourceLocation HEART = ResourceLocation.fromNamespaceAndPath("deeperdarker", "heart_of_the_deep");
    private static volatile Predicate<Player> silencer = p -> false;

    private WardenRegistry() {
    }

    /**
     * Names who makes no noise at all (Exile Tinkers' Hushed modifier registers its test here, as its Unbinding trait
     * does with {@code Tethers}); Frontier names no Tinkers type.
     */
    public static void registerSilencer(Predicate<Player> test) {
        Predicate<Player> before = silencer;
        silencer = p -> before.test(p) || test.test(p);
    }

    static boolean silent(Player player) {
        return silencer.test(player);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(WardenRegistry::tab);
        LayerFights.kind(WardenFight.KIND, WardenFight::new);
        NeoForge.EVENT_BUS.register(WardenRegistry.class);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(SCULK_TUNING_BELL_ITEM.get());
        event.accept(WARDEN_CARAPACE.get());
        event.accept(TENDRIL_GUARD.get());
    }

    /** A bow or crossbow loosed, a thing thrown: five noise to whoever loosed it in a Warden's plaza. */
    @SubscribeEvent
    public static void loosed(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!(event.getEntity() instanceof Projectile shot) || !(shot.getOwner() instanceof Player player)) return;
        for (LayerFight fight : LayerFights.of(level).all()) {
            if (fight instanceof WardenFight warden && warden.holds(player.position())) warden.noisy(level, player, 5.0F);
        }
    }

    /** Where a thrown thing lands is a decoy: a noise of 25 (40 for a lone player) for 40 ticks. */
    @SubscribeEvent
    public static void landed(ProjectileImpactEvent event) {
        if (!(event.getProjectile().level() instanceof ServerLevel level)) return;
        if (event.getRayTraceResult().getType() == HitResult.Type.MISS) return;
        for (LayerFight fight : LayerFights.of(level).all()) {
            if (!(fight instanceof WardenFight warden) || !warden.holds(event.getRayTraceResult().getLocation())) continue;
            if (event.getProjectile().getOwner() != null && event.getProjectile().getOwner().getUUID().equals(warden.boss)) continue;
            warden.noise.decoy(event.getRayTraceResult().getLocation(), warden.solo(level) ? 40.0F : 25.0F, level.getGameTime(), 40);
        }
    }

    /**
     * The Echo Heart is the bell's Warden's and nobody else's: Deeper and Darker hangs its Heart of the Deep on every
     * Warden, so it is taken out of any Warden's own drops here. The fight's table gives the hearts (per player on a
     * first kill), and a shrieker's Warden stays a hazard with nothing to farm.
     */
    @SubscribeEvent
    public static void drops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Warden)) return;
        event.getDrops().removeIf(item -> HEART.equals(BuiltInRegistries.ITEM.getKey(item.getItem().getItem())));
    }
}
