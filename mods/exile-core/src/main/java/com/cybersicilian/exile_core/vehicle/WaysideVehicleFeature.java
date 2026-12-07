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
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The feature type {@code exile_core:wayside_vehicle}: a real cart left standing in the wild, in place of a cart built
 * of blocks (Moog's Voyager Structures' carts were planks, trapdoor wheels and a chest). It is the {@link Vehicles}
 * vehicle itself, so the player can open it, take its loot, and draw it away.
 *
 * <pre>{"type": "exile_core:wayside_vehicle", "config": {"vehicle": "astikorcartsredux:supply_cart",
 *   "loot_table": "mvs:large_carts"}}</pre>
 *
 * <p>{@code vehicle} is a {@link VehicleKind}'s entity id. {@code wood} (a wood type name, "bamboo") fixes the wood;
 * without it the cart is of the trees that grow there ({@link Groves}). {@code loot_table} fills its hold the first
 * time it is opened, as a chest's does. The origin is the ground's surface (a heightmap placement); the cart stands
 * only on sturdy dry ground with room for it, else nothing is placed. With no vehicle mod loaded it places nothing.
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
        if (parked.get() instanceof ContainerEntity hold) {
            config.lootTable().ifPresent(table -> {
                hold.setLootTable(table);
                hold.setLootTableSeed(random.nextLong());
            });
        }
        return true;
    }
}
