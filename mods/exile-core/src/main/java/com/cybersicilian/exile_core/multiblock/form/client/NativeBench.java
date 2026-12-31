package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.multiblock.form.NativeWindow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Additional tooling sits on the exposed support beside the native body.
 * No part of this drawing replaces the original renderer. A closed housing
 * uses the same geometry, foreshortened into the instrument's sight glass. */
final class NativeBench {
    private final PoseStack pose;
    private final MultiBufferSource out;
    private final TextureAtlasSprite stock,iron,copper,black;
    private final int light;
    private static TextureAtlasSprite surface(BlockState state) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(state).getParticleIcon(ModelData.EMPTY);
    }

    NativeBench(BlockState frame,PoseStack pose,MultiBufferSource out,int light) {
        this.pose=pose;
        this.out=out;
        this.light=light;
        iron=surface(Blocks.IRON_BLOCK.defaultBlockState());
        copper=surface(Blocks.CUT_COPPER.defaultBlockState());
        black=surface(Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        var face=surface(frame);
        stock=face.contents().name().equals(MissingTextureAtlasSprite.getLocation())?iron:face;
    }

    private void block(TextureAtlasSprite sprite,double x,double y,double z,double w,double h,double d) {
        draw(sprite,x,y,z,w,h,d,0xffffffff,light);
    }
    private void draw(TextureAtlasSprite sprite,double x,double y,double z,double w,double h,double d,int color,int lit) {
        var buffer=out.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
        DisplayBoxes.draw(pose,buffer,new Vec3(x,y,z),(float)w,(float)h,(float)d,sprite,color,lit);
    }

    void indicator(float amount,int color,float y) {
        block(black,0,y,0,.8,.09,.025);
        for (int i=0;i<9;i++) {
            boolean lit=i<Math.round(9*amount);
            draw(iron,(i-4)*.083,y,-.019,.066,.058,.015,lit?color:0xff525e60,lit?LightTexture.FULL_BRIGHT:light);
        }
    }

    void work(NativeWindow.Bed bed,float phase,boolean reverse) {
        block(stock,0,.0625,.01,.96,.125,.82);
        block(black,0,.142,0,.93,.048,.54);
        for (int sign:new int[]{-1,1}) {
            block(iron,0,.17,.3*sign,.955,.065,.055);
            block(stock,.43*sign,.193,.34,.079,.30,.105);
            block(copper,.43*sign,.105,-.38,.072,.065,.084);
        }
        double stroke=Math.sin(Math.PI*phase);
        switch(bed.action()) {
            case "SMELT","HEAT","FIRE","DISCHARGE" -> {
                // Insulated throat, open centre for the real charge.
                for (int s:new int[]{-1,1}) {
                    block(black,.216*s,.311,.115,.088,.32,.42);
                    block(stock,.216*s,.485,.12,.112,.046,.47);
                    draw(iron,.168*s,.31,-.105,.028,.267,.03,phase>0?0xffff913c:0xff77533a,
                            phase>0?LightTexture.FULL_BRIGHT:light);
                }
                block(stock,0,.52,.22,.54,.08,.19);
                block(copper,0,.47,.22,.275,.038,.195);
            }
            case "PRESS","CRUSH","ROLL" -> {
                block(stock,0,.558,.202,.69,.094,.160);
                block(black,0,.344,.269,.124,.405,.098);
                if (bed.action().equals("PRESS")) {
                    block(iron,0,.514-.1*stroke,0,.076,.13+.2*stroke,.076);
                    block(copper,0,.422-.2*stroke,0,.389,.076,.366);
                } else {
                    boolean toothed=bed.action().equals("CRUSH");
                    for (int s:new int[]{-1,1}) {
                        double x=s*(.214-(toothed?.099*stroke:.036));
                        block(stock,x,.353,.23,.125,.35,.105);
                        pose.pushPose();
                        pose.translate(x,.324,-.017);
                        pose.mulPose(Axis.ZP.rotationDegrees(phase*s*720*(reverse?-1:1)));
                        block(copper,0,0,0,.195,.195,.354);
                        pose.mulPose(Axis.ZP.rotationDegrees(45));
                        block(iron,0,0,0,.172,.172,.366);
                        block(black,0,0,-.202,.074,.074,.057);
                        if (toothed) for (int j=0;j<4;j++) {
                            pose.mulPose(Axis.ZP.rotationDegrees(90));
                            block(iron,0,.113,0,.052,.052,.322);
                        }
                        pose.popPose();
                    }
                }
            }
            case "ASSEMBLE","DRESS" -> {
                block(stock,0,.62,.205,.725,.076,.14);
                for (int s:new int[]{-1,1}) {
                    double x=s*(.27-.19*stroke);
                    block(black,x,.555,.127,.134,.074,.256);
                    block(iron,x,.492-.071*stroke,.024,.06,.125+.142*stroke,.068);
                    block(copper,x,.397-.142*stroke,.024,.091,.086,.101);
                }
            }
            case "SPIN","SEPARATE","CHILL","CONDENSE" -> {
                // Split manifold with two outlets at the real tank heights.
                block(stock,0,.604,.15,.808,.065,.135);
                for (int s:new int[]{-1,1}) {
                    block(copper,.275*s,.56,.085,.159,.084,.264);
                    block(black,.275*s,.207,.035,.171,.072,.173);
                    block(iron,.351*s,.383,.08,.023,.272,.028);
                }
                if (bed.action().equals("SPIN")) {
                    pose.pushPose();
                    pose.translate(0,.34,0);
                    pose.mulPose(Axis.YP.rotationDegrees(phase*1080));
                    block(copper,0,0,0,.37,.052,.091);
                    block(iron,0,.053,0,.053,.258,.053);
                    pose.popPose();
                } else block(iron,0,.569,.085,.19,.038,.236);
            }
            default -> {
                for (int i=-2;i<=2;i++) block(iron,i*.175,.184,0,.067,.042,.399);
            }
        }
    }
}
