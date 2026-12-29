package com.cybersicilian.exile_legends.emporium;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import static net.minecraft.world.item.Items.*;

/** The shop's permanent collection. All small props share the item atlas, with no inventories or ticking entities. */
final class EmporiumInterior {
    private static Block block(String name, Block fallback) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(name)).orElse(fallback);
    }

    private static ItemLike item(String name, ItemLike fallback) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(name)).map(i -> (ItemLike)i).orElse(fallback);
    }

    private static final Block OAK = Blocks.DARK_OAK_PLANKS,
            TRIM = block("exile_core:cut_brass", Blocks.RAW_GOLD_BLOCK),
            BRASS = block("exile_core:brass_pillar", Blocks.GOLD_BLOCK),
            REDWOOD = block("exile_wilderness:redwood_planks", Blocks.MANGROVE_PLANKS),
            PINE = block("exile_wilderness:windspar_planks", Blocks.SPRUCE_PLANKS),
            CHAIN_LINK = block("exile_core:brass_chain", Blocks.CHAIN),
            LAMP = block("exile_core:brass_lantern", Blocks.LANTERN),
            STARSTEEL = block("exile_core:starsteel_block", Blocks.OXIDIZED_COPPER),
            VELVET = Blocks.CYAN_TERRACOTTA, CLOTH = Blocks.RED_WOOL, WOOD = Blocks.STRIPPED_SPRUCE_WOOD;
    private static final ItemLike WINGS = item("exile_core:aurora_wings", ELYTRA);
    private static final ItemLike GEAR = item("exile_core:gold_gear", CLOCK);
    private static final int WARM = LightTexture.pack(13, 0), LIT = LightTexture.pack(15, 0), DIM = LightTexture.pack(10, 0);
    private static final Map<ItemLike, ItemStack> PROPS = new HashMap<>();
    private final Minecraft mc;
    private final PoseStack pose;
    private final MultiBufferSource.BufferSource buffers;
    private final double time;

    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != EmporiumRoom.DIMENSION) return;
        var camera = event.getCamera().getPosition();
        boolean surgery = MeatLabRoom.LAB.contains(camera);
        if (!surgery && !EmporiumRoom.ROOM.inflate(2).contains(camera)) return;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(.5 - camera.x, 64 - camera.y, -camera.z);
        var scene = new EmporiumInterior(mc, pose, mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (surgery) scene.laboratory(); else scene.draw();
        pose.popPose();
        scene.buffers.endBatch();
    }

    private EmporiumInterior(Minecraft mc, PoseStack pose, double time) {
        this.mc = mc;
        this.pose = pose;
        this.buffers = mc.renderBuffers().bufferSource();
        this.time = time;
    }

    private void laboratory() {
        var fabric = new EmporiumFinery(pose, buffers);
        fabric.specimens(time);
        box(STARSTEEL,0,1.00,-10.5,9,.13,1.15,WARM);
        box(BRASS,0,.92,-9.96,9,.07,.13,LIT);
        box(Blocks.DARK_PRISMARINE,0,.46,-9.98,9,.85,.09,WARM);
        box(Blocks.QUARTZ_BLOCK,0,1.09,-10.5,3.83,.08,1.08,LIT);
        box(Blocks.NETHER_WART_BLOCK,0,1.138,-10.52,1.88,.024,.5,DIM);
        for (double x : new double[]{-.73,.65}) {
            box(OAK,x,1.16,-10.51,.13,.05,1.11,WARM);
            box(TRIM,x,1.12,-9.94,.19,.17,.08,LIT);
        }
        for (int i=-5; i<=5; i++) {
            double x = i*.8;
            box(TRIM,x,.47,-9.90,.045,.80,.06,WARM);
            box(BRASS,x+.4,.54,-9.90,.21,.08,.06,LIT);
        }
        for (int s : new int[]{-1,1}) {
            double x=s*2.59;
            // Two tall perfusion tanks fed by pipes in the ceiling.
            for (double y : new double[]{1.28,4.08}) {
                box(STARSTEEL,x,y,-12.04,1.89,.35,1.79,WARM);
                box(TRIM,x,y+.19,-12.04,1.99,.09,1.89,LIT);
                box(TRIM,x,y-.19,-12.04,1.99,.09,1.89,LIT);
            }
            box(Blocks.CYAN_STAINED_GLASS,x,2.68,-12.04,1.78,2.43,1.66,LIT);
            for (double post : new double[]{x-.86,x+.86})
                box(BRASS,post,2.68,-11.22,.08,2.43,.08,WARM);
            box(Blocks.SEA_LANTERN,x,1.53,-12.04,1.54,.08,1.42,LIT);
            box(Blocks.WAXED_EXPOSED_COPPER,x,4.74,-12.04,.34,1.01,.34,WARM);
            box(Blocks.WAXED_EXPOSED_COPPER,s*1.51,5.27,-12.04,2.51,.34,.34,WARM);
            for (double y : new double[]{4.41,5.25})
                box(TRIM,x,y,-12.04,.51,.12,.51,LIT);
            for (int i=0; i<3; i++) {
                double z=-9.09+i*1.13;
                box(STARSTEEL,s*4,1,z,1.07,.12,1.10,DIM);
                jar(s*4,1.06,z,i==1 ? SPIDER_EYE : i==2 ? RABBIT_FOOT : BONE,.82,-90*s);
                box(Blocks.CHAIN,s*4,4.3,z,.8,3.42,.8,DIM);
                prop(i==1 ? SHEARS : i==2 ? IRON_AXE : CROSSBOW,s*4,2.57,z,.93,-90*s,160,LIT);
            }
            // Brass examination lamps, staggered and suspended on adjustable arms.
            for (int i=0; i<2; i++) {
                double z=-10.41+i*.58, h=3.17+i*.54, u=s*(1.19+1.79*i);
                box(CHAIN_LINK,u,(6+h)/2,z,1,6-h,1,WARM);
                box(STARSTEEL,u,h+.19,z,.53,.36,.53,WARM);
                box(TRIM,u,h,z,.83,.12,.83,LIT);
                box(Blocks.PEARLESCENT_FROGLIGHT,u,h-.12,z,.70,.14,.70,LIT);
            }
            for (int i=0; i<4; i++)
                jar(s*(2.07+i*.59),1.07,-10.52,s<0 ? (i%2==0 ? FERMENTED_SPIDER_EYE : GHAST_TEAR)
                        : (i%2==0 ? RABBIT_FOOT : PUFFERFISH),.41+.07*i,0);
            prop(s<0 ? SHEARS : IRON_SWORD,s*1.39,1.40,-10.57,.78,0,s*43,LIT);
            box(BRASS,s*.51,1,-6.99,.11,2.11,.17,LIT);
        }
        box(TRIM,0,2,-6.96,1.13,.15,.19,LIT);
        box(BRASS,-.26,1,-6.96,.14,.14,.19,LIT);
        prop(ENDER_EYE,0,.49,-9.85,.74,0,0,LIT);
    }

    private void draw() {
        var fabric = new EmporiumFinery(pose, buffers);
        fabric.draw(time);
        attic(fabric);
        tables();
        wing(-1, fabric);
        wing(1, fabric);

        counter(fabric);
        gallery();
        // The left cabinet deals in cures and curses. The right one measures impossible things.
        cabinet(-1, APOTHECARY);
        cabinet(1, INSTRUMENTS);
        for (int side : new int[]{-1, 1}) {
            box(REDWOOD, side * 3.85, 3.84, .5, .28, .31, 9, DIM);
            box(OAK, side * 4.05, 3.74, -2.53, 2.9, .38, .25, DIM);
            box(WOOD, side * 4.92, 1.93, -2.52, .32, 3.86, .36, WARM);
            for (double h : new double[]{.3, 2.54, 3.44})
                box(TRIM, side * 4.92, h, -2.52, .39, .14, .42, WARM);
        }
        // Keepsakes suspended at mismatched heights. The centre stays clear for the intro camera.
        hanging(-3.85, .32, 2.55, PUFFERFISH, .81, 18);
        hanging(-3.85, 1.27, 2.89, SPIDER_EYE, .53, 12);
        hanging(-3.85, 2.28, 2.45, NAUTILUS_SHELL, .82, 25);
        hanging(3.85, -.25, 2.64, CLOCK, .93, -20);
        hanging(3.85, .68, 2.95, TRIPWIRE_HOOK, .52, -30);
        hanging(3.85, 1.6, 2.39, GOAT_HORN, .8, -22);
        hanging(-4.26, -2.48, 2.98, AMETHYST_SHARD, .58, 0);
        hanging(4.25, -2.48, 3.04, ECHO_SHARD, .63, 0);
    }

    /** Both passages open beside the tills. In local space the visitor faces the far wall along -Z. */
    private void wing(int side, EmporiumFinery fabric) {
        pose.pushPose();
        pose.translate(side * 5.5, 0, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-90 * side));
        boolean garden = side < 0;
        Block trim = garden ? STARSTEEL : REDWOOD;
        for (int s : new int[]{-1,1}) {
            box(trim,s*1.04,1.46,.04,.22,2.92,.45,WARM);
            box(TRIM,s*1.04,2.42,.04,.27,.14,.54,LIT);
            box(OAK,s*.874,2.86,.06,.42,.35,.45,WARM);
            box(BRASS,s*.87,2.68,.06,.47,.06,.46,WARM);
        }
        box(trim,0,3.12,.04,2.44,.37,.49,WARM);
        prop(garden ? GLISTERING_MELON_SLICE : GEAR,0,3.13,.33,.65,0,0,LIT);
        // The cabinets run along both legs of the L-shaped worktop.
        double mid = 2 * side;
        box(OAK,mid,1.02,-5.42,6,.15,1.12,WARM);
        box(TRIM,mid,1.04,-4.84,6,.055,.07,WARM);
        box(REDWOOD,side*4.48,1.02,-2.49,1.1,.18,3.94,WARM);
        for (int i=0; i<5; i++) {
            double x = mid-2.15 + i*1.08;

            pile(side*4.48,1.16,-1.5-i*.58,2+i%4,.65);
            box(trim,x,4.83,-3,.25,.34,6,DIM);
        }
        for (int i = EmporiumLayout.FRONT; i < EmporiumLayout.PADS; i++) {
            if (EmporiumLayout.side(i) == side) vitrine(fabric, EmporiumLayout.z(i)*side, -5.44, i);
        }
        for (int s : new int[]{-1,1}) {
            box(OAK,mid+s*2.54,2.91,-5.77,.29,3.84,.4,WARM);
            box(TRIM,mid+s*2.54,4.05,-5.77,.39,.21,.48,LIT);
        }
        box(trim,mid,3.25,-5.92,4.86,2.91,.13,DIM);
        if (garden) {
            // Tangled stems wind up the wall and carry their own little constellation.
            for (int i=0; i<23; i++) {
                double t = i*.42;
                double x = mid+1.84*Math.sin(t), y = 3.24+Math.cos(t*2)*.93;
                box(i%3==0 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES,
                        x,y,-5.61,.72,.66,.54,WARM);
                if (i%3==1) box(Blocks.AMETHYST_CLUSTER,x,y+.38,-5.4,.54,.72,.54,LIT);
                fabric.spark(x,y+.24*Math.sin(time*.04+i),-5.12,.105);
            }
            prop(WINGS,mid,3.17,-4.98,2.1,0,0,LIT);
            prop(ENDER_EYE,mid,3.24+.12*Math.sin(time*.04),-4.92,.9,0,0,LIT);
        } else {
            // A clock whose twelve hours turn independently of the hands.
            for (int i=0; i<12; i++) {
                double t = i*Math.PI/6+time*.006;
                prop(i%3==0 ? CLOCK : GEAR,mid+1.45*Math.sin(t),3.26+1.15*Math.cos(t),
                        -5.53,.49,0,time*(i%2==0?1:-1),LIT);
            }
            prop(GEAR,mid,3.26,-5.62,1.96,0,-time*.45,LIT);
            prop(SPECTRAL_ARROW,mid,3.26,-5.38,1.56,0,time*.86,LIT);
            prop(ENDER_EYE,mid,3.26,-5.27,.46,0,0,LIT);
        }
        for (int i=0; i<9; i++) {
            double t = i*.77;
            double x = mid+2.34*Math.sin(t), z = -2.92+1.3*Math.cos(t);
            double y = 3.92 + .26*Math.sin(t*2+time*.02);
            if (Math.abs(x-mid) < 1.54) continue;
            box(CHAIN_LINK,x,(4.92+y)/2,z,.49,4.92-y,.49,WARM);
            if (garden) {
                box(Blocks.MOSS_BLOCK,x,y,z,.49,.39,.49,WARM);
                box(Blocks.SPORE_BLOSSOM,x,y-.47,z,.78,.63,.78,LIT);
            } else prop(i%2==0 ? CLOCK : GEAR,x,y,z,.79,-28*Math.cos(t),time+i*7,LIT);
        }
        pose.popPose();
    }

    private void tables() {
        for (int s : new int[]{-1, 1}) {
            box(WOOD, s * 4, 1.03, 2.5, 1.08, .105, 3.11, WARM);
            box(WOOD, s * 3, 1.026, 2.5, 1.07, .11, 1.1, WARM);
            box(TRIM, s * 3, .964, 3.038, 1.06, .052, .05, WARM);
            box(CLOTH, s * 3, 1.102, 2.5, .63, .05, 1.1, DIM);
            box(CLOTH, s * 3, .77, 3.064, .63, .67, .046, DIM);
            box(BRASS, s * 3, .43, 3.07, .64, .046, .058, WARM);
            prop(s == 1 ? GOLDEN_APPLE : GHAST_TEAR, s * 3, .76, 3.101, .34, 0, 0, LIT);
        }
        // Tall glass specimens and a broken stack of field notes.
        orrery();
        jar(-4, 1.1, 1.58, PUFFERFISH, .65, 40);
        jar(-3.85, 1.1, 3.41, MAGMA_CREAM, .58, 26);
        pile(-4.1, 1.09, 2.54, 5, .82);
        prop(SKELETON_SKULL, -4.1, 2.06, 2.55, .89, 38, -8, LIT);
        treasure();
        box(Blocks.BREWING_STAND, 4.07, 1.54, 3.4, .9, .91, .9, WARM);
        box(Blocks.DRAGON_EGG, 4, 1.72, 1.58, .89, .94, .89, LIT);
        box(TRIM, 4, 1.17, 1.58, .71, .17, .71, WARM);
        prop(SPLASH_POTION, 3.84, 1.37, 2.93, .55, -36, 12, LIT);
        prop(HONEY_BOTTLE, 4.20, 1.42, 2.53, .77, -42, -10, LIT);
        prop(GLASS_BOTTLE, 3.68, 1.36, 2.20, .54, -28, 8, WARM);
        // The back corners rise above the merchandise. Leave a quiet background directly behind each tray.
        for (int s : new int[]{-1, 1}) {
            pile(4.02 * s, 1.0, -2.69, 6, 1.02);
            box(LAMP, 4.02 * s, 2.43, -2.69, 1.0, 1.0, 1.0, LIT);
        }
    }

    /** A captive moon turns inside two moving brass rings. */
    private void orrery() {
        pose.pushPose();
        pose.translate(-3,1.13,2.45);
        box(STARSTEEL,0,.09,0,1.07,.18,1.08,WARM);
        box(BRASS,0,.21,0,.86,.13,.86,LIT);
        box(OAK,0,.36,0,.49,.24,.49,WARM);
        pose.translate(0,1.11,0);
        pose.mulPose(Axis.YP.rotationDegrees(52));
        for (int ring=0; ring<2; ring++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees((float)(time*.63+ring*90)));
            pose.mulPose(Axis.XP.rotationDegrees(ring==0 ? -24 : 31));
            for (int i=0; i<20; i++) {
                pose.mulPose(Axis.ZP.rotationDegrees(18));
                box(i%5==0 ? BRASS : TRIM,0,.79,0,.26,.076,.074,LIT);
                if (i%5==0) box(STARSTEEL,0,.79,0,.148,.145,.15,WARM);
            }
            pose.popPose();
        }
        prop(ENDER_EYE,0,0,0,1.18,time*.43,0,LIT);
        for (int i=0;i<3;i++) {
            double t = time*.032+i*2.094;
            prop(i==0 ? AMETHYST_SHARD : GOLD_NUGGET,.96*Math.sin(t),.31*Math.sin(t*2),
                    .96*Math.cos(t),.29,0,time,LIT);
        }
        pose.popPose();
    }

    /** A coffer of coins with an escaped, slowly turning, stepped jewel. */
    private void treasure() {
        pose.pushPose();
        pose.translate(3,1.13,2.45);
        pose.mulPose(Axis.YP.rotationDegrees(-49));
        box(REDWOOD,0,.28,0,1.39,.51,.90,WARM);
        for (double y : new double[]{.06,.51}) box(TRIM,0,y,0,1.44,.073,.95,LIT);
        for (double x : new double[]{-.49,.49}) box(BRASS,x,.28,0,.12,.51,.94,WARM);
        box(OAK,0,.39,.487,.34,.3,.04,DIM);
        prop(TRIPWIRE_HOOK,0,.39,.53,.31,0,0,LIT);
        pose.pushPose();
        pose.translate(0,.51,-.45);
        pose.mulPose(Axis.XP.rotationDegrees(-21));
        box(REDWOOD,0,.41,0,1.39,.82,.14,WARM);
        box(CLOTH,0,.41,.08,1.23,.66,.05,DIM);
        for (double x : new double[]{-.64,.64}) box(TRIM,x,.41,0,.09,.83,.2,LIT);
        box(BRASS,0,.81,0,1.41,.09,.19,LIT);
        pose.popPose();
        for (int i=0; i<21; i++) {
            double x = i%7*.19-.57, z = i/7*.25-.22;
            double h = .11+.18*Math.abs(Math.cos(i*3.7));
            box(i%3==0 ? Blocks.RAW_GOLD_BLOCK : Blocks.GOLD_BLOCK,x,.535+h*.5,z,.22,h,.23,LIT);
            if (i%4==0) prop(i%8==0 ? EMERALD : DIAMOND,x,.54+h,z+.06,.31,24,i*13,LIT);
        }
        pose.translate(0,1.39+.10*Math.sin(time*.045),.09);
        pose.mulPose(Axis.YP.rotationDegrees((float)(time*1.5)));
        for (int i=-3;i<=3;i++) {
            double w = .66-Math.abs(i)*.151;
            box(i==0 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.AMETHYST_BLOCK,0,i*.126,0,w,.127,w,LIT);
        }
        pose.popPose();
    }

    private void pile(double x, double y, double z, int books, double width) {
        for (int i = 0; i < books; i++) {
            pose.pushPose();
            pose.translate(x, y + i * .16, z);
            pose.mulPose(Axis.YP.rotationDegrees((float) (Math.sin(i * 17 + x) * 29)));
            Block cover = switch (i % 4) {
                case 0 -> Blocks.WARPED_PLANKS;
                case 1 -> Blocks.RED_TERRACOTTA;
                case 2 -> Blocks.PURPUR_BLOCK;
                default -> Blocks.GREEN_TERRACOTTA;
            };
            box(cover, 0, .08, 0, width, .16, width * .68, WARM);
            box(Blocks.BIRCH_PLANKS, .04, .08, .012, width * .91, .086, width * .69, WARM);
            pose.popPose();
        }
    }

    private void jar(double x, double y, double z, ItemLike thing, double size, double yaw) {
        box(STARSTEEL, x, y + .043, z, size, .086, size, WARM);
        box(Blocks.GLASS, x, y + size * .64, z, size * .92, size * 1.12, size * .92, LIT);
        box(TRIM, x, y + size * 1.25, z, size, .09, size, LIT);
        box(WOOD, x, y + size * 1.34, z, size * .49, .09, size * .49, WARM);
        prop(thing, x, y + size * .65 + .055 * Math.sin(time * .05 + z), z, size * .77,
                yaw + 19 * Math.sin(time * .024), 7, LIT);
    }

    private void attic(EmporiumFinery fabric) {
        // Tall bowed window. The shelves lean in above the customer like the walls of a narrow lane.
        box(OAK, 0, 3.87, -3.56, 10, .22, .83, DIM);
        box(TRIM, 0, 3.99, -3.44, 9.72, .053, .72, WARM);
        for (int s : new int[]{-1, 1}) {
            pose.pushPose();
            pose.translate(s * 5.1, 3.77, .5);
            pose.mulPose(Axis.ZP.rotationDegrees(s * 8));
            for (int i = 0; i < 9; i++) {
                for (int h = 0; h < 3; h++)
                    box(Blocks.BOOKSHELF, 0, .84 + h, i-4, 1, 1, 1, DIM);
                if (i % 2 == 0) box(REDWOOD, -.54 * s, 1.91, i - 4, .34, 3.8, .23, WARM);
            }
            for (int i = 0; i < 4; i++) box(PINE, -.14*s, .31 + i, 0, 1.5, .16, 9, DIM);
            pose.popPose();
            for (int i = 0; i < 6; i++) {
                double x = (4.58 - i * .42) * s;
                box(REDWOOD, x, 4.39 + i * .57, -3.60, .52, .75, .52, WARM);
                box(TRIM, x, 4.13 + i * .57, -3.295, .55, .061, .14, WARM);
            }
            box(REDWOOD, 4.06 * s, 4.28, .55, .34, .33, 8.99, DIM);
            for (int z = -3; z < 5; z++) {
                box(BRASS, 4.055 * s, 4.72, z, .083, .74, .08, WARM);
            }
            box(TRIM, s * 4.055, 5.13, .5, .15, .13, 8.95, WARM);
            for (int i = 0; i < 5; i++) {
                double y = 4.63 + .43 * Math.sin(i * 1.45 + s);
                double x = (2.46 + .42 * Math.cos(i * 1.7)) * s;
                double z = -2.28 + i * 1.32;
                box(CHAIN_LINK, x, (8+y)/2, z, .52, 8-y, .52, WARM);
                box(LAMP, x, y-.13, z, .9, .85, .9, LIT);
                fabric.spark(x, y-.30, z+.195, .49);
            }
        }
        // A spiral of escaped books takes the long way to the top shelf.
        for (int i = 0; i < 11; i++) {
            double t = time * .009 + i * .68;
            double x = -3.11 + .78 * Math.cos(t);
            double y = 3.13 + i * .36 + .1 * Math.sin(t * 3);
            double z = -.51 + Math.sin(t) * .74;
            pose.pushPose();
            pose.translate(x, y, z);
            pose.mulPose(Axis.YP.rotationDegrees((float)(-t * 57.3)));
            pose.mulPose(Axis.ZP.rotationDegrees((float)(Math.sin(t * 4) * 15)));
            pile(0,0,0,1,.62 + .15 * Math.sin(i));
            pose.popPose();
        }
        // An upside-down brass mechanism, driven by a pair of stolen wings.
        pose.pushPose();
        pose.translate(2.91, 4.71 + .16 * Math.cos(time * .035), -.78);
        pose.mulPose(Axis.YP.rotationDegrees(-21));
        prop(WINGS, 0, .14, -.15, 1.85, 0, -8, LIT);
        prop(GEAR, 0, 0, 0, .98, 0, time * .84, LIT);
        prop(ENDER_EYE, 0, 0, .095, .40, 0, 0, LIT);
        pose.popPose();
    }

    private void counter(EmporiumFinery fabric) {
        // A continuous lip over the old crate tops, with dark drawers and a scalloped runner in the centre.
        box(OAK, 0, .96, -1.47, 11, .14, 1.12, WARM);
        box(BRASS, 0, .985, -.901, 10.99, .035, .035, WARM);
        box(OAK, 0, .12, -.953, 11, .21, .14, DIM);
        for (int x = -5; x <= 5; x++) {
            box(OAK, x, .55, -.99, .996, .77, .13, DIM);
            if (Math.abs(x) <= 1) {
                double h = x == 0 ? .9 : .67;
                box(CLOTH, x, .93 - h / 2, -.9, .999, h, .049, WARM);
                box(TRIM, x, .96 - h, -.864, .998, .064, .047, WARM);
                prop(x == 0 ? ENDER_EYE : GOLD_NUGGET, x, .59, -.844, x == 0 ? .51 : .2, 0, 0, LIT);
            } else {
                for (double y : new double[]{.38, .72}) {
                    box(REDWOOD, x, y, -.904, .86, .28, .07, WARM);
                    box(OAK, x, y, -.86, .38, .19, .03, DIM);
                    box(BRASS, x, y, -.814, .25, .095, .082, LIT);
                }
            }
        }
        for (int i = 0; i < EmporiumLayout.FRONT; i++) {
            vitrine(fabric,EmporiumLayout.x(i)-.5,EmporiumLayout.z(i),i);
        }
        // His ledger, quill and loose change.
        prop(WRITABLE_BOOK, -.29, 1.21, -1.75, .35, 12, -14, WARM);
        prop(FEATHER, -.31, 1.38, -1.78, .38, 7, 8, LIT);
        prop(GOLD_NUGGET, .32, 1.145, -1.26, .24, -20, -5, LIT);
    }

    private void vitrine(EmporiumFinery fabric, double x, double z, int slot) {
        pose.pushPose();
        pose.translate(x,0,z);
        box(BRASS,0,1.08,0,1.27,.082,1.025,WARM);
        box(VELVET,0,1.127,0,1.18,.032,.95,LIT);
        fabric.caseGlass();
        for (double sign : new double[]{-1,1}) {
            box(TRIM,sign*.611,1.633,-.474,.044,1.05,.044,WARM);
            box(TRIM,sign*.611,1.633,.474,.031,1.05,.031,WARM);
            box(BRASS,sign*.61,2.143,.475,.094,.094,.083,LIT);
        }
        box(TRIM,0,2.155,0,1.29,.052,1.01,WARM);
        box(OAK,0,2.205,0,1.19,.047,.94,WARM);
        var page = BoulScreen.labels();
        if (page != null && slot < page.cards().size()) {
            var card = page.cards().get(slot);
            // Waxed twine runs from the specimen over the brass lip to the eyelet.
            if (!card.sold()) {
                thread(.07,1.48,.04,.20,1.17,.53);
                thread(.20,1.17,.53,0,.89,.781);
                thread(.08,1.49,.04,-.10,1.32,.045);
            }
            pose.translate(0,.883,.786);
            pose.mulPose(Axis.ZP.rotationDegrees((float)(Math.sin(slot*73+24)*5 + 1.7*Math.sin(time*.026+slot))));
            fabric.cartouche();
            var lines = mc.font.split(BoulTag.read(page,slot,false), 93);
            int n = lines.size();
            float k = Math.min(.0117f,.391f/(10 * Math.max(1,n)));
            pose.translate(0,-.291,.012);
            pose.scale(k,-k,k);
            for (int i=0; i<n; i++) {
                var line = lines.get(i);
                mc.font.drawInBatch(line,-mc.font.width(line)*.5f,(i-(n-1)*.5f)*10-4,
                        card.sold() ? 0xffc59883 : 0xffffe5a7,false,pose.last().pose(),buffers,
                        net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
            }
        }
        pose.popPose();
    }

    private void thread(double x, double y, double z, double u, double v, double w) {
        double dx=u-x, dy=v-y, dz=w-z;
        pose.pushPose();
        pose.translate((x+u)*.5,(y+v)*.5,(z+w)*.5);
        pose.mulPose(Axis.YP.rotation((float)Math.atan2(dx,dz)));
        pose.mulPose(Axis.XP.rotation((float)-Math.atan2(dy,Math.hypot(dx,dz))));
        box(Blocks.BIRCH_PLANKS,0,0,0,.022,.022,Math.sqrt(dx*dx+dy*dy+dz*dz),LIT);
        pose.popPose();
    }

    private void gallery() {
        // Midnight blue alcove, five framed impressions and a deliberately quiet patch behind Rhev's ears.
        box(Blocks.BLUE_TERRACOTTA, 0, 2, -3.935, 8.48, 3.99, .12, DIM);
        box(Blocks.SPRUCE_PLANKS, 0, 1.39, -3.802, 1.77, 1.19, .19, DIM);
        for (int i = 0; i < EmporiumLayout.CASES; i++) {
            double x = EmporiumLayout.frame(i) - .5;
            box(OAK, x, 2.94, -3.8, 1.61, 1.77, .22, WARM);
            box(TRIM, x, 2.94, -3.659, 1.49, 1.56, .08, WARM);
            box(i == 2 ? Blocks.RED_TERRACOTTA : VELVET, x, 2.94, -3.60, 1.37, 1.44, .056, DIM);
            box(Blocks.GLASS, x, 2.94, -3.417, 1.42, 1.48, .32, DIM);
            box(BRASS, x, 2.175, -3.52, .41, .092, .11, LIT);
            for (int sign : new int[]{-1, 1}) {
                box(TRIM, x + .63 * sign, 3.58, -3.542, .17, .17, .076, LIT);
                box(TRIM, x + .63 * sign, 2.29, -3.542, .17, .17, .076, LIT);
            }
        }
        box(OAK, 0, 2.048, -3.56, 8.48, .145, .87, WARM);
        box(TRIM, 0, 2.073, -3.106, 8.46, .038, .05, WARM);
        for (int s : new int[]{-1, 1}) {
            box(CLOTH, 4.37 * s, 2.25, -3.54, .41, 3.5, .73, DIM);
            box(TRIM, 4.37 * s, 2.2, -3.54, .5, .19, .81, WARM);
            box(OAK, 2.58 * s, .91, -3.57, 3.42, .17, .86, WARM);
            box(OAK, 2.54 * s, 1.51, -3.86, 3.18, 1.01, .16, DIM);
            box(OAK, 3.2 * s, 1.52, -3.45, .12, 1.06, .74, DIM);
        }
        row(-3.04, 1.14, -3.39, .68, BREWING_STAND, DRAGON_BREATH, TOTEM_OF_UNDYING);
        row(1.41, 1.14, -3.39, .68, HEART_OF_THE_SEA, ENCHANTED_BOOK, BLAZE_POWDER);
        // Tiny moons orbit the lamp.
        for (int i = 0; i < 3; i++) {
            double angle = time * .028 + i * 2.094;
            prop(i == 0 ? ENDER_PEARL : PRISMARINE_CRYSTALS, 4.04 + Math.cos(angle) * .49,
                    2.29 + Math.sin(angle) * .22, -2.6 + Math.sin(angle) * .26, .22, 0, time, LIT);
        }

    }

    private static final ItemLike[][] APOTHECARY = {
        {SNIFFER_EGG, RABBIT_FOOT, GLISTERING_MELON_SLICE, FERMENTED_SPIDER_EYE, SEA_PICKLE, TURTLE_EGG},
        {HONEY_BOTTLE, GHAST_TEAR, MAGMA_CREAM, GLOW_INK_SAC, EXPERIENCE_BOTTLE, FERMENTED_SPIDER_EYE},
        {WITHER_SKELETON_SKULL, DRAGON_BREATH, item("exile_core:life_crystal", CHORUS_FRUIT), item("exile_core:dragonfly_wings", PHANTOM_MEMBRANE), item("exile_legends:lawn_flamingo", POISONOUS_POTATO), TURTLE_SCUTE}
    };
    private static final ItemLike[][] INSTRUMENTS = {
        {item("exile_core:parts_pouch", MUSIC_DISC_11), BRUSH, item("exile_core:brass_compass", RECOVERY_COMPASS), COPPER_BULB, item("exile_core:focus_lens", TRIDENT), SPYGLASS},
        {AMETHYST_CLUSTER, item("exile_legends:omen", ENDER_EYE), item("exile_core:mana_crystal", ECHO_SHARD), item("exile_legends:disco_ball", CLOCK), FIREWORK_ROCKET, item("exile_legends:chronicle", MUSIC_DISC_PIGSTEP)},
        {BEE_NEST, item("exile_legends:haunt_lantern", REDSTONE_TORCH), HEAVY_CORE, item("exile_core:gold_gear", LIGHTNING_ROD), TOTEM_OF_UNDYING, END_CRYSTAL}
    };

    private void cabinet(int side, ItemLike[][] rows) {
        pose.pushPose();
        pose.translate(5.09 * side, 0, 2.60);
        pose.mulPose(Axis.YP.rotationDegrees(-90 * side));
        pose.scale(.59f,1,1);
        box(OAK, 0, 2.34, -.29, 5.15, 2.7, .14, DIM);
        for (int row = 0; row < rows.length; row++) {
            double y = 1.04 + row * .86;
            box(WOOD, 0, y, .04, 5.1, .13, .84, WARM);
            box(TRIM, 0, y, .47, 5.12, .042, .03, WARM);
            row(-2.05, y + .06, .14, .82, rows[row]);
        }
        for (double x : new double[]{-2.56, 0, 2.56}) box(OAK, x, 2.26, .06, .13, 2.71, .87, DIM);
        pose.popPose();
    }

    private void row(double left, double base, double z, double step, ItemLike... things) {
        for (int i = 0; i < things.length; i++) {
            double size = step * (.79 + .11 * Math.sin(i * 5 + base * 4));
            prop(things[i], left + step * i, base + size * .49, z, size, i % 2 == 0 ? 9 : -11, i % 3 * 8 - 8, WARM);
        }
    }

    private void hanging(double x, double z, double y, ItemLike item, double size, double angle) {
        double top = y + size * .36;
        box(CHAIN_LINK, x, (3.75 + top) / 2, z, .6, 3.75 - top, .6, WARM);
        prop(item, x, y, z, size, angle + Math.sin(time * .034 + x) * 12, Math.sin(time * .04 + z) * 6, LIT);
    }

    private void box(Block material, double x, double y, double z, double w, double h, double d, int light) {
        pose.pushPose();
        pose.translate(x - w / 2, y - h / 2, z - d / 2);
        pose.scale((float) w, (float) h, (float) d);
        mc.getBlockRenderer().renderSingleBlock(material.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private void prop(ItemLike item, double x, double y, double z, double size, double yaw, double tilt, int light) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees((float) yaw));
        pose.mulPose(Axis.ZP.rotationDegrees((float) tilt));
        pose.scale((float) size, (float) size, (float) size);
        mc.getItemRenderer().renderStatic(PROPS.computeIfAbsent(item, ItemStack::new),
                ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0);
        pose.popPose();
    }
}
