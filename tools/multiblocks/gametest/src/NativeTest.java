package com.cybersicilian.exile_core.multiblock.form;

import com.crist.celestech.procesado.ProcesadoBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import rearth.oritech.block.entity.processing.PoweredFurnaceBlockEntity;
import rearth.oritech.init.BlockContent;
import rearth.oritech.util.Geometry;

@GameTestHolder("exile_qa")
@PrefixGameTestTemplate(false)
public final class NativeTest {
    private static final BlockPos AT=new BlockPos(4,3,4);
    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(name)).orElseThrow(()->new IllegalArgumentException(name));
    }
    private static void sides(GameTestHelper h,String name,BlockPos pos) {
        var level=h.getLevel();
        StringBuilder faces=new StringBuilder();
        for (var side:Direction.values()) {
            var power=level.getCapability(Capabilities.EnergyStorage.BLOCK,pos,side);
            var handler=level.getCapability(Capabilities.ItemHandler.BLOCK,pos,side);
            faces.append(" ").append(side.getName()).append("/").append(power==null?"-":power.canReceive()?"E":"e")
                .append(handler==null?"-":handler.getSlots());
        }
        System.out.println("M3845-SIDES "+name+faces);
    }

    @GameTest(template="empty",batch="h_native",timeoutTicks=650)
    public static void furnace(GameTestHelper h) {
        var pos=AT;
        var level=h.getLevel();
        var abs=h.absolutePos(pos);
        var regs=level.registryAccess();
        var superconductor=BuiltInRegistries.ITEM.get(ResourceLocation.parse("oritech:superconductor"));
        boolean upstream=net.neoforged.fml.ModList.get().getModContainerById("oritech").orElseThrow()
            .getModInfo().getVersion().toString().equals("1.2.14");
        h.assertTrue(superconductor!=Items.AIR && (superconductor instanceof BlockItem)==upstream,"wrong superconductor item type");
        h.setBlock(pos,BlockContent.POWERED_FURNACE_BLOCK);
        var be=(PoweredFurnaceBlockEntity)h.getBlockEntity(pos);
        var core=pos.offset(Geometry.rotatePosition(be.getCorePositions().getFirst(),be.getFacingForMultiblock()));
        var addon=pos.offset(Geometry.rotatePosition(be.getAddonSlots().getFirst(),be.getFacingForAddon()));
        h.assertTrue(!be.initMultiblock(h.getBlockState(pos)),"formed without the required native core");
        h.setBlock(core,BlockContent.MACHINE_CORE_2);
        h.setBlock(addon,BlockContent.MACHINE_SPEED_ADDON);
        h.assertTrue(be.initMultiblock(h.getBlockState(pos)),"native formation");
        be.initAddons();
        h.assertTrue(be.getCoreQuality()==2 && be.getConnectedAddons().contains(h.absolutePos(addon)),"quality or addon");
        sides(h,"oritech",abs);
        sides(h,"oritech_core",h.absolutePos(core));
        var inv=be.inventory;
        var charge=be.getEnergyStorage();
        var fixture=Boolean.getBoolean("exile.qa.original")?null:new NativeJobFixture(h,abs,0);
        Runnable start=()->{
            long before=charge.getAmount();
            int duration=be.getRecipeDuration();
            System.out.println("M3845-NATIVE-CONFIG furnace,"+before+","+duration+","+be.getDisplayedEnergyUsage()+","+be.getSpeedMultiplier());
            h.assertTrue(duration>0 && before>0,"no recipe or charge");
            for (int at=1;at<=400;at++) {
                int t=at;
                h.runAfterDelay(t,()->{
                    var input=inv.getItem(0);
                    var output=inv.getItem(1);
                    long fe=charge.getAmount();
                    System.out.println("M3845-NATIVE furnace,"+t+","+fe+","+input.getCount()+","+output.getCount()+","+be.progress);
                    h.assertTrue(input.getCount()+output.getCount()==1 && fe<=before && fe>=0,"furnace balance");
                    if (fixture!=null) NativeSightTest.stock(h,fixture.faces.get(FrameSocket.Role.PANEL),t,"furnace",
                            Items.RAW_IRON,Items.IRON_INGOT,input.getCount(),output.getCount(),be.getProgress());
                    if (t==12) {
                        var saved=be.saveWithoutMetadata(regs);
                        var copy=new PoweredFurnaceBlockEntity(abs,be.getBlockState());
                        copy.setLevel(level);
                        copy.loadWithComponents(saved,regs);
                        h.assertTrue(copy.progress==be.progress && copy.progress>0 && copy.getCoreQuality()==2
                                && copy.getConnectedCores().contains(h.absolutePos(core))
                                && copy.getConnectedAddons().contains(h.absolutePos(addon))
                                && copy.inventory.getItem(0).is(Items.RAW_IRON) && copy.getEnergyStorage().getAmount()==fe,"furnace reload");
                    }
                    if (t==400) {
                        h.assertTrue(output.is(Items.IRON_INGOT) && input.isEmpty() && fe<before,"furnace output "+output);
                        if (fixture!=null) fixture.collect(Items.IRON_INGOT);
                        h.setBlock(pos,Blocks.AIR);
                        h.setBlock(core,Blocks.AIR);
                        h.setBlock(addon,Blocks.AIR);
                        h.succeed();
                    }
                });
            }
        };
        if (fixture!=null) fixture.supply(10000,Items.RAW_IRON,start);
        else {
            inv.setItem(0,new ItemStack(Items.RAW_IRON));
            charge.insertIgnoringLimit(charge.getCapacity(),false);
            start.run();
        }
    }

    @GameTest(template="empty",batch="i_native",timeoutTicks=970)
    public static void pulverizer(GameTestHelper h) {
        var level=h.getLevel();
        var abs=h.absolutePos(AT);
        var regs=level.registryAccess();
        h.setBlock(AT,block("celestech:resonant_pulverizer"));
        var be=(ProcesadoBE)h.getBlockEntity(AT);
        h.assertTrue(!be.isFormado(),"formed with missing side");
        h.setBlock(AT.above(),block("celestech:machine_part"));
        be.comprobarEstructura();
        System.out.println("M3845-CELESTECH formed="+be.isFormado()+" face="+be.frente()+" state="+be.estado()+" port="+be.puertos());
        h.assertTrue(be.isFormado(),"missing native structure");
        sides(h,"celestech",abs);
        sides(h,"celestech_part",abs.above());
        var inv=be.inventario();
        var energy=be.energia();
        var fixture=Boolean.getBoolean("exile.qa.original")?null:new NativeJobFixture(h,abs,1);
        Runnable start=()->{
            long before=energy.getEnergyStored();
            System.out.println("M3845-NATIVE-CONFIG pulverizer,"+before+","+inv.getSlots()+","+be.estado()+","+be.nivel());
            h.assertTrue(before>0 && inv.getStackInSlot(0).is(Items.COBBLESTONE),"no input or charge");
            for (int at=1;at<=750;at++) {
                int t=at;
                h.runAfterDelay(t,()->{
                    int output=0;
                    for (int i=0;i<inv.getSlots();i++) if (inv.getStackInSlot(i).is(Items.SAND)) output+=inv.getStackInSlot(i).getCount();
                    long fe=energy.getEnergyStored();
                    System.out.println("M3845-NATIVE pulverizer,"+t+","+fe+","+inv.getStackInSlot(0).getCount()+","+output+","
                            +be.progreso()+","+be.estado()+","+be.pausa()+","+be.isFormado());
                    if (fixture!=null) NativeSightTest.stock(h,fixture.faces.get(FrameSocket.Role.PANEL),t,"pulverizer",
                            Items.COBBLESTONE,Items.SAND,inv.getStackInSlot(0).getCount(),output,be.progreso());
                    if (t==170) {
                        var saved=be.saveWithoutMetadata(regs);
                        var copy=new ProcesadoBE(abs,be.getBlockState());
                        copy.setLevel(level);
                        copy.loadWithComponents(saved,regs);
                        h.assertTrue(copy.nivel()==be.nivel() && copy.progreso()==be.progreso()
                            && copy.energia().getEnergyStored()==fe && copy.estado()==be.estado(),"processing save failed");
                    }
                    if (t==750) {
                        h.assertTrue(output==1 && inv.getStackInSlot(0).isEmpty() && fe<before && fe>=0,"pulverizer output "+output+" fe "+fe);
                        if (fixture!=null) fixture.collect(Items.SAND);
                        h.setBlock(AT,Blocks.AIR);
                        h.setBlock(AT.above(),Blocks.AIR);
                        h.succeed();
                    }
                });
            }
        };
        if (fixture!=null) fixture.supply(40000,Items.COBBLESTONE,start);
        else {
            for (int n=0;n<100;n++) if (energy.receiveEnergy(20000,false)<=0) break;
            inv.setStackInSlot(0,new ItemStack(Items.COBBLESTONE));
            start.run();
        }
    }
}
