package com.cybersicilian.exile_core.multiblock.form;

import com.crist.celestech.procesado.ProcesadoBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import com.cybersicilian.exile_core.gametest.Arena;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rearth.oritech.block.entity.processing.PoweredFurnaceBlockEntity;
import rearth.oritech.init.BlockContent;
import rearth.oritech.util.Geometry;

/** Two native machines, both written mid-recipe under the pack pin. Observe the same
 * unmodified chunk after changing just the Oritech jar. No manually restored entities. */
@GameTestHolder("exile_migration")
@PrefixGameTestTemplate(false)
public final class MigrationTest {
    private static final BlockPos A=new BlockPos(86,73,88), B=new BlockPos(91,73,88);
    private static final int CUT=25;

    private static String version(String mod) {
        return ModList.get().getModContainerById(mod).orElseThrow().getModInfo().getVersion().toString();
    }

    private static BlockPos core(PoweredFurnaceBlockEntity a) {
        return A.offset(Geometry.rotatePosition(a.getCorePositions().getFirst(),a.getFacingForMultiblock()));
    }
    private static BlockPos addon(PoweredFurnaceBlockEntity a) {
        return A.offset(Geometry.rotatePosition(a.getAddonSlots().getFirst(),a.getFacingForAddon()));
    }
    private static void build(GameTestHelper h) {
        var l=h.getLevel();
        h.assertTrue(l.getBlockState(A).isAir() && l.getBlockState(B).isAir(),"not empty");
        l.setBlockAndUpdate(A,BlockContent.POWERED_FURNACE_BLOCK.defaultBlockState());
        var a=(PoweredFurnaceBlockEntity)l.getBlockEntity(A);
        l.setBlockAndUpdate(core(a),BlockContent.MACHINE_CORE_2.defaultBlockState());
        l.setBlockAndUpdate(addon(a),BlockContent.MACHINE_SPEED_ADDON.defaultBlockState());
        h.assertTrue(a.initMultiblock(l.getBlockState(A)),"formation");
        a.initAddons();
        a.inventory.setItem(0,new ItemStack(Items.RAW_IRON));
        a.getEnergyStorage().insertIgnoringLimit(a.getEnergyStorage().getCapacity(),false);
        a.setChanged();
        l.setBlockAndUpdate(B,BuiltInRegistries.BLOCK.get(ResourceLocation.parse("celestech:resonant_pulverizer")).defaultBlockState());
        l.setBlockAndUpdate(B.above(),BuiltInRegistries.BLOCK.get(ResourceLocation.parse("celestech:machine_part")).defaultBlockState());
        var b=(ProcesadoBE)l.getBlockEntity(B);
        b.comprobarEstructura();
        for (int i=0;i<100 && b.energia().receiveEnergy(20000,false)>0;i++) {}
        b.inventario().setStackInSlot(0,new ItemStack(Items.COBBLESTONE));
        b.setChanged();
        System.out.println("M3845-NATIVE-CONFIG furnace,"+a.getEnergyStorage().getAmount()+","+a.getRecipeDuration()+","
                +a.getDisplayedEnergyUsage()+","+a.getSpeedMultiplier());
        System.out.println("M3845-NATIVE-CONFIG pulverizer,"+b.energia().getEnergyStored()+","+b.inventario().getSlots()+","
                +b.estado()+","+b.nivel());
    }
    private static void inspect(GameTestHelper h,String phase,PoweredFurnaceBlockEntity a,ProcesadoBE b) {
        var l=h.getLevel();
        h.assertTrue(a.getCoreQuality()==2 && a.getConnectedCores().contains(core(a)),"lost native core");
        h.assertTrue(a.getConnectedAddons().contains(addon(a)),"lost native addon");
        h.assertTrue(b.isFormado(),"pulverizer structure lost, chunk loaded="+l.isLoaded(B));
        h.assertTrue(l.getBlockState(addon(a)).is(BlockContent.MACHINE_SPEED_ADDON)
                && l.getBlockState(core(a)).is(BlockContent.MACHINE_CORE_2),"wrong linked blocks");
        for (var p:new BlockPos[]{A,core(a),B,B.above()}) for (Direction side:Direction.values()) {
            var charge=l.getCapability(Capabilities.EnergyStorage.BLOCK,p,side);
            var items=l.getCapability(Capabilities.ItemHandler.BLOCK,p,side);
            h.assertTrue(charge!=null && charge.canReceive() && items!=null && items.getSlots()==(p.equals(A)||p.equals(core(a))?2:3),
                    "lost port "+p+" "+side);
        }
        System.out.println("M3845-LINKS "+phase+","+a.getFacingForMultiblock()+","+a.getFacingForAddon()+","+core(a).asLong()
                +","+addon(a).asLong()+","+b.frente()+","+b.nivel()+","+a.getCoreQuality()+","+a.getSpeedMultiplier());
    }
    private static void checkWrench(GameTestHelper h,BlockPos linked) {
        var level=h.getLevel();
        var other=A.south(3);
        var fresh=other.above();
        level.setBlockAndUpdate(other,BlockContent.POWERED_FURNACE_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(fresh,BlockContent.MACHINE_CORE_2.defaultBlockState());
        var declared=(PoweredFurnaceBlockEntity)level.getBlockEntity(other);
        h.assertTrue(declared.initMultiblock(level.getBlockState(other)),"new core failed");
        var items=Capabilities.ItemHandler.BLOCK;
        var energy=Capabilities.EnergyStorage.BLOCK;
        var side=Direction.UP;
        h.assertTrue(level.getCapability(items,fresh,side)==null && level.getCapability(energy,fresh,side)==null,
                "new plain core acquired legacy access");
        var old=level.getCapability(items,linked,side);
        var power=level.getCapability(energy,linked,side);
        h.assertTrue(old.extractItem(1,1,true).is(Items.IRON_INGOT) && power.receiveEnergy(1,true)==1,"legacy use");
        var actor=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        var tool=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("oritech:wrench")));
        actor.setItemInHand(hand,tool);
        var hit=new net.minecraft.world.phys.BlockHitResult(linked.getCenter(),side,linked,false);
        for (int i=1;i<=6;i++) {
            level.getBlockState(linked).useItemOn(tool,level,actor,hand,hit);
            h.assertTrue(power.receiveEnergy(1,true)==0 && old.extractItem(1,1,true).isEmpty(),"old handle after wrench "+i);
            var next=level.getCapability(items,linked,side);
            var nextPower=level.getCapability(energy,linked,side);
            h.assertTrue((next!=null)==(i==1 || i==2) && (nextPower!=null)==(i==5),"wrong role "+i);
            if (i==1) h.assertTrue(next.extractItem(1,1,true).isEmpty(),"item-in also extracts");
            if (i==2) h.assertTrue(next.extractItem(1,1,true).is(Items.IRON_INGOT),"item-out failed");
        }
        System.out.println("M3845-PORTS sealed fresh, six wrench detents, stale handles closed");
    }

    private static String furnace(PoweredFurnaceBlockEntity a) {
        return a.getEnergyStorage().getAmount()+","+a.inventory.getItem(0).getCount()+","
                +a.inventory.getItem(1).getCount()+","+a.progress;
    }
    private static String pulverizer(ProcesadoBE b) {
        var inv=b.inventario();
        int output=0;
        for(int i=0;i<inv.getSlots();i++) if (inv.getStackInSlot(i).is(Items.SAND)) output+=inv.getStackInSlot(i).getCount();
        return b.energia().getEnergyStored()+","+inv.getStackInSlot(0).getCount()+","+output+","
                +b.progreso()+","+b.estado()+","+b.pausa()+","+b.isFormado();
    }

    @GameTest(template="empty",batch="native_disk",timeoutTicks=1050)
    public static void copyWorld(GameTestHelper h) {
        String phase=System.getProperty("exile.test.phase","");
        boolean save=phase.equals("save");
        h.assertTrue(save || phase.equals("resume"),"missing phase");
        var part=BuiltInRegistries.ITEM.get(ResourceLocation.parse("oritech:superconductor"));
        h.assertTrue(part!=Items.AIR && (part instanceof BlockItem)==save,"wrong item provider");
        h.assertTrue(version("oritech").equals(save?"1.2.14":"1.2.15"),"wrong version "+version("oritech"));
        System.out.println("M3845-VERSIONS "+phase+","+version("oritech")+","+version("celestech"));
        h.assertTrue(h.absolutePos(BlockPos.ZERO).distSqr(A)>1024,"test overlap");
        var l=h.getLevel();
        // Force the two-chunk ring first. Entity presence alone is insufficient for
        // CelesTech, which also requires Level.shouldTickBlocksAt for each member chunk.
        // This unrotated template has absolute coordinates. The vanilla helper's
        // relativePos adds a half turn in this version, so verify the round trip.
        var anchor=h.absolutePos(BlockPos.ZERO);
        var one=A.subtract(anchor);
        var two=B.subtract(anchor);
        h.assertTrue(h.absolutePos(one).equals(A) && h.absolutePos(two).equals(B),"rotated migration fixture");
        Arena.forceLoad(h,one,two);
        h.assertTrue(l.getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(A)),"wrong ticket");
        var run=new Observation(h,save);
        if (!save) run.open();
        // GameTest removes scheduled tasks while iterating over them. Schedule the
        // series up front so a callback never edits the active iterator.
        for (int i=1;i<=1030;i++) {
            int tick=i;
            h.runAfterDelay(tick,()->run.observe(tick));
        }
    }

    private static final class Observation {
        private final GameTestHelper h;
        private final boolean save;
        private final net.minecraft.server.level.ServerLevel l;
        private PoweredFurnaceBlockEntity a;
        private ProcesadoBE b;
        private String firstA,firstB;
        private int complete;
        private long previous;
        Observation(GameTestHelper helper,boolean writing) {
            h=helper;
            save=writing;
            l=h.getLevel();
            complete=save?0:CUT;
        }

        private void boundary(String phase) {
            var written=b.saveWithoutMetadata(l.registryAccess());
            float raw=written.getFloat("progreso");
            String recipe=written.getString("receta");
            System.out.println("M3845-DISK "+phase+","+raw+","+recipe+","+b.progreso()+","+(b.receta()!=null));
            h.assertTrue(raw==CUT && !recipe.isBlank(),"lost work or recipe identity");
        }

        void open() {
            if (save) build(h);
            a=(PoweredFurnaceBlockEntity)l.getBlockEntity(A);
            b=(ProcesadoBE)l.getBlockEntity(B);
            h.assertTrue(a!=null && b!=null,"lost native controllers");
            firstA=furnace(a);
            firstB=pulverizer(b);
            if (!save) {
                System.out.println("M3845-RESTORED furnace,"+firstA);
                System.out.println("M3845-RESTORED pulverizer,"+firstB);
                h.assertTrue(a.inventory.getItem(0).is(Items.RAW_IRON) && b.inventario().getStackInSlot(0).is(Items.COBBLESTONE)
                        && a.progress==CUT,"lost partial input");
                boundary("resume");
            }
            // Restored members are indexed by CelesTech in onLoad, after the chunk is
            // read. Capture readiness now, then require every port on the first live tick.
            if (save) inspect(h,"save",a,b);
            else System.out.println("M3845-LOAD-PORTS "+(l.getCapability(Capabilities.ItemHandler.BLOCK,core(a),Direction.DOWN)!=null)
                    +","+(l.getCapability(Capabilities.ItemHandler.BLOCK,B.above(),Direction.DOWN)!=null));
            previous=l.getGameTime();
        }

        void observe(int tick) {
            boolean entities=l.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(A));
            var status=l.getChunkAt(A).getFullStatus();
            boolean ready=entities && status.isOrAfter(net.minecraft.server.level.FullChunkStatus.BLOCK_TICKING)
                    && l.shouldTickBlocksAt(A);
            if (tick<5 || tick%125==0 || save && a==null && ready)
                System.out.println("M3845-STAGE "+tick+","+l.getGameTime()+","+l.shouldTickBlocksAt(A)+","
                        +l.isPositionEntityTicking(A)+","+entities+","+l.getWorldBorder().isWithinBounds(A)+","+status);
            h.assertTrue(l.getWorldBorder().isWithinBounds(A),"world boundary");
            if (a==null) {
                if (ready) open();
                return;
            }
            h.assertTrue(l.getBlockEntity(A)==a && l.getBlockEntity(B)==b,"machine was replaced");
            h.assertTrue(l.getGameTime()==previous+1,"missing tick");
            previous=l.getGameTime();
            if (!save && complete==CUT && furnace(a).equals(firstA) && pulverizer(b).equals(firstB)) {
                h.assertTrue(tick<40,"restore did not begin ticking");
                System.out.println("M3845-NATIVE-WAIT "+tick+","+ready);
                return;
            }
            h.assertTrue(ready,"lost ticking chunk");
            int t=++complete;
            if (!save && t==CUT+1) inspect(h,"resume",a,b);
            if(t<=400) System.out.println("M3845-NATIVE furnace,"+t+","+furnace(a));
            System.out.println("M3845-NATIVE pulverizer,"+t+","+pulverizer(b));
            if(t<(save?CUT:750)) return;
            if(save) {
                h.assertTrue(a.progress>0 && b.progreso()>0,"no progress before closing");
                boundary("save");
                a.setChanged();
                b.setChanged();
            } else {
                h.assertTrue(a.inventory.getItem(1).is(Items.IRON_INGOT) && a.inventory.getItem(0).isEmpty()
                    && b.inventario().getStackInSlot(0).isEmpty() && b.isFormado(),"lost native output");
                inspect(h,"finished",a,b);
                checkWrench(h,core(a));
            }
            l.setChunkForced(5,5,false);
            System.out.println("M3845-MIGRATION "+(save?"save":"resume")+" OK");
            h.succeed();
        }
    }
}
