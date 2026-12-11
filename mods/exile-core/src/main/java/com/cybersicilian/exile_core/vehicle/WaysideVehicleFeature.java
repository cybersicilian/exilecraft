package com.cybersicilian.exile_core.vehicle;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The feature type {@code exile_core:wayside_vehicle}: a real cart left standing in the wild, in place of a cart built
 * of blocks (Moog's Voyager Structures' carts were planks, trapdoor wheels and a chest). It is the {@link Vehicles}
 * vehicle itself, so the player can draw it away; its cargo stands beside it.
 *
 * <pre>{"type": "exile_core:wayside_vehicle", "config": {"vehicle": "astikorcartsredux:supply_cart",
 *   "loot_table": "mvs:large_carts"}}</pre>
 *
 * <p>{@code vehicle} is a {@link VehicleKind}'s entity id. {@code wood} (a wood type name, "bamboo") fixes the wood;
 * without it the cart is of the trees that grow there ({@link Groves}). {@code loot_table} fills a barrel of cargo set
 * down beside the cart, not its hold: Lootr makes the barrel per-player, and a hold it can't (docs/structure-rewrites.md
 * § Loot holds). With no room beside the cart there is no cargo. The origin is the ground's surface (a heightmap
 * placement); the cart stands only on sturdy dry ground with room for it, else nothing is placed. With no vehicle mod
 * loaded it places nothing.
 */
public final class WaysideVehicleFeature extends Feature<WaysideVehicleFeature.Config> {
    public record Config(ResourceLocation vehicle, Optional<String> wood, Optional<ResourceKey<LootTable>> lootTable)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("vehicle").forGetter(Config::vehicle),
                Codec.STRING.optionalFieldOf("wood").forGetter(Config::wood),
                ResourceKey.codec(Registries.LOOT_TABLE).optionalFieldOf("loot_table").forGetter(Config::lootTable))
                .apply(i, Config::new));
    }

    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ExileCore.MODID);
    public static final DeferredHolder<Feature<?>, WaysideVehicleFeature> WAYSIDE_VEHICLE =
            FEATURES.register("wayside_vehicle", WaysideVehicleFeature::new);

    private WaysideVehicleFeature() {
        super(Config.CODEC);
    }

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        Config config = context.config();
        Optional<VehicleKind> kind = VehicleKind.byId(config.vehicle());
        if (kind.isEmpty() || !Vehicles.available()) return false;
        WorldGenLevel level = context.level();
        BlockPos at = context.origin();
        BlockPos below = at.below();
        BlockState ground = level.getBlockState(below);
        if (!ground.isFaceSturdy(level, below, Direction.UP) || !level.getFluidState(at).isEmpty()
                || !level.getFluidState(below).isEmpty()) return false;
        RandomSource random = context.random();
        WoodType wood = config.wood().flatMap(name -> WoodType.values().filter(w -> w.name().equals(name)).findFirst())
                .orElseGet(() -> Groves.wood(level.getBiome(at)));
        Optional<Entity> parked = Vehicles.park(level, kind.get(), wood, Vec3.atBottomCenterOf(at), random.nextFloat() * 360.0F);
        if (parked.isEmpty()) return false;
        config.lootTable().ifPresent(table -> cargo(level, at, parked.get().getBoundingBox(), table, random));
        return true;
    }

    /** A barrel of the cart's cargo, set down on dry sturdy ground two or three blocks from it, clear of the cart. */
    private static void cargo(WorldGenLevel level, BlockPos at, AABB cart, ResourceKey<LootTable> table, RandomSource random) {
        for (int step = 2; step <= 3; step++) {
            for (Direction d : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
                BlockPos p = at.relative(d, step);
                BlockPos below = p.below();
                if (cart.intersects(new AABB(p)) || !level.getBlockState(p).canBeReplaced()
                        || !level.getFluidState(p).isEmpty() || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                    continue;
                }
                level.setBlock(p, com.cybersicilian.exile_core.world.rewrite.LootHolds.find(Blocks.BARREL.defaultBlockState(),
                        com.cybersicilian.exile_core.loot.find.FindBlock.Look.SACK), Block.UPDATE_CLIENTS); // the cargo, a find
                RandomizableContainer.setBlockEntityLootTable(level, random, p, table);
                return;
            }
        }
    }
}
