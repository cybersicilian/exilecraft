package com.cybersicilian.exile_core.multiblock.form.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** Small material parcels seen through the working windows. Use the component-aware
 * texture, transparency, temperature light and tint of the real fluid or gas. */
final class ProcessFluids {
    private ProcessFluids() {}

    static void draw(FluidStack fluid,Vec3 p,float w,float h,float d,PoseStack pose,MultiBufferSource buffers,int light) {
        if (fluid.isEmpty() || w<=0 || h<=0 || d<=0) return;
        var ext=IClientFluidTypeExtensions.of(fluid.getFluid());
        var texture=ext.getStillTexture(fluid);
        if (texture==null) return;
        var atlas=Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        var sprite=atlas.apply(texture);
        int rgba=ext.getTintColor(fluid);
        var type=fluid.getFluid().getFluidType();
        int opacity=rgba>>>24;
        int alpha=Math.min(opacity==0?255:opacity,type.getDensity(fluid)<0 || type.isLighterThanAir()?142:222);
        int shade=(rgba&0xffffff) | (alpha<<24);
        int emitted=Math.clamp(type.getLightLevel(fluid),0,15);
        int lit=LightTexture.pack(Math.max(emitted,LightTexture.block(light)),LightTexture.sky(light));
        var out=buffers.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        DisplayBoxes.draw(pose,out,p,w,h,d,sprite,shade,lit);
    }
}
