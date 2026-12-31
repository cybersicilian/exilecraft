package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.CREAM;
import static java.lang.Math.*;

import com.cybersicilian.exile_core.multiblock.panel.PanelResource;
import com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.Area;
import net.minecraft.network.chat.Component;

/** Keep the sampled material outside the moving part, engraved scale and gesture stops. */
final class ControlMark {
    private ControlMark() {}

    static boolean visible(MediumSurface medium) {
        return medium!=null && medium.known()
                && (medium.sample().kind()!=PanelResource.Kind.ITEM || medium.present());
    }

    static void print(InstrumentCanvas ink,Area box,Component title,Component reading,MediumSurface medium,int colour) {
        ServiceCasting.seat(ink,box);
        var name=box;
        if(visible(medium)) {
            double rail=CabinetType.rail(box);
            int width=(int)min(19,rail);
            name=new Area(box.x()+width,box.y(),box.w()-width,box.h());
            double centre=box.y()+1.6+rail*.5;
            double available=name.w()-(ink.shared?8:24);
            // A centred label and its sample sit side by side even with long translations.
            double span=min(available,max(53,(ink.font.width(title)+3)*1.91+14));
            double left=ink.shared?CabinetType.titleLeft(ink,name,title):name.cx()-span*.5;
            double x=max(box.x()+width*.56,left-width*.61);
            MediumArt.witness(ink,medium,x,centre,min(14,rail-5.5));
            if(ink instanceof WorldInk w)w.plane(3.6);
        }
        CabinetType.badge(ink,name,true,title,CREAM);
        if(reading!=null)CabinetType.badge(ink,box,false,reading,colour);
    }

    static void witness(InstrumentCanvas ink,MediumSurface medium,RackLayout.Plane plane) {
        if(!visible(medium))return;
        var box=plane.tile();
        double inset=box.h()*.5-plane.scale()*30;
        double shoulder=box.w()*.5-plane.scale()*50;
        // No lettering rail on joined stations. Only use a clear strip of the case.
        // In a tight well the inspection channel retains the full resource name.
        double size=min(23,max(inset,shoulder)-7);
        if(size<9)return;
        double x=shoulder>inset?box.x()+shoulder*.5:box.cx();
        double y=shoulder>inset?box.cy():box.y()+inset*.5;
        MediumArt.witness(ink,medium,x,y,size);
        if(ink instanceof WorldInk w)w.plane(3);
    }
}
