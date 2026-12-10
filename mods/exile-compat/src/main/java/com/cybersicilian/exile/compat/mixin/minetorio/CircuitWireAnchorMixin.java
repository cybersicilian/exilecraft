package com.cybersicilian.exile.compat.mixin.minetorio;

import com.cybersicilian.exile.compat.minetorio.CircuitRelays;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MineTorio's circuit wires hang from a relay pole's head, not its base (#2891, follow-up of #1351). A wire's end is
 * the relay's controller cell (a click on any of the pole's cells resolves there, {@link CircuitRelaysMixin}), so
 * MineTorio's client renderer drew it to the top of the base block. For a block in {@code #exile_core:circuit_relays}
 * its end is the pole's power-cable anchor instead, just below the cable and a little to the side by colour, the way
 * MineTorio hangs a circuit wire under its own poles' power wire ({@link CircuitRelays#wireEnd}).
 */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.client.CircuitWireRenderer", remap = false)
public abstract class CircuitWireAnchorMixin {
    @Inject(method = "end", remap = false, cancellable = true, at = @At("HEAD"))
    private static void exile_compat$relayHead(Level level, BlockPos pos, int port, boolean red, CallbackInfoReturnable<Vec3> cir) {
        Vec3 end = CircuitRelays.wireEnd(level, pos, red);
        if (end != null) cir.setReturnValue(end);
    }
}
