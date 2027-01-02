package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.Charge;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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

/** Bank the connected line's idle ticks. Spend only on a real, already paid stroke. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class TemporalFoundry implements FormedBehaviour {
    private static final ResourceLocation ID = InfinityField.id("temporal_foundry");
    private static final ResourceLocation INGOT = ResourceLocation.parse("avaritia:infinity_ingot");
    private static final List<String> SOCKETS = List.of("first", "second", "third");
    private static final String BANK = "storedTicks";
    private static final int CAPACITY = 6_000;
    private static final String POWER = "power";

    @SubscribeEvent public static void setup(FMLCommonSetupEvent event) {
        var foundry = new TemporalFoundry();
        FormBehaviours.register(ID, foundry);
        FormedEnergyFaces.register(foundry, (m, level, part) -> part.equals(POWER)
                ? new Charge(m, POWER, 128_000, 1_000) : null);
    }

    private static ItemStack held(FormedMachine m, String slot) {
        return ItemStack.parseOptional(m.level().registryAccess(), m.data().getCompound(slot));
    }

    private static boolean filled(FormedMachine m) {
        for (String slot : SOCKETS)
            if (!INGOT.equals(BuiltInRegistries.ITEM.getKey(held(m, slot).getItem()))) return false;
        return true;
    }

    private static boolean releasing(FormedMachine m) {
        return m.level().hasNeighborSignal(m.controllerPos());
    }

    private static int bank(FormedMachine m) { return Math.clamp(m.data().getInt(BANK), 0, CAPACITY); }

    private static void bank(FormedMachine m, int ticks) {
        m.data().putInt(BANK, ticks);
        m.changed();
    }

    @Override public boolean ticks() { return true; }

    @Override public void serverTick(FormedMachine m) {
        if (!filled(m) || releasing(m) || bank(m) >= CAPACITY) return;
        var pos = m.controllerPos().relative(Direction.from2DDataValue(m.rotation()));
        var line = FormedParts.loadedMaster(m.level(), pos).orElse(null);
        if (line != null && FormedParts.idleProductionLine(line) && Charge.spend(m, POWER, 100))
            bank(m, bank(m) + 1);
    }

    public static boolean spend(FormedMachine line) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var at = line.controllerPos().relative(side);
            var foundry = FormedParts.loadedMaster(line.level(), at).orElse(null);
            if (foundry == null || !foundry.definition().equals(ID) || !foundry.controllerPos().equals(at)
                    || Direction.from2DDataValue(foundry.rotation()) != side.getOpposite()
                    || !filled(foundry) || !releasing(foundry) || bank(foundry) == 0) continue;
            bank(foundry, bank(foundry) - 1);
            return true;
        }
        return false;
    }

    @Override public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand,
                                                ItemStack stack, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer operator) || player instanceof FakePlayer) return ItemInteractionResult.FAIL;
        if (part.equals("line")) {
            operator.displayClientMessage(Component.translatable("exile_core.infinity.time_bank", bank(m), CAPACITY), true);
            return ItemInteractionResult.CONSUME;
        }
        if (!SOCKETS.contains(part)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        var data = m.data();
        if (data.hasUUID(InfinityField.OWNER) && !data.getUUID(InfinityField.OWNER).equals(operator.getUUID())
                && !operator.hasPermissions(2)) return ItemInteractionResult.FAIL;
        var previous = held(m, part);
        if (previous.isEmpty() && INGOT.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
            data.put(part, stack.copyWithCount(1).save(m.level().registryAccess()));
            stack.shrink(1);
            data.putUUID(InfinityField.OWNER, operator.getUUID());
        } else if (!previous.isEmpty() && stack.isEmpty()) {
            data.remove(part);
            if (SOCKETS.stream().noneMatch(data::contains)) data.remove(InfinityField.OWNER);
            operator.getInventory().placeItemBackInInventory(previous);
        } else return ItemInteractionResult.FAIL;
        m.changed();
        return ItemInteractionResult.CONSUME;
    }

    @Override public void unforming(FormedMachine m) {
        for (String slot : SOCKETS) {
            var stack = held(m, slot);
            m.data().remove(slot);
            if (!stack.isEmpty()) Block.popResource(m.level(), m.controllerPos().above(), stack);
        }
    }
}
