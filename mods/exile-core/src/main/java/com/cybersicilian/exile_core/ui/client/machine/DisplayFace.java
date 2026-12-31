package com.cybersicilian.exile_core.ui.client.machine;

import com.cybersicilian.exile_core.multiblock.panel.DisplayView.Face;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetInk.CREAM;
import static com.cybersicilian.exile_core.ui.client.machine.CabinetSeam.*;
import static com.cybersicilian.exile_core.ui.client.machine.PlateFrame.*;
import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.shade;
import com.cybersicilian.exile_core.multiblock.panel.DisplayKeys;
import com.cybersicilian.exile_core.multiblock.panel.DisplayLinks.Status;
import net.minecraft.network.chat.Component;

/** Display pages are cut into the same moulding as the rest of the operator's station.
 * Keys select a local reading. No remote machine mutation or inventory access. */
final class DisplayFace {
    private DisplayFace() {}
    private static final int[] OPEN={4,4,4,0,4};
    private static final int[] LINK={4,14,21,4,4};
    private static Component tr(String k) { return Component.translatable("exile_core.display."+k); }

    static void render(WorldInk ink,DisplayMotion d,boolean distant) {
        var era=d.plate.era();
        ink.receiver=true;
        ink.shape=d.shape;
        ink.sharedEdges=d.view.shared();
        var skin=d.book.housing().select(era,d.rig.id());
        // A continuous backplane keeps the physical keys coplanar even when two
        // neighbouring receivers show different materials, sources and eras.
        ink.mount(new HousingBook.Shell(DisplayKeys.CASE_DEPTH,skin.lip(),skin.corner(),skin.projection(),
                skin.roundness(),skin.ears(),skin.fasteners(),skin.hinges(),skin.skin()));
        ink.style(d.book.craft().select(era,d.rig.id()));
        CabinetCase.mount(ink,era);
        var link=d.view.link();
        var reading=link.reading();
        if (!distant) {
            DisplayCircuit.draw(ink,d);
            DisplayRail.couple(ink,DisplayButtons.colour(link.tuned()));
            DisplayButtons.header(ink,d);
        }
        if(d.view.scale()) DisplayRail.draw(ink,d.view.run(),d.stroke(),d.kind,distant);
        else if(!distant) DisplayRelay.bridge(ink,d);
        if (d.view.face()==Face.OFF) {
            unavailable(ink,link.status(),distant,!d.pages.isEmpty());
            if(!distant && reading!=null && ink.close) DisplayButtons.keys(ink,d);
            return;
        }
        DisplayInstruments.show(ink,d,distant);
        if(distant) return;
        boolean keys=!d.pages.isEmpty();
        if(d.view.leader() && d.view.face()!=Face.STATE)
            DisplayButtons.pilot(ink,d,DisplayKeys.pilotX(keys),DisplayKeys.pilotY(keys),keys?1.25:1.00);
        if(ink.close && keys) DisplayButtons.keys(ink,d);
    }

    private static void unavailable(WorldInk ink,Status status,boolean distant,boolean bank) {
        int gold=alloy(ink),cast=iron(ink);
        boolean tune=status==Status.SELECT;
        CaseFittings.well(ink,39,41,450,202,13,24,10,cast,shade(gold,.66));
        for (int i=0;i<2;i++) {
            int x=i==0?49:360;
            ConsoleFace.tube(ink,x,123,119,40,shade(gold,.73));
            ink.mould.shoe(i==0?110:366,98,52,90,4.2,15,shade(cast,.49),cast);
            ink.mould.shoe(i==0?142:365,106,23,74,9,18,shade(gold,.6),gold);
            for (int sign : new int[]{-1,1}) ink.slab(i==0?165:336,136+sign*14,27,12,4.1,12,cast,shade(gold,.91));
        }
        glyph(ink,264,142,15,tune?0xe7c656:0xe37843,tune?LINK:OPEN,14);
        if (distant) return;
        String key=status==Status.LIVE?"missing":status.id();
        ink.plane(16);
        ink.text(tr(key),264,bank?267:304,468,bank?31:42,CREAM);

    }
}
