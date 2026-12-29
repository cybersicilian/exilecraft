package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.lumber.CuredWood;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.mojang.math.Axis;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import static net.minecraft.world.entity.EntityType.*;

/** One set of cues for each observer, keyed by their server clock. Y=0 is the walking surface. */
final class HouseScenes {
    private final HouseCast r;
    private final Docket d;
    private final double t;
    private final int s;
    private final Block gold=FrontierRegistries.BELLBRONZE_BLOCK.get(), wood=CuredWood.PLANKS.get(),
            lamp=HouseFitting.LAMP.block(), cloth=FrontierRegistries.FORGE_TILES.get();
    private static final ItemStack[][] LOTS = Provenance.LOTS.stream()
            .map(l->new ItemStack[]{l.display(false),l.display(true)}).toArray(ItemStack[][]::new);
    HouseScenes(HouseCast r,Docket d,double t) { this.r=r; this.d=d; this.t=t; s=d.step; }

    void draw(Vec3 player, Vec3 escort) {
        if (d.deep()) { r.bird(0,2,-6,1.05); return; }
        if (d.beams()) for (int i=0;i<(d.q==2 ? 3 : 4);i++) {
            double x=d.beam(i), z=d.row(i), radius=d.q==2 ? 2 : 3.2;
            r.box(lamp,x,.02,z,radius*2,.08,1.3);
            r.box(gold,x,.1,z,.08,6,.08);
            r.box(lamp,x,6,z,.6,.5,.6);
        }
        switch (d.q) {
            case 0 -> succession();
            case 1 -> {
                if (s>=4) boul(1,.45,-9,0,true);
                else boul(player.x-1.3,0,player.z-.6,40,false);
                r.actor(VILLAGER,7,0,1,0,1);
                r.actor(VILLAGER,7,0,-10,35,1);
                if (s>=4) r.prop(Items.PAPER,6,1.35,-10,.72,0);
            }
            case 2 -> {
                for (int side : new int[]{-1,1}) {
                    r.actor(IRON_GOLEM,side*6,0,-11,side*40,1);
                    for (int i=0;i<6;i++) r.box(gold,side*(3+i*.8),0,-13,.75,1+i%3,.8);
                }
                r.prop(s<2 ? Items.PAPER : Items.POTATO,0,1,-10,1.2,0);
                r.prop(Items.WRITABLE_BOOK,7,1.5,-7,.8,0);
            }
            case 3 -> {
                r.actor(VILLAGER,0,.4,11,0,1);
                crown(0,2.42,11,.6);
                r.actor(VILLAGER,-4,0,7.6,30,.85);
                for (int i=0;i<12;i++) r.actor(VILLAGER,(i<6?-1:1)*(3+i%6),0,5.8F,i<6?-90:90,.74);
                for (int i=0;i<5;i++) {
                    r.actor(EVOKER,i-2,0,2,0,1);
                    r.prop(Items.SKELETON_SKULL,i-2,1.63,2.31,1.15,0);
                }
                r.actor(WITHER_SKELETON,2,0,-.4,45,1.12);
                r.actor(BLAZE,2,1.18,-.4,45,.92);
                boul(-5,0,-4,-35,false); boul(5,0,-7,35,false);
                chairman(-11,s==7);
            }
            case 4 -> { boul(1,0,4,35,false); r.prop(Items.PAPER,0,1.45,4,1,0); }
            case 5 -> delegation(escort);
            case 6 -> market();
            case 7 -> {
                r.actor(VILLAGER,-6,0,5,90,1);
                for (int i=0;i<17;i++) {
                    double z=9-i*1.1;
                    r.prop(i%2==0 ? Items.MAP : Items.PAPER,-8.4,2.7+(i%3)*.38,z,1.45,90);
                    r.box(gold,-8.38,2.5+(i%3)*.38,z,.06,.06,1.2);
                }
                for (int i=0;i<(s+1)/2;i++) r.prop(switch(i) {
                    case 0 -> Items.EGG;
                    case 1 -> Items.SADDLE;
                    case 2 -> Items.RED_MUSHROOM;
                    case 3 -> Items.BUCKET;
                    default -> Items.GOLDEN_HELMET;
                },-8.35,1.7,9-i*4,1.4,90);
                boul(8,0,0,90,false);
            }
            case 8 -> {
                for (int i=0;i<17;i++) {
                    var seat=d.task().stops().get(i);
                    int side=Integer.signum(seat.x());
                    boul(seat.x()+side*1.5,.46,seat.z()-(i==16?1:0),side*90,true);
                    if (i<s) r.prop(Items.PAPER,seat.x(),1.25,seat.z(),.55,side*90);
                }
                chairman(-3,s>=18);
            }
            case 9 -> history();
            case 10 -> {
                for (int i=0;i<6;i++) {
                    boolean lit=d.tracing() && d.flash(d.clock/20)==i+1 && d.clock%20<14;
                    r.box(lit ? lamp : gold,i*2-5,.26,6,.7,lit ? 1.7 : .08,.7);
                }
            }
        }
    }
    private void boul(double x,double y,double z,float yaw,boolean seated) {
        r.actor(seated ? HouseOfBoul.DELEGATE.get() : EmporiumInit.RHEV_BOUL.get(),x,y,z,yaw,1);
    }
    private void crown(double x,double y,double z,double size) { r.prop(LOTS[1][1],x,y,z,size,0); }
    private void chairman(int z,boolean vote) {
        r.box(cloth,0,0,z-.45,1.5,2,.3);
        for (int i : new int[]{-1,1}) r.box(cloth,i*.63,0,z,.26,.87,1.1);
        r.box(gold,0,.33,z+.51,.75,.18,.07);
        if (vote) r.prop(Items.PAPER,0,.35,z+1.2,.75,0);
    }
    private void succession() {
        if (s==0) boul(1,.44,5,70,true);
        int k=s<2 ? d.claimant() : d.sovereign-1;
        if (s>=1) {
            double x=s<2 ? Math.max(0,1-(t%100)/20)*3 : 0;
            if (k==1) r.actor(VINDICATOR,x,0,-1,0,1);
            else if (k==4) r.actor(HORSE,x,0,-1,0,1);
            else r.actor(VILLAGER,x,0,-1,0,k==2?.53:1);
            if (k==0) crown(x,2,-1,.55);
            if (k==3) r.prop(Items.WATER_BUCKET,x-.55,1,-.6,.55,0);
            if (s==3) {
                crown(0,(k==2?1.18:2.15)+Math.max(0,2-t/24),-.5,1);
                for (int i : new int[]{-1,1}) {
                    r.actor(VILLAGER,i*2,0,-1,i*60,1);
                    r.prop(Items.GOAT_HORN,i*1.6,1.32,-.5,.86,0);
                }
            }
        }
        r.prop(LOTS[0][0],0,s<2 ? 1.36 : 2.1,0,1.6,0);
    }
    private void delegation(Vec3 p) {
        if (s>0 && s<7 && p.length()<24) robe(p.x,p.y,p.z,s==2 || s==5 ? .63 : 1,false);
        if (s==0) robe(0,0,9,1,false);
        for (int i : new int[]{-2,-1,1,2}) robe(3*i,0,-13,1,s==7 && t>10+6*Math.abs(i));
        if (s==7) robe(0,0,-11,1,true);
    }
    private void robe(double x,double y,double z,double h,boolean reveal) {
        r.pose.pushPose();
        r.pose.translate(x,y,z);
        r.pose.mulPose(Axis.ZP.rotationDegrees((float)(Math.sin(r.time*.13+x)*3)));
        r.pose.scale(1,(float)h,1);
        for (int j=0;j<3;j++) boul(0,j*.88,0,0,false);
        if (!reveal) {
            for (int j=0;j<5;j++) {
                double w=1.25-j*.086;
                r.box(j==0 || j==4 ? gold : cloth,0,.1+j*.425,0,w,.43,w);
            }
            r.box(gold,0,.23,.65,.09,1.86,.06);
            r.box(cloth,s==4 ? .94 : .59,1.25,.1,s==4 ? 1.22 : .45,.36,.43);
            crown(0,2.88,0,.84);
        }
        r.pose.popPose();
    }
    private void history() {
        for (int i=0;i<3;i++) {
            var st=d.task().stops().get(1+2*i);
            boolean placed=s>1+2*i;
            if (i<2) {
                r.box(wood,st.x()+1,.1,st.z(),2,.52,.94);
                r.pose.pushPose();
                r.pose.translate(st.x()+1.9,.88,st.z());
                r.pose.mulPose(Axis.ZP.rotationDegrees(90));
                r.actor(i==0 ? VINDICATOR : VILLAGER,0,0,0,0,.91);
                r.pose.popPose();
            } else r.actor(VILLAGER,st.x(),0,st.z(),0,1);
            if (placed) r.prop(LOTS[i][1],st.x()+.3,i==1 ? 1.42 : .84,st.z()+.48,.7,0);
            r.prop(LOTS[i][placed?1:0],2+i*1.5,1.45,10,1,0);
        }
        // A gilt miniature of the Winter Palace hangs on the far wall.
        r.box(gold,5,1.4,-6.43,3.5,2.78,.1);
        r.box(wood,5,1.55,-6.35,3.2,2.48,.1);
        r.pose.pushPose();
        r.pose.translate(5,1.7,-6.2);
        r.pose.scale(1,1,.16F);
        r.actor(VILLAGER,0,0,0,0,1);
        crown(0,2,0,.75);
        r.bird(1,0,0,.63);
        r.pose.popPose();
        r.bird(-8,0,2,.87);
        r.actor(HORSE,8,0,-13,25,1);
    }

    private double phase(double start,double span) { return d.playing() ? Math.clamp((t-start)/span,0,1) : 0; }
    private void market() {
        double hand=phase(0,40);
        r.pose.pushPose();
        r.pose.translate(0,3.45,0);
        r.pose.mulPose(Axis.ZP.rotationDegrees((float)(30*(1-hand))));
        r.box(gold,0,-.05,0,.1,.94,.08);
        r.pose.popPose();
        r.prop(Items.CLOCK,0,3.45,-.1,2.5,0);
        double release=phase(40,60), cart=phase(90,78), collapse=phase(144,30), dinner=phase(163,62);
        r.prop(Items.FLOWER_POT,s>0?-8:-7,1.33,8,.76,0);
        r.prop(Items.POPPY,s>0?-8:-7,1.68,8,.7,0);
        r.actor(CHICKEN,7-9*release,.3*Math.abs(Math.sin(12*release)),7-8*release,135,1);
        r.actor(VILLAGER,-7,0,2,0,1);
        if (s>2) {
            r.prop(Items.BLUE_WOOL,-7,1.98,2,.72,0);
            r.prop(Items.BLUE_CARPET,-7,1.81,2,1.37,0);
        }
        if (s>6) {
            r.box(cloth,-6,1,-6.32,.18,.5,.14);
            r.box(cloth,-5.88,1,-6.32,.36,.15,.14);
        }
        for (int i=0;i<36;i++) {
            int side=i%2==0 ? 1 : -1;
            double scatter=phase(48+i*2.6,24);
            r.actor(VILLAGER,side*(2.5+i%6+scatter*1.3),Math.sin(scatter*Math.PI)*.3,
                    5-i/6*3+scatter*side,side*70,.83);
        }
        double x=7-10*cart,z=1-4*cart;
        r.actor(HORSE,x-2,0,z,90,1);
        r.box(wood,x,.57,z,2.5,.62,1.55);
        for (int i=-1;i<=1;i+=2) for (int j=-1;j<=1;j+=2)
            if (i!=1 || j!=1 || s<=3) r.prop(Items.MUSIC_DISC_13,x+i*.8,.5,z+j*.82,1.22,0);
        for (int i=-1;i<=1;i++) r.prop(Items.HONEYCOMB,x+i*.72,1.45,z,.8,0);
        r.pose.pushPose();
        r.pose.translate(-4,0,-3);
        r.pose.mulPose(Axis.ZP.rotationDegrees((float)(-82*collapse)));
        for (int i : new int[]{-1,1}) r.box(wood,0,0,i,.15,2.65,.15);
        for (int i=-2;i<=2;i++) r.box(i%2==0 ? cloth : gold,0,2.5,i*.55,2,.22,.55);
        r.pose.popPose();
        if (d.playing() && t>=166 && t<174) r.actor(LIGHTNING_BOLT,-3,0,-3,0,1);
        for (int i : new int[]{-1,1}) r.actor(VILLAGER,i*(5-4.3*dinner),0,-2,i*90,1);
    }
}
