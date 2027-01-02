package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.Charge;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.FormedStock;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

/** A two-socket receiving frame and a three-socket driving frame share a reciprocal passage.
 * A broken pair stops transfers. Goods which already crossed stay in the receiving frame. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class DimensionalManifold implements FormedBehaviour {
    public static final ResourceLocation ID = InfinityField.id("dimensional_manifold");
    private static final SocketBank PAIR = new SocketBank(List.of("first", "second"));
    private static final SocketBank DRIVE = new SocketBank(List.of("first", "second", "third"));
    private static final String POWER = "power";
    private static final String STOCK = "cargo";
    private static final String FLUID = "fluid";
    private static final int CAPACITY = 8_000;

    @SubscribeEvent public static void setup(FMLCommonSetupEvent event) {
        var manifold = new DimensionalManifold();
        FormBehaviours.register(ID, manifold);
        FormedEnergyFaces.register(manifold, (m, level, part) -> part.equals(POWER)
                ? new Charge(m, POWER, 128_000, 8_000) : null);
        FormedItemFaces.register(manifold, (m, level, part) -> part.equals("cargo")
                ? new ManifoldCargo(m) : null, "cargo");
        FormedFluidFaces.register(manifold, (m, level, part) -> {
            if (part.equals("outletPipe"))
                return new FormedFluidFaces.Tank(m, FLUID, CAPACITY, fluid -> true, FormedFluidFaces.Way.OUT);
            if (part.equals("inletPipe")) return new ManifoldPipe(m);
            return null;
        });
    }

    static boolean installed(FormedMachine m) {
        return PAIR.filled(m) && MachineSettings.running(m) && m.level().shouldTickBlocksAt(m.controllerPos())
                && (!m.data().contains("third") || DRIVE.filled(m));
    }

    static boolean complementary(FormedMachine a, FormedMachine b) {
        return DRIVE.filled(a) != DRIVE.filled(b);
    }

    static FormedMachine partner(FormedMachine m) {
        if (!installed(m) || m.data().getLong("phaseUntil") <= m.level().getGameTime() || !intact(m)) return null;
        var other = WorldSeam.partner(m);
        if (other == null || !complementary(m, other) || !intact(other)
                || other.data().getLong("phaseUntil") <= other.level().getGameTime())
            return null;
        return other;
    }

    @Override public boolean ticks() { return true; }

    @Override public void serverTick(FormedMachine m) {
        if (!installed(m)) return;
        var other = WorldSeam.partner(m);
        if (other == null || !complementary(m, other) || !intact(m) || !intact(other)) return;
        long now = m.level().getGameTime();
        if (m.data().getLong("phaseUntil") <= now && Charge.spend(m, POWER, 4_000)) {
            m.data().putLong("phaseUntil", now + 20);
            m.changed();
        }
        if (partner(m) != null) WorldSeam.travel(m);
    }

    public static float speed(FormedMachine m) {
        if (DRIVE.filled(m)) return 0;
        var other = partner(m);
        if (other == null) return 0;
        var face = Direction.from2DDataValue(other.rotation());
        var input = other.worldPos(other.layout().cellsOf("drive").getFirst()).relative(face);
        return KineticSpeed.shaft(other.level(), input, face.getOpposite(), true);
    }

    public static FormedMachine destination(ServerLevel level, BlockPos gate) {
        var machine = FormedParts.loadedMaster(level, gate.below()).orElse(null);
        if (machine == null || !machine.definition().equals(ID) || !rail(machine).equals(gate)) return null;
        return partner(machine);
    }

    private static boolean intact(FormedMachine machine) {
        var gate = rail(machine);
        return machine.level().hasChunkAt(gate) && net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getKey(machine.level().getBlockState(gate).getBlock()).equals(InfinityField.id("manifold_throat"));
    }

    public static BlockPos rail(FormedMachine machine) {
        return machine.worldPos(machine.layout().cellsOf("rail").getFirst());
    }

    static FormedStock stock(FormedMachine machine) {
        return FormedStock.read(machine.data(), STOCK, 4, machine.level().registryAccess());
    }

    static void save(FormedMachine m, FormedStock store) {
        store.write(m.data(), STOCK, m.level().registryAccess());
        m.changed();
    }

    @Override public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand,
                                                ItemStack stack, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer operator) || player instanceof FakePlayer) return ItemInteractionResult.FAIL;
        if (part.equals("line") && stack.isEmpty() && installed(m)) {
            if (!m.data().hasUUID(InfinityField.OWNER) || !m.data().getUUID(InfinityField.OWNER).equals(operator.getUUID()))
                return ItemInteractionResult.FAIL;
            WorldSeam.pair(m, operator);
            return ItemInteractionResult.CONSUME;
        }
        return DRIVE.use(m, part, operator, stack);
    }

    @Override public void unforming(FormedMachine m) {
        DRIVE.release(m);
        for (var stack : stock(m).lift(-1)) Block.popResource(m.level(), m.controllerPos().above(), stack);
        m.data().remove(STOCK);
    }
}
