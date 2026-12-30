package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.lumber.CuredWood;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_legends.emporium.BoulCity.Ward;
import com.mojang.math.Axis;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** One occupied room per observer. Fixed furniture is built into the world, moving exhibits have no ticking entities. */
final class WardDecor {
    private final HouseCast r;
    private final CompoundTag view;
    private final double t;
    private final Block gold=FrontierRegistries.BELLBRONZE_BLOCK.get(),wood=CuredWood.PLANKS.get(),
            iron=FrontierRegistries.POLISHED_FORGE_STONE.get(),lamp=HouseFitting.LAMP.block(),
            green=DistrictScenes.block("exile_core:verdigris_alloy_block",wood),
            velvet=DistrictScenes.block("exile_wilderness:redwood_planks",wood);

    WardDecor(HouseCast r,CompoundTag view) { this.r=r; this.view=view; t=r.time; }

    // Billboard in city space, before any ward rotation. Otherwise side-on signs turn away with the building.
    static void street(HouseCast r,CompoundTag view,Vec3 eye) {
        for (var w:Ward.values()) {
            var p=w.desk().subtract(BoulCity.CENTRE);
            double distance=Math.hypot(eye.x-p.getX(),eye.z-p.getZ());
            if (distance>15) continue;
            boolean next=w.name().equals(view.getString("nextWard"));
            r.board(w.name,p.getX(),2.05,p.getZ(),5.4);
            if (distance<5 && next) r.board("Crouch + Use · Assignment",p.getX(),1.48,p.getZ(),3.4);
        }
    }

    void draw(WardPlan room,Vec3 eye) {
        var w=room.ward;
        for (var stop:room.stops) {
            var a=stop.at();
            int x=a.getX(),y=a.getY(),z=a.getZ();
            double distance=eye.distanceToSqr(x,y,z);
            boolean exhibit=stop.use()==WardPlan.Use.EXHIBIT;
            String label=switch (stop.use()) {
                case STREET -> "City Ring";
                case CASES -> view.contains("case") ? view.getString("case") :
                        w==Ward.LIBRARY ? "Archive · Grain Warrants" : "Staff Register";
                case SHOP -> view.getBoolean("open") ? "Rhev Boul · Open" : "Rhev Boul · Closed";
                case STORES -> "Warehouse";
                case EXHIBIT -> w.signs.get(stop.index());
            };
            if (distance<(exhibit?26:240)) r.board(label,x,y+(exhibit?1.75:.48),z,exhibit?3.1:3.6);
            if (!exhibit || distance>245) continue;
            double age=view.contains("show") && view.getInt("show")==stop.index() ? t-view.getLong("began") : -1;
            double pulse=age<0 || age>100 ? 0 : Math.sin(Math.PI*age/100);
            r.pose.pushPose();
            r.pose.translate(x,y,z);
            int i=stop.index();
            switch (w) {
                case LIBRARY -> {
                    if (i<5) {
                        r.prop(Items.WRITABLE_BOOK,0,.33+pulse*.6,0,.75,180+180*pulse);
                        r.prop(Items.FEATHER,.33,.52+pulse*.6,0,.4,42);
                    }
                }
                case MILL -> machine(i,pulse);
                case COURT -> {
                    if (i<2) r.prop(i==0?Items.PAPER:Items.MAP,0,.4,0,.83,155);
                    else r.prop(Items.GOLD_NUGGET,pulse,.45,0,.5,40);
                }
                case OFFICE -> specimen(i,pulse);
                case HOMES -> household(i,age);
                case MARKET -> stall(i,pulse);
                case DEPTHS -> { }
            }
            r.pose.popPose();
        }
        switch (w) {
            case LIBRARY -> library();
            case MILL -> {
                r.board("Unexpected Visitors",0,10,-9.1,7);
                wheel(0,6,-9.4,4.6,t*.3);
                for (int s:new int[]{-1,1}) wheel(5*s,9,-8.5,1.55,-t*.9);
            }
            case COURT -> chamber();
            case OFFICE -> {
                for (int side:new int[]{-1,1}) {
                    for (int i=0;i<5;i++) r.box(velvet,side*(2.8+i*1.36),0,-6.6,1.27,7+i%2,.4);
                    r.prop(Items.TRIPWIRE_HOOK,side*2,1.5,-5.55,.85,0);
                }
            }
            case HOMES -> {
                for (int i=0;i<9;i++) {
                    double y=4.9-.57*Math.sin(i*Math.PI/8);
                    r.box(wood,i-2,y+1,2,1.02,.04,.04);
                    r.prop(i%2==0?Items.LEATHER_CHESTPLATE:Items.LEATHER_LEGGINGS,i-2,y+.45,2,1,16*Math.sin(t*.04+i));
                }
                for (int z=-6;z<7;z+=6) r.prop(Items.CAKE,5,1.28,z,.8,0);
            }
            case MARKET -> {
                boolean open=view.getBoolean("open");
                r.box(gold,0,3.6,-10.35,3.5,.23,.36);
                for (int i=0;i<7;i++) r.box(open?lamp:wood,0,1+i*.36,-10.4,1.76,.34,.18);
                r.prop(Items.CLOCK,0,4.7,-10.16,1.35,0);
            }
            case DEPTHS -> {
                for (int i=-3;i<=3;i++) r.box(iron,i,0,-10.34,.42,9-Math.abs(i),.48);
                for (int s:new int[]{-1,1}) for (int z:new int[]{-2,-6,-10})
                    r.box(gold,s*5,8,z,1.45,.25,1.45);
            }
        }
    }

    private void library() {
        for (int i=0;i<8;i++) {
            double f=(t/240+i*.137)%1, x=(i%2==0?1:-1)*(8.25-6*Math.sin(Math.PI*f));
            r.prop(Items.BOOK,x,2+i*1.8+Math.sin(f*Math.PI),i-3,.71,360*f);
        }
        for (int s:new int[]{-1,1}) {
            double z=2.3*Math.sin(t*.009+s);
            for (int i:new int[]{-1,1}) r.box(wood,s*8.18,0,z+i*.46,.1,15,.1);
            for (int h=0;h<24;h++) r.box(gold,s*8.18,h*.6,z,.1,.08,.95);
        }
        for (int i=0;i<3;i++) {
            double a=2.095*i;
            double x=2.6*Math.sin(a),z=2.6*Math.cos(a),h=5+i*4+.19*Math.sin(t*.018+i);
            r.box(wood,x,h,z,2.8,.35,2);
            r.box(HouseFitting.DESK.block(),x,h+.35,z,1,.85,1);
            r.box(lamp,x+.36,h+1.2,z,.35,.42,.35);
        }
    }

    private void wheel(double x,double y,double z,double radius,double angle) {
        r.pose.pushPose();
        r.pose.translate(x,y,z);
        r.pose.mulPose(Axis.ZP.rotationDegrees((float)angle));
        for (int i=0;i<12;i++) {
            r.pose.mulPose(Axis.ZP.rotationDegrees(30));
            r.box(gold,0,0,0,radius*.09,radius,.22);
            r.box(gold,0,.79*radius,0,radius*.51,radius*.14,.32);
            r.box(iron,0,.92*radius,0,radius*.23,radius*.17,.3);
        }
        r.pose.popPose();
    }
    private void machine(int i,double pulse) {
        if (i==4) return;
        int side=i%2==0?-1:1;
        double cycle=t*.04+i+pulse*3;
        r.box(gold,side*3,4+Math.sin(cycle),0,.39,5,.39);
        r.box(iron,side*3,3.8+Math.sin(cycle),0,1.9,.31,1.7);
        if (i==0) for (int s:new int[]{1,-1})
            r.box(wood,side*3,0,s*(.6+.46*Math.sin(cycle)),.18,2.4,1.3);
        else r.prop(switch (i) { case 1 -> Items.BREAD; case 2 -> Items.LIGHTNING_ROD; default -> Items.LEATHER_BOOTS; },
                side*3,1.4+Math.sin(cycle),0,1.3,t*3);
    }
    private void specimen(int i,double pulse) {
        if (i<4) {
            r.pose.translate(i%2==0?-1:1,0,0);
            r.box(com.cybersicilian.exile_wilderness.block.PeriodGlass.CRYSTAL_GLASS.get(),0,0,0,1.92,2.92,1.92);
        }
        switch (i) {
            case 0 -> {
                for (int k=0;k<3;k++) r.prop(Items.POTION,k*.53-.53,.55,0,.9,35);
                r.prop(Items.GLOWSTONE_DUST,.13,1.15+pulse,0,.5,t);
            }
            case 1 -> {
                for (int k=0;k<4;k++) r.box(iron,0,k*.27,0,1.7-k*.36,.28,1.7-k*.36);
                for (int k=0;k<5;k++) r.prop(Items.BLAZE_POWDER,k*.17-.3,1.12+((t+k*7)%35)/35+pulse*.5,0,.38,t);
            }
            case 2 -> {
                r.box(iron,0,0,0,1.34,.8,.86);
                r.box(gold,0,.77,0,1.43,.11,.95);
                r.prop(Items.IRON_INGOT,0,.42,.47,.5,0);
            }
            case 3 -> {
                for (int k=0;k<9;k++) r.prop(Items.SNOWBALL,k*.19-.78,2.25-k*.22,k%2*.31,.53,k*13);
            }
            default -> {
                for (int k=0;k<3;k++) {
                    double a=k*Math.PI*2/3;
                    r.prop(Items.YELLOW_DYE,.19*Math.sin(a),.18,.19*Math.cos(a),.46,k*120);
                }
            }
        }
    }
    private void household(int i,double age) {
        if (i==0) for (int k=-1;k<=1;k++) r.prop(Items.AZALEA,.3,k==0?.78:.48,k*.6,1.4,90);
        if (i==1) {
            for (int k:new int[]{-1,1}) r.box(wood,0,0,k*.6,1,2.1,.16);
            r.box(wood,0,2.1,0,1,.16,1.4);
            r.box(wood,.7,0,.3,.21,1.94,.7);
        }
        if (i==2) r.prop(Items.MAP,0,.53,0,.93,90);
        if (i==3) {
            r.box(green,3,-1,0,5.9,.06,2.5);
            r.box(gold,5.6,-1,0,.06,1.43,.06);
            r.box(velvet,5.9,.13,0,.61,.28,.06);
            double f=age<0?0:Math.min(1,age/65);
            r.prop(Items.SNOWBALL,1+4.55*f,-.8+.4*Math.abs(Math.sin(f*9))*(1-f),0,.31,90);
        }
    }
    private void stall(int i,double pulse) {
        int side=i%2==0?-1:1;
        r.actor(i==3?EntityType.CAT:i==6?EntityType.FOX:EntityType.VILLAGER,side*1.7,-1,0,90*side,.94);
        if (i==3 || i==6) r.prop(Items.LEATHER_HELMET,side*1.7,-.22,0,.82,90*side);
        r.prop(switch(i) {
            case 0 -> Items.CLOCK; case 1 -> Items.FERMENTED_SPIDER_EYE; case 2 -> Items.GOLD_NUGGET;
            case 3 -> Items.GHAST_TEAR; case 4 -> Items.BOOK; case 5 -> Items.ENDER_EYE;
            case 6 -> Items.WRITABLE_BOOK; default -> Items.LILY_OF_THE_VALLEY;
        },0,.45+.33*pulse,0,.92,t*.8);
    }
    private void chamber() {
        r.box(green,0,1,-6,2,1.1,1.52);
        r.box(green,0,2,-6.56,2,1.36,.47);
        for (int s:new int[]{-1,1}) {
            r.box(gold,s*.9,1,-6,.16,1.56,1.63);
            r.actor(EntityType.IRON_GOLEM,2*s,0,-7,0,.95);
            for (int j=0;j<6;j++) r.box(j%2==0?green:velvet,s*(2+j),4,-12.32,.96,5+j%3,.31);
        }
        r.box(lamp,0,11,-6,.42,2,.42);
    }
}
