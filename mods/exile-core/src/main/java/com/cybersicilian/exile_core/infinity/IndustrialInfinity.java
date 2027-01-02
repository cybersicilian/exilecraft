package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.KineticSpeed;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

/** The stored state is the last real input, never a free starting speed or temperature. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class IndustrialInfinity implements FormedBehaviour {
    public static final ResourceLocation FLYWHEEL = InfinityField.id("infinity_flywheel");
    private static final ResourceLocation CRUCIBLE = InfinityField.id("perpetual_crucible");
    private static final ResourceLocation INGOT = ResourceLocation.parse("avaritia:infinity_ingot");
    private static final String SOCKET = "infinity";
    private static final String HOLD = "heldValue";
    private static final IndustrialInfinity INSTANCE = new IndustrialInfinity();

    @SubscribeEvent public static void setup(FMLCommonSetupEvent event) {
        for (var id : List.of(FLYWHEEL, CRUCIBLE)) FormBehaviours.register(id, INSTANCE);
    }

    private static ItemStack held(FormedMachine m) {
        return ItemStack.parseOptional(m.level().registryAccess(), m.data().getCompound(SOCKET));
    }

    private static boolean installed(FormedMachine m) {
        return INGOT.equals(BuiltInRegistries.ITEM.getKey(held(m).getItem()));
    }

    @Override public boolean ticks() { return true; }

    @Override public void serverTick(FormedMachine m) {
        if (!m.definition().equals(FLYWHEEL) || m.data().getInt(HOLD) > 0 || !installed(m)) return;
        var intake = m.layout().cellsOf("drive").getFirst();
        var side = Direction.from2DDataValue(m.rotation());
        var shaft = m.worldPos(intake).relative(side);
        // The two shafts are on opposite faces. The output cannot provide its own starting impulse.
        float speed = KineticSpeed.shaft(m.level(), shaft, side.getOpposite(), false);
        if (Math.abs(speed) < 32) return;
        m.data().putInt(HOLD, 32);
        m.changed();
    }

    public static boolean spinning(FormedMachine m) {
        return m.definition().equals(FLYWHEEL) && m.data().getInt(HOLD) == 32 && installed(m);
    }

    /** The retained hearth is a real blast furnace. Replay its last measured temperature only while the
     * formed crucible and socket still exist. A higher temperature must come from the furnace itself. */
    public static double heat(Level level, BlockPos hearth, double celsius) {
        var master = FormedParts.loadedMaster(level, hearth.below()).orElse(null);
        if (master == null || !master.definition().equals(CRUCIBLE)
                || !master.controllerPos().above().equals(hearth) || !installed(master)) return celsius;
        double stored = master.data().getDouble(HOLD);
        if (celsius <= stored) return stored;
        master.data().putDouble(HOLD, celsius);
        master.changed();
        return celsius;
    }

    @Override public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand,
                                                ItemStack stack, BlockHitResult hit) {
        if (!part.equals(SOCKET)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(player instanceof ServerPlayer operator) || player instanceof FakePlayer) return ItemInteractionResult.FAIL;
        var state = m.data();
        var previous = held(m);
        if (!previous.isEmpty() && stack.isEmpty()) {
            if (!state.hasUUID(InfinityField.OWNER)
                    || !state.getUUID(InfinityField.OWNER).equals(operator.getUUID()) && !operator.hasPermissions(2))
                return ItemInteractionResult.FAIL;
            state.remove(SOCKET);
            state.remove(HOLD);
            state.remove(InfinityField.OWNER);
            operator.getInventory().placeItemBackInInventory(previous);
        } else if (previous.isEmpty() && !stack.isEmpty() && INGOT.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
            state.put(SOCKET, stack.copyWithCount(1).save(m.level().registryAccess()));
            stack.shrink(1);
            state.putUUID(InfinityField.OWNER, operator.getUUID());
        } else {
            operator.displayClientMessage(Component.translatable("exile_core.infinity.needs",
                    BuiltInRegistries.ITEM.get(INGOT).getDescription()), true);
            return ItemInteractionResult.FAIL;
        }
        m.changed();
        return ItemInteractionResult.CONSUME;
    }

    @Override public void unforming(FormedMachine m) {
        ItemStack stack = held(m);
        m.data().remove(SOCKET);
        if (!stack.isEmpty()) Block.popResource(m.level(), m.controllerPos().above(), stack);
    }
}
