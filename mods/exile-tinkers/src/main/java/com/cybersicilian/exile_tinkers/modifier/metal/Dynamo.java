package com.cybersicilian.exile_tinkers.modifier.metal;

import com.cybersicilian.exile.rules.gear.MetalVerbs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Energite's trait, Dynamo (Act 7, #3511): energite is the pack's power-core metal (material-roles.md, C6: generators,
 * flux gates, battery cores), and an energite tool is a small generator turned by the arm. Each block it breaks and
 * each blow it lands makes charge by the work done ({@link MetalVerbs#chargeForBlock}, {@link MetalVerbs#chargeForBlow})
 * and puts it into the first thing the wielder carries that takes charge: the off hand first, then the inventory in
 * order. With nothing to charge the work is just work.
 *
 * <p>Not Manaborne (pays the tool's wear from Resonance) or Tinkers' own energy-fed modifiers (they spend charge to
 * save the tool): this is the only gear that makes charge. The modifier is data with no modules
 * ({@code tinkering/modifiers/dynamo.json}); this class is its work.
 */
public final class Dynamo {
    private Dynamo() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Dynamo::onBreak);
        NeoForge.EVENT_BUS.addListener(Dynamo::onBlow);
    }

    private static boolean turning(ServerPlayer player) {
        return !(player instanceof FakePlayer) && !player.isCreative()
                && MetalTraits.on(player.getMainHandItem(), MetalTraits.DYNAMO);
    }

    static void onBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer player) || !turning(player)) return;
        float nativeHardness=event.getState().getDestroySpeed(event.getLevel(),event.getPos());
        float work=com.cybersicilian.exile_core.matter.MaterialBlocks.workHardness(player.level(),event.getPos(),
                event.getState(),nativeHardness);
        charge(player,MetalVerbs.chargeForBlock(work));
    }

    static void onBlow(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)
                || event.getSource().getDirectEntity() != player || event.getEntity() == player || !turning(player)) {
            return;
        }
        charge(player, MetalVerbs.chargeForBlow(event.getNewDamage()));
    }

    /** Puts {@code charge} into the first carried thing that takes any; returns what was taken. */
    static int charge(ServerPlayer player, int charge) {
        if (charge <= 0) return 0;
        int taken = give(player.getOffhandItem(), charge);
        for (int slot = 0; taken <= 0 && slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack != player.getMainHandItem()) taken = give(stack, charge);
        }
        if (taken > 0) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BEEHIVE_WORK, SoundSource.PLAYERS, 0.25F, 1.8F);
        }
        return taken;
    }

    private static int give(ItemStack stack, int charge) {
        if (stack.isEmpty()) return 0;
        IEnergyStorage cell = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        return cell != null && cell.canReceive() ? cell.receiveEnergy(charge, false) : 0;
    }
}
