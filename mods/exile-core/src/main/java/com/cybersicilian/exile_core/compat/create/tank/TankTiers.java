package com.cybersicilian.exile_core.compat.create.tank;

import com.cybersicilian.exile_core.ExileCore;
import com.simibubi.create.AllMountedStorageTypes;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;
import com.simibubi.create.api.contraption.storage.fluid.MountedFluidStorageType;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.infrastructure.config.AllConfigs;
import com.simibubi.create.content.fluids.tank.FluidTankItem;
import com.simibubi.create.content.fluids.tank.FluidTankMovementBehavior;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Two materials on Create's tank. No independent controller, fluid store or pipe network. */
public final class TankTiers {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue REINFORCEMENT, LAMINATION;
    private static final Size REINFORCED_LIMITS, LAMINATED_LIMITS;

    private record Size(ModConfigSpec.IntValue width, ModConfigSpec.IntValue height,
                        ModConfigSpec.IntValue buckets) {
        static Size register(ModConfigSpec.Builder b, String name, int width) {
            b.push(name);
            var size = new Size(
                    b.comment("Maximum side of the square base in blocks.")
                            .worldRestart().defineInRange("width", width, 1, TankLimits.MAX_WIDTH),
                    b.comment("Maximum connected layers. Oversized towers keep their liquid for draining.")
                            .worldRestart().defineInRange("height", 32, 1, TankLimits.MAX_HEIGHT),
                    b.comment("Buckets per block. Zero uses the Create capacity and the multipliers above.",
                                    "Previously stored excess stays in the tank until drained.")
                            .worldRestart().defineInRange("buckets_per_block", 0, 0, TankLimits.MAX_BUCKETS));
            b.pop();
            return size;
        }
    }

    static {
        var b = new ModConfigSpec.Builder();
        REINFORCEMENT = b.comment("Reinforced capacity in multiples of one Create tank.")
                .worldRestart().defineInRange("reinforced_multiple", 2, 2, 8);
        LAMINATION = b.comment("Additional Create tank volumes behind a laminated wall.")
                .worldRestart().defineInRange("laminated_extra", 2, 1, 8);
        REINFORCED_LIMITS = Size.register(b, "reinforced", 5);
        LAMINATED_LIMITS = Size.register(b, "laminated", 7);
        SPEC = b.build();
    }

    public static final TankTiers REINFORCED = new TankTiers("reinforced_fluid_tank", false);
    public static final TankTiers LAMINATED = new TankTiers("laminated_fluid_tank", true);
    public static final List<TankTiers> GRADES = List.of(REINFORCED, LAMINATED);
    private final ResourceLocation id;
    private final boolean laminated;
    private final Supplier<TierTankBlock> block;
    private final Supplier<BlockEntityType<TierTankEntity>> type;

    private TankTiers(String path, boolean laminated) {
        this.id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
        this.laminated = laminated;
        this.block = BLOCKS.register(path, () -> new TierTankBlock(this));
        this.type = TYPES.register(path, () -> BlockEntityType.Builder.of(this::create, block()).build(null));
        ITEMS.register(path, () -> new FluidTankItem(block(), new Item.Properties()));
    }

    private TierTankEntity create(BlockPos at, BlockState state) {
        return new TierTankEntity(type(), at, state);
    }

    public FluidTankBlock block() { return block.get(); }
    public BlockEntityType<TierTankEntity> type() { return type.get(); }
    public ResourceLocation id() { return id; }

    private static int configured(ModConfigSpec.IntValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    public int multiple() {
        return configured(REINFORCEMENT) + (laminated ? configured(LAMINATION) : 0);
    }

    private Size limits() { return laminated ? LAMINATED_LIMITS : REINFORCED_LIMITS; }

    public int width() { return configured(limits().width()); }
    public int height() { return configured(limits().height()); }

    /** Read the base in buckets, before a possibly large Create server value
     * is multiplied by 1,000 in int arithmetic. */
    public int perBlock() {
        return TankLimits.perBlock(configured(limits().buckets()),
                AllConfigs.server().fluids.fluidTankCapacity.get(), multiple());
    }

    public static void init(IEventBus modBus) {
        ModList.get().getModContainerById(ExileCore.MODID).orElseThrow()
                .registerConfig(ModConfig.Type.SERVER, SPEC, "exile_core-tanks-server.toml");
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TYPES.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) -> {
            for (var grade : GRADES)
                e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, grade.type(), (tank, side) -> tank.handler());
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS)
                GRADES.forEach(grade -> e.accept(grade.block()));
        });
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            // Create's mounted handler assumes nonnegative free space. Drain a
            // retained overage and reduce an outsize tower before mounting it.
            BlockMovementChecks.registerMovementAllowedCheck((state, level, at) -> {
                if (!(state.getBlock() instanceof TierTankBlock)) return CheckResult.PASS;
                return level.getBlockEntity(at) instanceof TierTankEntity tank && !tank.isolated()
                        ? CheckResult.PASS : CheckResult.FAIL;
            });
            for (var grade : GRADES) {
                MovementBehaviour.REGISTRY.register(grade.block(), new FluidTankMovementBehavior());
                MountedFluidStorageType.REGISTRY.register(grade.block(), AllMountedStorageTypes.FLUID_TANK.get());
            }
        }));
        if (FMLEnvironment.dist.isClient())
            com.cybersicilian.exile_core.compat.create.tank.client.TankClient.init(modBus);
    }
}
