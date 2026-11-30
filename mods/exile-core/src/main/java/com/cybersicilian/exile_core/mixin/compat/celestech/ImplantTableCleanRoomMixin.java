package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.world.CleanRooms;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * CelesTech's implant table starts no implant ({@code #exile_core:clean_room_products}) outside a clean room (#450),
 * as AE2's inscriber makes no processor ({@code InscriberCleanRoomMixin}). {@code iniciar} is the one place both a
 * player's order and the table's repeat start a job; it returns the table's own refusal key (null starts), so the
 * table shows {@link #DIRTY} in its usual way and {@link CleanRooms} cues what the room lacks. Named by string so
 * Exile Core needs no CelesTech on its compile path; applied only with CelesTech loaded ({@code CompatMixinPlugin}).
 */
@Mixin(targets = "com.crist.celestech.implantes.mesa.MesaImplantesBE", remap = false)
abstract class ImplantTableCleanRoomMixin {
    /** {@code mensaje.celestech.mesa_implantes.sala_sucia} in Exile Core's lang file. */
    private static final String DIRTY = "sala_sucia";

    @Inject(method = "iniciar(Lnet/minecraft/world/item/crafting/RecipeHolder;)Ljava/lang/String;", at = @At("HEAD"),
            cancellable = true)
    private void exile$cleanRoomOnly(RecipeHolder<?> order, CallbackInfoReturnable<String> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        Level level = self.getLevel();
        if (level == null || order == null) return;
        if (!CleanRooms.allows(level, self.getBlockPos(), order.value().getResultItem(level.registryAccess()))) {
            cir.setReturnValue(DIRTY);
        }
    }
}
