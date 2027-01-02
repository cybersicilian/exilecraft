package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedEnergyFaces.Charge;
import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Recharge a spent vein at the existing bucket wheel. Never add a second deposit or pay out an ore directly. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class InfiniteSeam implements FormedBehaviour {
    static final ResourceLocation ID = InfinityField.id("infinite_seam");
    private static final SocketBank SOCKETS = new SocketBank(List.of("first", "second", "third"));
    private static final String POWER = "power";
    private static final int COST = 128_000;
    private static final int ROCK = 32;

    @SubscribeEvent public static void setup(FMLCommonSetupEvent event) {
        var seam = new InfiniteSeam();
        FormBehaviours.register(ID, seam);
        FormedEnergyFaces.register(seam, (m, level, part) -> part.equals(POWER)
                ? new Charge(m, POWER, COST, 8_000) : null);
        FormedItemFaces.register(seam, (m, level, part) -> part.equals("terrain") ? new TerrainFeed(m) : null);
    }

    @Override public boolean ticks() { return true; }

    @Override public void serverTick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level) || level.getGameTime() % 20 != 0
                || !MachineSettings.running(m) || !SOCKETS.filled(m) || Charge.stored(m, POWER) < COST
                || !ModList.get().isLoaded("immersiveengineering")) return;
        var stock = new TerrainFeed(m);
        if (stock.getStackInSlot(5).getCount() < ROCK) return;
        var adjacent = m.controllerPos().relative(Direction.from2DDataValue(m.rotation()));
        if (!com.cybersicilian.exile_core.compat.ie.IeVeinRenewal.renew(level, adjacent)) return;
        Charge.spend(m, POWER, COST);
        stock.consumeRock(ROCK);
    }

    @Override public ItemInteractionResult use(FormedMachine m, String part, Player player, InteractionHand hand,
                                                ItemStack stack, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer operator) || player instanceof FakePlayer) return ItemInteractionResult.FAIL;
        if (part.equals("line")) {
            operator.displayClientMessage(Component.translatable("exile_core.infinity.rock_bank",
                    new TerrainFeed(m).getStackInSlot(5).getCount(), ROCK, Charge.stored(m, POWER), COST), true);
            return ItemInteractionResult.CONSUME;
        }
        return SOCKETS.use(m, part, operator, stack);
    }

    @Override public void unforming(FormedMachine m) {
        SOCKETS.release(m);
        new TerrainFeed(m).release();
    }
}
