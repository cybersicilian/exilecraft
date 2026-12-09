package com.cybersicilian.exile.compat.mixin.minetorio;

import com.cybersicilian.exile.compat.minetorio.CircuitRelays;
import com.projectreddog.minetorio.circuit.Signals;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MineTorio's circuit wires take the grid's poles as relays ({@link CircuitRelays}, #1351). Its {@code Circuit} lists
 * what a wire may join with a hard-coded list of its own blocks; a relay joins that list, answers kind -1 (a relay, as
 * its electric poles did), reaches as far as its power span, and gives no signal and no settings screen. Its
 * {@code CircuitData} drops a wire whose end stops being connectable, so breaking a pole cuts its wires.
 */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.circuit.Circuit", remap = false)
public abstract class CircuitRelaysMixin {
    /** A click on a pole's upper cells means the pole. */
    @Inject(method = "canonical", remap = false, cancellable = true, at = @At("HEAD"))
    private static void exile_compat$relayCell(Level level, BlockPos pos, CallbackInfoReturnable<BlockPos> cir) {
        BlockPos controller = CircuitRelays.controllerOf(level, pos);
        if (controller != null) cir.setReturnValue(controller);
    }

    @Inject(method = "connectable", remap = false, cancellable = true, at = @At("HEAD"))
    private static void exile_compat$relayConnects(Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (CircuitRelays.is(level, pos)) cir.setReturnValue(true);
    }

    @Inject(method = "reach", remap = false, cancellable = true, at = @At("HEAD"))
    private static void exile_compat$relayReach(Level level, BlockPos pos, CallbackInfoReturnable<Double> cir) {
        if (CircuitRelays.is(level, pos)) cir.setReturnValue(CircuitRelays.reach(level, pos));
    }

    @Inject(method = "kind", remap = false, cancellable = true, at = @At("HEAD"))
    private static void exile_compat$relayKind(Level level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if (CircuitRelays.is(level, pos)) cir.setReturnValue(-1);
    }

    /** A relay only carries a net's signals; it adds none of its own. */
    @Inject(method = "output", remap = false, cancellable = true, at = @At("HEAD"))
    private static void exile_compat$relaySilent(ServerLevel level, BlockPos pos, int port, Signals out, CallbackInfo ci) {
        if (CircuitRelays.is(level, pos)) ci.cancel();
    }

    /** A relay has nothing to set, so a sneak-click with the wire opens no screen. */
    @Inject(method = "open", remap = false, cancellable = true, at = @At("HEAD"))
    private static void exile_compat$relayNoScreen(Player player, BlockPos pos, CallbackInfo ci) {
        if (CircuitRelays.is(player.level(), pos)) ci.cancel();
    }
}
