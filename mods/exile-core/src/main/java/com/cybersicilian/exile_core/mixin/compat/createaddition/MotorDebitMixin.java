package com.cybersicilian.exile_core.mixin.compat.createaddition;

import net.neoforged.neoforge.energy.IEnergyStorage;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bill the speed the shaft will actually deliver this tick, including a one-tick pulse (#3751). */
@Pseudo
@Mixin(targets = "com.mrh0.createaddition.blocks.electric_motor.ElectricMotorBlockEntity", remap = false)
abstract class MotorDebitMixin {
    // In 1.7.2 the motor exposes its own InternalEnergyStorage as its input capability.
    @Shadow @Final private IEnergyStorage capability;
    @Shadow public abstract int getEnergyConsumption();
    @Shadow public abstract boolean isPoweredState();

    // First write to active is the successful start, after both the reserve and redstone checks.
    // The normal debit lives in the other branch, where the requested RPM may already have changed.
    @Inject(method = "tick", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, ordinal = 0,
            target = "Lcom/mrh0/createaddition/blocks/electric_motor/ElectricMotorBlockEntity;active:Z"), require = 1)
    private void exile_core$start(CallbackInfo ci) {
        ((MotorEnergyAccess) capability).exile_core$consume(getEnergyConsumption());
    }

    // A zero debit returns zero. The original underpayment/redstone checks then stop rotation.
    @ModifyArg(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/mrh0/createaddition/energy/InternalEnergyStorage;internalConsumeEnergy(I)I"),
            index = 0, require = 1)
    private int exile_core$running(int cost) {
        return isPoweredState() || capability.getEnergyStored() < cost ? 0 : cost;
    }
}
