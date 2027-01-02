package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cyber.CyberData;
import com.cybersicilian.exile_core.cyber.Cyberspace;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.Charge;
import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.IItemHandler;

/** A single physical terminal. The owner's real Cyberspace barrels are the only inventories.
 * The factory's own machinery does the work. A pipe cannot retain a remote handler across unloads. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class FoldedFactory implements FormedBehaviour {
    private static final SocketBank SOCKETS = new SocketBank(List.of("first", "second"));
    private static final String POWER = "power";
    private static final int SLOTS = 27;

    @SubscribeEvent public static void setup(FMLCommonSetupEvent event) {
        var factory = new FoldedFactory();
        FormBehaviours.register(InfinityField.id("folded_factory"), factory);
        FormedItemFaces.register(factory, (m, level, part) -> part.equals("terminal") ? new Terminal(m) : null, "terminal");
        FormedEnergyFaces.register(factory, (m, level, part) -> part.equals(POWER)
                ? new Charge(m, POWER, 128_000, 8_000) : null);
    }

    private static IItemHandler remote(FormedMachine m, boolean output) {
        if (!(m.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !m.data().hasUUID(InfinityField.OWNER) || !SOCKETS.filled(m) || !MachineSettings.running(m))
            return null;
        var server = level.getServer();
        var cyber = server.getLevel(Cyberspace.DIMENSION);
        if (cyber == null || cyber == level) return null;
        var anchor = CyberData.get(server).anchor(m.data().getUUID(InfinityField.OWNER)).orElse(null);
        if (anchor == null) return null;
        BlockPos at = anchor.east(output ? 6 : 4);
        if (!cyber.hasChunkAt(at) || !cyber.shouldTickBlocksAt(at) || !cyber.getBlockState(at).is(Blocks.BARREL))
            return null;
        var handler = cyber.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
        return handler != null && handler.getSlots() == SLOTS ? handler : null;
    }

    @Override public boolean ticks() { return true; }

    @Override public void serverTick(FormedMachine m) {
        long now = m.level().getGameTime();
        if (m.data().getLong("openUntil") > now || remote(m, false) == null || remote(m, true) == null) return;
        if (!Charge.spend(m, POWER, 4_000)) return;
        m.data().putLong("openUntil", now + 20);
        m.changed();
    }

    private record Terminal(FormedMachine machine) implements IItemHandler {
        private IItemHandler port(int slot) {
            if (machine.data().getLong("openUntil") <= machine.level().getGameTime()) return null;
            return remote(machine, slot >= SLOTS);
        }

        @Override public int getSlots() { return SLOTS * 2; }
        @Override public ItemStack getStackInSlot(int slot) {
            var port = port(slot);
            return port == null ? ItemStack.EMPTY : port.getStackInSlot(slot % SLOTS);
        }

        @Override public int getSlotLimit(int slot) {
            var port = port(slot);
            return port == null ? 0 : port.getSlotLimit(slot % SLOTS);
        }

        @Override public boolean isItemValid(int slot, ItemStack stack) {
            var port = port(slot);
            return slot < SLOTS && port != null && port.isItemValid(slot, stack);
        }

        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            var port = port(slot);
            return slot >= SLOTS || port == null ? stack : port.insertItem(slot, stack, simulate);
        }

        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            var port = port(slot);
            return slot < SLOTS || port == null ? ItemStack.EMPTY : port.extractItem(slot - SLOTS, amount, simulate);
        }
    }

    @Override public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand,
                                                ItemStack stack, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer operator) || operator instanceof FakePlayer) return ItemInteractionResult.FAIL;
        if (part.equals("terminal")) {
            var message = remote(m, false) != null && remote(m, true) != null
                    && m.data().getLong("openUntil") > m.level().getGameTime() ? "connected" : "factory_off";
            operator.displayClientMessage(Component.translatable("exile_core.infinity." + message), true);
            return ItemInteractionResult.CONSUME;
        }
        return SOCKETS.use(m, part, operator, stack);
    }

    @Override public void unforming(FormedMachine m) { SOCKETS.release(m); }
}
