package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.lumber.CuredWood;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.mojang.math.Axis;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import static net.minecraft.world.entity.EntityType.*;
import static com.cybersicilian.exile_legends.emporium.BoulCity.Ward;

/** Only the near quarter gets a full interior. Movements follow the same level clock for every observer. */
final class DistrictScenes {
    private final HouseCast r;
    private final double t;
    private final Block brass=FrontierRegistries.BELLBRONZE_BLOCK.get(), wood=CuredWood.PLANKS.get(),
            post=CuredWood.LOG.get(), lamp=HouseFitting.LAMP.block(), trim=FrontierRegistries.FORGE_TILES.get(),
            dark=FrontierRegistries.POLISHED_FORGE_STONE.get(), green=block("exile_core:verdigris_alloy_block",trim),
            red=block("exile_wilderness:redwood_planks",wood), steel=block("exile_core:starsteel_block",dark);
    private static Block block(String name,Block fallback) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(name)).orElse(fallback);
    }
    DistrictScenes(HouseCast r) { this.r=r; t=r.time; }

    void draw(Vec3 eye,long arrival) {
        double pass=arrival<0 ? t%7200 : Math.max(0,t-arrival);
        if (pass<190) courier(-8+pass*.08,0,28);
        double hand=t%36000;
        if (hand<240) {
            double h=31-17*Math.sin(hand*Math.PI/240);
            r.box(steel,0,h,0,2,50,2);
            r.box(brass,0,h-1,0,5,2,3);
            for (int i=-2;i<=2;i++) r.box(brass,i,h-4,Math.abs(i)*.7,.73,4,.8);
        }
        if (eye.z>10) {
            // Antique pneumatic runs, counter-travelling packets and an occasional oversized delivery.
            for (int i=0;i<3;i++) r.box(i==1?green:brass,0,8.5+i*.55,22,49,.3,.3);
            double u=48*((t%460)/460)-24;
            r.box(post,u,8.37,22,.92,.54,.52);
            r.box(brass,u,8.34,22,.15,.61,.61);
            if (t%30000<230) r.actor(EmporiumInit.RHEV_BOUL.get(),u,8.9,22,-90,.77);
        }
        // The counterweight and car run in opposite directions above the hanging rails.
        double a=t*.004;
        double x=35*Math.sin(a),z=35*Math.cos(a);
        r.box(red,x,11,z,3,2.8,3);
        r.box(lamp,x,12,z,3.05,.88,3.05);
        r.box(steel,x,14,z,.35,1,.35);
        r.box(brass,-30,9+7*Math.sin(t*.02),-14,2,5,2);
        if (t%18000<1200) {
            double k=t%18000*.005;
            r.box(wood,24*Math.sin(k),23,24*Math.cos(k),4,1.1,1.65);
            r.box(green,24*Math.sin(k),25,24*Math.cos(k),6,2.5,2.8);
        }
        for (var scope:BoulCity.SCOPES) {
            var relative=scope.subtract(BoulCity.CENTRE);
            r.prop(Items.SPYGLASS,relative.getX(),1.39,relative.getZ(),1.2,20);
        }
        for (var ward:Ward.values()) {
            double dist=Math.hypot(eye.x-ward.x,eye.z-ward.z);
            r.pose.pushPose();
            r.pose.translate(ward.x,0,ward.z);
            r.pose.mulPose(Axis.YP.rotationDegrees(ward.dx()*90+(ward.dz()==-1?180:0)));
            if (dist<42) frontage(ward);
            if (dist<15) {
                interior(ward);
                r.board(ward.name,0,2.4,1.94,5.4);
                if (ward==Ward.MILL) r.board("Unexpected Visitors",0,6,2.1,4.5);
                if (ward==Ward.MARKET) r.board("Rhev Boul",4,2.85,4.08,1.52);
            }
            r.pose.popPose();
        }
        if (eye.z>16 && Math.abs(eye.x)<14) {
            r.board("Grand Archive",-4,1.38,31,2.36);
            r.board("Return",0,3.75,33,1.65);
            double age=t%720;
            if (age<100) {
                double u=-6+age*.12;
                r.box(brass,u,0,26,.42,.24,.42);
                r.prop(Items.OAK_LEAVES,u+1,.23,26+.34*Math.sin(age*.2),.39,0);
            }
            if (t%24000<350) r.bird(-5,0,29,.65);
            for (int i=-1;i<=1;i+=2) {
                r.box(brass,5*i,0,26,.19,4,.19);
                r.box(lamp,5*i,4,26,.57,.82,.57);
                r.box(steel,5*i,4.85,26,.89,.19,.89);
            }
        }
    }
    private void courier(double x,double y,double z) {
        r.actor(EmporiumInit.RHEV_BOUL.get(),x,y+.055*Math.abs(Math.sin(t*.3)),z,-90,1);
        for (int i=0;i<4;i++) r.prop(Items.PAPER,x+.38,y+.56+i*.048,z,.46,-20+i*12);
    }
    private void frontage(Ward ward) {
        int floors=switch (ward) { case LIBRARY -> 6; case MILL -> 5; case DEPTHS -> 2; default -> 3; };
        Block wall=switch (ward) {
            case OFFICE,DEPTHS -> dark;
            case LIBRARY -> HouseFitting.STACK.block();
            case MARKET -> red;
            case MILL -> steel;
            default -> green;
        };
        for (int side:new int[]{-1,1}) {
            r.pose.pushPose();
            r.pose.translate(4.3*side,5,5);
            r.pose.mulPose(Axis.ZP.rotationDegrees(side*(ward.ordinal()%3+1)));
            for (int i=0;i<floors;i++) {
                double y=i*3.35;
                r.box(wall,0,y,0,4.5,3.3,3.4);
                r.box(post,0,y,-1.76,4.9,.27,.34);
                for (int u=-1;u<=1;u++) {
                    r.box(post,u*1.84,y,-1.8,.21,3.4,.28);
                    if (u!=0) {
                        r.box(lamp,u*.94,y+.89,-1.8,1.27,1.63,.35);
                        r.box(wood,u*.94,y+.89,-2.02,.13,1.63,.14);
                        r.box(brass,u*.94,y+1.73,-2.02,1.34,.1,.12);
                    }
                }
            }
            for (int i=0;i<6;i++) {
                double width=5.8-i*.93;
                r.box(i==4 ? brass : trim,0,floors*3.35+i*.59,0,width,.64,width);
            }
            r.box(brass,0,floors*3.35+3.54,0,.17,1.88,.17);
            r.pose.popPose();
        }
        if (ward==Ward.MILL) {
            r.box(steel,0,6,4,6,11,3);
            r.prop(Items.CLOCK,0,12,2.35,6,0);
            for (int i=0;i<17;i++) {
                r.pose.pushPose();
                r.pose.translate(0,12,2.2-i*.018);
                r.pose.mulPose(Axis.ZP.rotationDegrees((float)(i*21+t*(.01+i*.002))));
                r.box(i%2==0?brass:wood,0,0,0,.07,1+i%5*.33,.06);
                r.pose.popPose();
            }
        }
    }
    private void interior(Ward w) {
        switch (w) {
            case LIBRARY -> {
                for (int i=0;i<22;i++) {
                    double a=i*.5;
                    double u=3.8*Math.cos(a),z=2+2.7*Math.sin(a),h=5+i*.62;
                    r.box(wood,u,h,z,2.5,.26,1.75);
                    if (i%4==0) {
                        r.box(HouseFitting.DESK.block(),u,h+.25,z,1,1,1);
                        r.box(lamp,u,h+1.3,z,.32,.47,.32);
                    }
                    r.prop(Items.BOOK,u,2+Math.abs(Math.sin(t*.014+i))*5,z,.67,t*.7);
                }
                r.prop(Items.LADDER,3*Math.sin(t*.012),3,4.25,4.5,0);
            }
            case MILL -> {
                for (int i=-1;i<=1;i++) {
                    r.pose.pushPose();
                    r.pose.translate(i*3,3,3.5);
                    r.pose.mulPose(Axis.ZP.rotationDegrees((float)(t*(i==0?1:-1))));
                    for (int j=0;j<8;j++) {
                        r.pose.mulPose(Axis.ZP.rotationDegrees(45));
                        r.box(brass,0,0,0,.19,1.55,.27);
                        r.box(steel,0,1.06,0,.94,.31,.42);
                    }
                    r.pose.popPose();
                }
                if (t%24000<100) {
                    double u=t%24000*.12-6;
                    courier(u,0,0);
                    courier(u-1.3,0,0);
                    r.actor(CHICKEN,u+.8,.15,0,-90,1);
                }
            }
            case MARKET -> {
                for (int side:new int[]{-1,1}) r.box(red,4+side*.73,0,4.42,.24,2.8,.48);
                r.box(brass,4,2.8,4.42,1.8,.29,.48);
                r.prop(Items.CLOCK,4,3.4,4.35,.85,180);
                for (int i=-2;i<=2;i++) {
                    r.actor(i%2==0 ? VILLAGER : CAT,2*i,0,3,180,.92);
                    if (i%2!=0) r.prop(Items.LEATHER_HELMET,2*i,.86,3,.74,0);
                    r.prop(i%2==0?Items.ENDER_PEARL:Items.BOOK,2*i,1.2,2.8,.72,t);
                }
            }
            case OFFICE -> {
                for (int i=-2;i<=2;i++) {
                    r.box(dark,i*2,0,3,1.2,1,1.2);
                    r.prop(switch (i) {
                        case -2 -> Items.POTION;
                        case -1 -> Items.MAGMA_CREAM;
                        case 0 -> Items.IRON_INGOT;
                        case 1 -> Items.SNOWBALL;
                        default -> Items.YELLOW_DYE;
                    },i*2,1.55,3,.74,t*.3);
                    for (int k:new int[]{-1,1}) r.box(brass,i*2+k*.56,1,3,.06,1.25,.06);
                    r.box(brass,i*2,2.25,3,1.2,.08,1.2);
                }
            }
            case HOMES -> {
                for (int i=0;i<5;i++) {
                    double y=(t*.035+i*.4)%2;
                    r.prop(Items.LAPIS_LAZULI,-2+.15*Math.sin(t*.08+i),y,1,.33,0);
                }
                r.box(steel,-2,0,1,1,.32,1);
                r.box(brass,-2,2,1,.58,.14,.58);
                r.actor(PARROT,2,.91,0,180,1);
                r.prop(Items.LEATHER_HELMET,2,1.69,0,.56,180);
                for (int i=-4;i<=4;i++) {
                    r.prop(i%2==0 ? Items.LEATHER_LEGGINGS : Items.LEATHER_CHESTPLATE,
                            i,3.6+i*i*.06,1,.85,Math.sin(t*.05+i)*22);
                    r.prop(Items.AZALEA,i,.48,3,1.2,0);
                }
                r.box(wood,3,0,0,1.6,.88,1.6);
                r.prop(Items.CAKE,3,1.22,0,.77,0);
            }
            case COURT -> {
                for (int i:new int[]{-1,1}) r.actor(IRON_GOLEM,2*i,0,0,180,1);
                r.box(green,0,0,3,1.9,1.25,1.36);
                r.box(green,0,1.25,3.48,1.9,1.38,.4);
                for (int i:new int[]{-1,1}) r.box(brass,i*.92,0,3,.22,1.6,1.45);
                r.box(lamp,0,6,3,.48,.48,.48);
            }
            case DEPTHS -> {
                for (int i=-4;i<=4;i++) r.box(steel,i,0,4,.35,5-Math.abs(i)*.5,.38);
            }
        }
    }
}
