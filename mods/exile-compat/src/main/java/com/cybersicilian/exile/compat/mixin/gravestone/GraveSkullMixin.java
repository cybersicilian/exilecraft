package com.cybersicilian.exile.compat.mixin.gravestone;

import com.cybersicilian.exile.compat.gravestone.DeathLikeness;
import com.cybersicilian.exile_core.character.Likeness;
import com.cybersicilian.exile_core.character.client.HeadBoxes;
import com.cybersicilian.exile_core.character.client.KnownFaces;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import de.maxhenkel.gravestone.corelib.death.Death;
import de.maxhenkel.gravestone.tileentity.GraveStoneTileEntity;
import de.maxhenkel.gravestone.tileentity.render.GravestoneRenderer;
import java.util.UUID;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The skull on a grave is the dead character's. GraveStone looks a skin up by the name on the stone, which is now the
 * character's and could be a stranger's account, so the lookup goes by the account's own name. A built look's boxes on
 * the head (horns, ears, a snout) stand on the skull as on the living (#2840).
 */
@Mixin(value = GravestoneRenderer.class, remap = false)
public abstract class GraveSkullMixin {
    @Unique private Death exile_compat$death;

    @Inject(method = "render(Lde/maxhenkel/gravestone/tileentity/GraveStoneTileEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At("HEAD"), remap = false)
    private void exile_compat$grave(GraveStoneTileEntity grave, float partialTicks, PoseStack pose, MultiBufferSource buffer,
                                    int light, int overlay, CallbackInfo ci) {
        exile_compat$death = grave.getDeath();
    }

    @WrapOperation(method = "renderSkull", remap = false, at = @At(value = "INVOKE",
            target = "Lde/maxhenkel/gravestone/corelib/client/PlayerSkins;getSkin(Ljava/util/UUID;Ljava/lang/String;)Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation exile_compat$skull(UUID account, String name, Operation<ResourceLocation> original) {
        CompoundTag likeness = DeathLikeness.of(exile_compat$death);
        if (likeness.isEmpty()) return original.call(account, name);
        if (!Likeness.look(likeness).own()) return KnownFaces.skin(Likeness.look(likeness), DefaultPlayerSkin.get(account)).texture();
        return original.call(account, exile_compat$death.getPlayerName());
    }

    @Inject(method = "renderSkull", remap = false, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/model/SkullModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
    private void exile_compat$boxes(UUID account, String name, Direction facing, PoseStack pose, MultiBufferSource buffer,
                                    int light, CallbackInfo ci) {
        if (exile_compat$death == null) return;
        CompoundTag likeness = DeathLikeness.of(exile_compat$death);
        if (!likeness.isEmpty()) HeadBoxes.draw(pose, buffer, Likeness.look(likeness), light, OverlayTexture.NO_OVERLAY);
    }
}
