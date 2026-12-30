package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.character.Characters;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.trains.schedule.ScheduleEditPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ScheduleEditPacket.class, remap = false)
abstract class ScheduleEditMixin {
    @ModifyExpressionValue(method = "handle", require = 1, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/trains/schedule/Schedule;write(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag exile$sign(CompoundTag data, ServerPlayer editor) {
        // Author and freight mode are server claims. Re-enable Milk Run after editing.
        data.remove("ExileMilkRun");
        data.putUUID("ExileAuthor", Characters.id(editor));
        return data;
    }
}
