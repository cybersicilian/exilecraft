package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.DriveScene.*;
import static java.lang.Math.*;


import com.cybersicilian.exile_core.alchemy.Brine;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces.Tank;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork.Goods;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** One liquid column. Salt and the rarer secondary fraction share a stock
 * handler, with two physically separate scraper slots above the liquid. */
final class BrineColumn implements WorkRig {
    private static final TagKey<Item> SECONDARY=TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c","dusts/lithium"));
    private final float fill;
    private final boolean rated,excess;
    private final int rungs;

    BrineColumn(FormedMasterBlockEntity m,ActivityState a) {
        int amount=Tank.held(m,"brine").getAmount();
        int capacity="tower".equals(a.sample.getString("kind"))?a.sample.getInt("capacity"):0;
        rated=capacity>0;
        fill=(float)unit((double)amount/(rated?capacity:16000));
        excess=rated && amount>capacity;
        rungs=rated?max(0,a.sample.getInt("rungs")):0;
    }

    static boolean lithium(Goods g) { return !g.empty() && g.sample().is(SECONDARY); }

    static void check(PhysicalRoute r) {
        int stages=(int)r.limit("stages");
        double top=r.limit("deck_top");
        InstrumentBook.check((stages==2 || stages==4 || stages==6) && stages==r.limit("stages")
                && r.limit("parcel_half")==1.5 && r.limit("pitch")==16 && r.limit("slot_width")>=3
                && r.limit("slot_height")>=3 && r.run("vapour").path().size()==stages+2
                && r.run("film").path().size()==stages+1 && top==r.at("head").y+3
                && r.at("stage_last").equals(r.at("stage_first").add(0,(stages-1)*16,0)),
                "Invalid evaporation column");
        for (int i=0;i<stages;i++) {
            var stage=r.at("stage_first").add(0,i*16,0);
            InstrumentBook.check(r.run("vapour").path().get(i+1).equals(stage)
                    && r.run("film").path().get(stages-1-i).equals(stage.add(6,0,0)),
                    "Misaligned condensing stage");
        }
        for (String path:new String[]{"discharge","side"}) {
            boolean side=path.equals("side");
            var from=r.at(side?"recovery":"salt");
            var mouth=r.at(side?"side_bin":"bin");
            var guide=r.run(path).path();
            InstrumentBook.check(from.y==top+1.5 && from.x==(side?11:5) && from.z==-8 &&
                    guide.getFirst().equals(from) && guide.getLast().equals(mouth)
                    && mouth.equals(from.add(0,0,20)) && guide.stream().allMatch(p->p.x==from.x && p.y==from.y),
                    "Invalid crystal tray");
        }
    }

    @Override public float level(String model,float prior) {
        return rated && model.endsWith("_brine")?fill:prior;
    }
    @Override public float slide(String model,long tick,float partial) {
        return model.endsWith("_float")?7*fill:Float.NaN;
    }

    @Override public CarrierPose draw(WorkshopFrame f) {
        var job=f.job;
        boolean hot=f.current && job.destination().equals("TABLE") && job.inputs().isEmpty()
                && job.reagents().size()==1 && !job.reagents().getFirst().isEmpty()
                && job.reagents().getFirst().getFluid().isSame(Brine.SOURCE.get());
        double t=f.phase;
        // Both lanes consult table balance. A fraction with no crystal in
        // this job can still have old material waiting on its own ledge.
        ProductRail.draw(f,"discharge",g->!lithium(g),hot,during(t,.51,.68),during(t,.66,.94));
        ProductRail.draw(f,"side",BrineColumn::lithium,hot,during(t,.57,.74),during(t,.72,.97));
        if (excess) f.m.box(f.m.edge,f.at("head").add(0,-2,7),3,.48,.65);
        if (!hot) return CarrierPose.PARKED;
        var brine=job.reagents().getFirst();
        int n=(int)f.limit("stages");
        double rate=unit((double)brine.getAmount()/(25.*n*max(1,rungs)));
        double lift=stroke(t,0,.15,.68,.99);
        var surface=f.at("surface");
        var heat=BodyMesh.light(0xc8ffaf55);
        if (lift>.002) {
            double width=2.8+rate*3.4;
            f.m.box(heat,surface.add(0,-.72,0),width,.2*lift,width);
        }
        // The sight shows the measured batch and a vapour front, not
        // a second store of liquid. A final partial boil may leave it dry.
        var steam=BodyMesh.light(0x92daeef8);
        for (int i=0;i<n;i++) {
            double lag=(double)i/n;
            var seat=f.route.run("vapour").path().get(i+1);
            double up=during(t,.06+.36*lag,.29+.36*lag);
            double down=during(t,.46+.25*(1-lag),.67+.25*(1-lag));
            if (up>0 && up<1) {
                double h=sin(PI*up);
                double u=f.reduced?.5:up;
                var center=seat.add(0,11*(u-.5),0);
                f.m.box(steam,center,1.5+rate,h*3.1,1.5+rate);
                if (f.s.detail) for (int side:new int[]{-1,1})
                    f.m.box(steam,center.add(2.8*side,-h,0),.84,h*1.5,.84);
            }
            if (down>0 && down<1) {
                double u=f.reduced?.5:down;
                double h=sin(PI*down);
                f.liquid(brine,seat.add(6,5.25-10.5*u,0),.28,h*4.7,2.5*rate+.35);
            }
        }
        // Hide rotating detail in reduced motion, preserving amounts and pickup.
        return CarrierPose.turned(f.reduced?0:360*during(t,.03,.98));
    }
}
