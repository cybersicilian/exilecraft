package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;
import static com.cybersicilian.exile_core.ui.client.machine.MediumBook.Phase.*;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

/** A resolved swatch, local to one observation. Never cache fluid appearances by registry id
 * alone. Different components on the same fluid can produce different sprites and properties. */
record MediumSurface(PanelResource sample,MediumBook.Surface style,MediumBook.Phase phase,
                     Tile still,Tile flowing,int argb,int light,int viscosity,int kelvin) {
    record Tile(ResourceLocation atlas,double u,double v,double width,double height) {
        Tile(ResourceLocation file) { this(file,0,0,1,1); }
    }

    boolean known() { return sample!=null; }
    boolean present() { return known() && !sample.empty(); }
    double fill() {
        return known() && sample.capacity()>0?clamp((double)sample.amount()/sample.capacity(),0,1):0;
    }
    double pace() { return style.speed()*clamp(sqrt(1000./viscosity),.06,3.5); }
    int colour(int fallback) { return style.tint()!=null || present()?argb&0xffffff:fallback; }

    Component name() {
        if (!known()) return Component.translatableWithFallback("exile_core.machine.medium.unknown","Contents Unknown");
        if (sample.empty()) return Component.translatable("exile_core.machine.empty");
        return switch (sample.kind()) {
            case FLUID -> PanelResource.fluidName(sample.fluid());
            case ITEM -> sample.item().getHoverName();
            case ENERGY -> sample.energy().toString().equals("neoforge:energy")
                    ?MachineRows.tr("unit.fe"):Component.literal(sample.energy().toString());
        };
    }

    static MediumSurface resolve(MediumBook.Selection selection,MachinePanel panel,boolean textured) {
        return resolve(selection,panel.signals().content(selection.source()),textured);
    }

    static MediumSurface resolve(MediumBook.Selection selection,PanelResource value,boolean textured) {
        var style=selection.finish(value);
        Tile still=null,flow=null;
        int light=0,viscosity=1000,temperature=0,tint=0xff9babb3;
        var phase=AUTO;
        if (value!=null && !value.empty()) {
            switch(value.kind()) {
                case ENERGY -> { phase=ELECTRIC;tint=0xffefbb5f;light=9; }
                case ITEM -> { phase=SOLID;tint=0xffd7b070; }
                case FLUID -> {
                    var fluid=value.fluid();
                    phase=LIQUID;
                    try {
                        var type=fluid.getFluid().getFluidType();
                        light=clamp(type.getLightLevel(fluid),0,15);
                        viscosity=clamp(type.getViscosity(fluid),1,10000000);
                        temperature=max(0,type.getTemperature(fluid));
                        if (type.isLighterThanAir() || type.getDensity(fluid)<0) phase=VAPOUR;
                        else if (temperature>=1000) phase=MOLTEN;
                        if (textured) {
                            var ext=IClientFluidTypeExtensions.of(fluid.getFluid());
                            tint=ext.getTintColor(fluid);
                            if ((tint>>>24)==0) tint|=0xff000000;
                            still=tile(ext.getStillTexture(fluid));
                            flow=tile(ext.getFlowingTexture(fluid));
                        }
                    } catch (RuntimeException | LinkageError ignored) {
                        // A missing renderer must not invalidate an otherwise usable registered stack.
                    }
                }
            }
        }
        if (flow!=null && still==null) still=flow;
        if (style.art()!=null) still=flow=new Tile(style.art());
        if (style.tint()!=null) tint=0xff000000|style.tint();
        if (style.luminosity()>=0) light=style.luminosity();
        if (style.viscosity()>0) viscosity=style.viscosity();
        if (style.temperature()>=0) temperature=style.temperature();
        if (style.phase()!=AUTO) phase=style.phase();
        return new MediumSurface(value,style,phase,still,flow==null?still:flow,tint,light,viscosity,temperature);
    }

    private static Tile tile(ResourceLocation location) {
        var mc=Minecraft.getInstance();
        if (mc==null || location==null || mc.level==null) return null;
        var sprite=mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(location);
        if (sprite==null || sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) return null;
        return new Tile(InventoryMenu.BLOCK_ATLAS,sprite.getU0(),sprite.getV0(),
                sprite.getU1()-sprite.getU0(),sprite.getV1()-sprite.getV0());
    }

    /** Channel tint is the fallback ink for an absent sprite. An unknown medium has no generic fill. */
    void paint(InstrumentCanvas ink,double x,double y,double w,double h,
               double a,double b,double width,double height,double strength,boolean moving) {
        if (!present() || w<=0 || h<=0 || strength<=0) return;
        double alpha=(argb>>>24)/255.*style.opacity()*strength;
        var tile=moving?flowing:still;
        int colour=WorldInk.alpha(alpha,argb);
        if (tile==null) ink.tile(x,y,w,h,colour);
        else ink.sample(tile,x,y,w,h,a,b,width,height,colour,light);
    }
}
