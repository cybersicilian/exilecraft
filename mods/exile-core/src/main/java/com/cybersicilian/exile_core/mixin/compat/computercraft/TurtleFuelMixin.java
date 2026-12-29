package com.cybersicilian.exile_core.mixin.compat.computercraft;

import com.cybersicilian.exile_core.compat.computercraft.ProgramAuthors;
import com.cybersicilian.exile.rules.SkillGains;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.shared.turtle.blocks.TurtleBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** After CC consumes actual fuel. The refuel(0) probe and movement costs never pass here. */
@Mixin(targets = "dan200.computercraft.shared.turtle.core.TurtleRefuelCommand", remap = false)
abstract class TurtleFuelMixin {
    @WrapOperation(method = "execute", require = 1, at = @At(value = "INVOKE",
            target = "Ldan200/computercraft/api/turtle/ITurtleAccess;addFuel(I)V"))
    private void exile$fuel(ITurtleAccess turtle, int fuel, Operation<Void> original) {
        var level = turtle.getLevel();
        if (fuel > 0 && level.getServer() != null && level.getBlockEntity(turtle.getPosition()) instanceof TurtleBlockEntity be) {
            double extra = ProgramAuthors.fuelBonus(level.getServer(), be.getComputerID());
            fuel = SkillGains.raised(fuel, fuel * extra, turtle.getFuelLimit() - turtle.getFuelLevel());
        }
        original.call(turtle, fuel);
    }
}
