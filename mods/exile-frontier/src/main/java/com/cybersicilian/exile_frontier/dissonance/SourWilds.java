package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_core.alchemy.FieldVerbs;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What stands on the Dissonance's sour ground (Ian, 2026-12-11: "the dissonance is terribly bland"; #3003's look pass).
 * Soured Resonance does not only stain the soil: it grows. Where the old forest stood, its trees have glassed into
 * chiming crystal (the {@link GlassedTreeFeature}), budding the shardglass clusters players mine for shardglass
 * ({@link SourGround#SHARDGLASS_CLUSTER}, #3296); shardglass spires lean out of the ground in clutches
 * ({@link ShardglassSpireFeature}); the land has split along sour rifts whose walls glitter with clusters and whose
 * floors breathe through swell vents ({@link SourRiftFeature}, {@link SwellVentBlock}); and the order's last line of
 * tuning posts still stands in a ring of green it keeps in tune ({@link TuningPostFeature}).
 *
 * <p>Verbs, not numbers: <b>ride</b> a swell vent out of a rift (or carry one home: it drops itself);
 * <b>tread softly</b>: sour ground rings under a running foot ({@link #ringingGround}), and what hunts there comes to
 * the sound, so a player crosses it at a walk or a crouch; <b>salvage</b> the posts' bellbronze edging and the chime
 * lilies they shelter, the two things that hold the front ({@link SourGround#HOLDS_TUNE}).
 *
 * <p>Palette (docs/bosses/03-splinter-matriarch.md § Palette): chitin ink-violet stone, cloudy lilac shardglass, and
 * Resonance's soft blue-white as the only light. On registers of its own so the Frontier's main registry does not grow.
 */
public final class SourWilds {
    private SourWilds() {
    }

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ExileFrontier.MOD_ID);

    /** Soured shardglass grown solid: the spires, the glassed trees. Cloudy lilac, lit faintly from within. */
    public static final DeferredBlock<Block> SOUR_SHARDGLASS = BLOCKS.registerSimpleBlock("sour_shardglass",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5F, 6.0F)
                    .sound(SoundType.AMETHYST).requiresCorrectToolForDrops().lightLevel(s -> 4));
    /** A vent the sour hum breathes through: it draws in, then swells and throws what stands on it into the air. */
    public static final DeferredBlock<SwellVentBlock> SWELL_VENT = BLOCKS.registerBlock("swell_vent",
            SwellVentBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(2.0F, 6.0F)
                    .sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(SwellVentBlock.DRAWING) ? 9 : 3).randomTicks());

    public static final DeferredItem<BlockItem> SOUR_SHARDGLASS_ITEM = ITEMS.registerSimpleBlockItem(SOUR_SHARDGLASS);
    public static final DeferredItem<BlockItem> SWELL_VENT_ITEM = ITEMS.registerSimpleBlockItem(SWELL_VENT,
            new Item.Properties());

    public static final Supplier<ShardglassSpireFeature> SHARDGLASS_SPIRE = FEATURES.register("shardglass_spire",
            () -> new ShardglassSpireFeature(NoneFeatureConfiguration.CODEC));
    public static final Supplier<GlassedTreeFeature> GLASSED_TREE = FEATURES.register("glassed_tree",
            () -> new GlassedTreeFeature(NoneFeatureConfiguration.CODEC));
    public static final Supplier<SourRiftFeature> SOUR_RIFT = FEATURES.register("sour_rift",
            () -> new SourRiftFeature(NoneFeatureConfiguration.CODEC));
    public static final Supplier<TuningPostFeature> TUNING_POSTS = FEATURES.register("tuning_posts",
            () -> new TuningPostFeature(NoneFeatureConfiguration.CODEC));

    /** The sounds (tools/sounds/dissonance_sounds.py); played by id, as the bosses' are, so none is registered. */
    static final SoundEvent HUM = BossSound.event("block.sour_shardglass.hum"),
            DRAW = BossSound.event("block.swell_vent.draw"),
            SWELL = BossSound.event("block.swell_vent.swell"),
            RING = BossSound.event("block.sour_ground.ring");

    /** How often (ticks) a running player's step on sour ground is heard, and how far the sound carries to hunters. */
    static final int RING_EVERY = 8;
    static final double RING_HEARD = 20.0;

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        FEATURES.register(modBus);
        modBus.addListener(SourWilds::tab);
        NeoForge.EVENT_BUS.addListener(SourWilds::ringingGround);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(SOUR_SHARDGLASS_ITEM.get());
        event.accept(SWELL_VENT_ITEM.get());
    }

    /**
     * Sour ground rings under a running foot: a sprinting player on it sounds a sour ping every {@link #RING_EVERY}
     * ticks, and every hostile within {@link #RING_HEARD} blocks that hunts nobody yet comes to look. Walking and
     * crouching are silent. The feedback is the sound and a puff of lilac at the heel, nothing written.
     */
    private static void ringingGround(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level) || player.tickCount % RING_EVERY != 0) return;
        if (!player.isSprinting() || player.isCrouching() || !player.onGround() || player.isSpectator()) return;
        BlockPos under = player.getOnPos();
        if (!level.getBlockState(under).is(FieldVerbs.DISSONANT_GROUND)) return;
        level.playSound(null, player.getX(), player.getY(), player.getZ(), RING, SoundSource.PLAYERS, 0.55F,
                0.85F + level.random.nextFloat() * 0.3F);
        level.sendParticles(SwellVentBlock.LILAC, player.getX(), player.getY() + 0.1, player.getZ(), 4, 0.2, 0.02, 0.2,
                0.0);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(player.blockPosition()).inflate(RING_HEARD),
                m -> m instanceof Enemy && m.isAlive() && m.getTarget() == null)) {
            mob.getNavigation().moveTo(player.getX(), player.getY(), player.getZ(), 1.0);
        }
    }
}
