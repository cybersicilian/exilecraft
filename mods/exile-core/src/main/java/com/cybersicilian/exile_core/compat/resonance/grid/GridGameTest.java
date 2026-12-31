package com.cybersicilian.exile_core.compat.resonance.grid;

import com.cybersicilian.exile.rules.spellcraft.ResonanceSources.Kind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.*;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.keep.KeptState;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.*;
import static com.cybersicilian.exile_core.compat.resonance.ResonanceTestKit.*;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;

/** Capability contracts with real block implementations. The separate world trial must earn the altar LP. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class GridGameTest {
    private GridGameTest(){}
    private static final BlockPos HUB=new BlockPos(2,2,2);
    private static boolean absent(GameTestHelper h,String... needs){
        if(ModList.get().isLoaded(LiquidResonance.MOD)
                && java.util.Arrays.stream(needs).allMatch(ModList.get()::isLoaded))return false;
        h.succeed();return true;
    }
    private static GridEntity make(GameTestHelper h,Kind kind){
        h.setBlock(HUB,ResonanceWorks.MACHINES.get(kind).get());
        var block=(GridEntity)h.getBlockEntity(HUB);
        var tag=new CompoundTag();tag.putUUID("Operator",new UUID(3503,51));
        block.loadAdditional(tag,h.getLevel().registryAccess());
        return block;
    }
    private static CompoundTag read(GridEntity be){return be.saveWithoutMetadata(be.getLevel().registryAccess());}
    private static int amount(IFluidHandler handler){
        int n=0;
        for(int i=0;i<handler.getTanks();i++)n+=handler.getFluidInTank(i).getAmount();
        return n;
    }
    private static void place(GameTestHelper h,BlockPos pos,String id){
        h.setBlock(pos,BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElseThrow());
    }

    @GameTest(template="empty",batch="resonance_grid")
    public static void portSimulationReloadAndOneWayDirection(GameTestHelper h){
        if(absent(h))return;
        var grid=make(h,Kind.DISTRIBUTOR);
        var in=faceOrFail(h,HUB,"Top port");
        expect(0,in.fill(new FluidStack(Fluids.WATER,1000),EXECUTE),"water is not Resonance");
        expect(20,in.fill(LiquidResonance.stack(20),SIMULATE),"simulation");
        expect(0,amount(in),"simulation cannot debit");
        expect(120,in.fill(LiquidResonance.stack(140),EXECUTE),"buffer ceiling");
        grid.loadAdditional(read(grid),h.getLevel().registryAccess());
        expect(120,amount(in),"reloaded buffer");
        expect(0,in.drain(10,EXECUTE).getAmount(),"no reverse draw");
        for(var d:new Direction[]{Direction.DOWN,Direction.WEST,Direction.EAST,Direction.SOUTH})
            expectTrue(h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,h.absolutePos(HUB),d)==null,"closed "+d);
        var item=KeptState.kept(grid,h.getLevel().registryAccess());
        expectTrue(item!=null && !item.hasUUID("Operator"),"portable grid cannot carry ownership");
        expect(120,item.getInt("Held1"),"credit travels once");
        h.succeed();
    }

    @GameTest(template="empty",batch="resonance_grid")
    public static void generatorsDrainButNeverAbsorbAndPhialsRequireASoul(GameTestHelper h){
        if(absent(h))return;
        var cell=make(h,Kind.SOUL);
        var held=new ItemStack(ResonanceWorks.PHIAL.get());
        expectTrue(!GridFeed.matches(Kind.SOUL,held),"no empty phials");
        held.set(CraftingRegistry.BOUND_SOUL.get(),BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.ZOMBIE));
        expectTrue(GridFeed.matches(Kind.SOUL,held),"Soul Stitch binding");
        var t=read(cell);t.putInt("Allowance",40);cell.loadAdditional(t,h.getLevel().registryAccess());
        var output=faceOrFail(h,HUB,"Furnace");
        expect(0,output.fill(LiquidResonance.stack(20),EXECUTE),"output only");
        h.runAfterDelay(46,()->{
            expect(8,amount(output),"two production periods");
            expect(8,output.drain(20,SIMULATE).getAmount(),"do not overdraw");
            expect(6,output.drain(6,EXECUTE).getAmount(),"real transfer");
            expect(2,amount(output),"remaining liquid");expect(32,read(cell).getInt("Allowance"),"fuel");
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="resonance_grid",timeoutTicks=450)
    public static void aRealAltarWaitsForThePoolAndALowJar(GameTestHelper h){
        if(absent(h,"neovitae","ars_nouveau","botania"))return;
        var grid=make(h,Kind.DISTRIBUTOR);
        place(h,HUB.north(),"botania:mana_pool");
        place(h,HUB.east(),"neovitae:ara_vitae");
        place(h,HUB.below(),"ars_nouveau:source_jar");
        var pool=faceOrFail(h,HUB.north(),"Pool");
        var jar=faceOrFail(h,HUB.below(),"Jar");
        var altar=faceOrFail(h,HUB.east(),"Altar");
        expectTrue(altar instanceof RelabelledFluidHandler,"altar must expose its existing LP handler");
        expect(500,altar.fill(LiquidResonance.stack(500),EXECUTE),"test fixture LP");
        expect(52,pool.fill(LiquidResonance.stack(52),EXECUTE),"52 R in pool");
        h.runAfterDelay(110,()->{
            expect(52,amount(jar),"renewable first");
            expect(500,amount(altar),"saved altar unchanged while jar healthy");
            expect(52,jar.drain(52,EXECUTE).getAmount(),"use the buffer");
            grid.loadAdditional(read(grid),h.getLevel().registryAccess());
            h.startSequence().thenWaitUntil(()->expect(36,amount(jar),"automatic switch"))
                .thenExecute(()->{
                    expect(464,amount(altar),"exact LP draw");
                    expect(36,read(grid).getLong("Sent5"),"paid by east");
                    expect(1,read(grid).getLong("Switches"),"no intermediate source");
                    expect(88,read(grid).getLong("Out0"),"total credited to jar");
                    expect(36,jar.drain(36,EXECUTE).getAmount(),"use blood power");
                    expect(28,pool.fill(LiquidResonance.stack(28),EXECUTE),"restored test supply");
                }).thenExecuteAfter(25,()->{
                    expect(28,amount(jar),"pool resumed");
                    expect(464,amount(altar),"restored water preempts altar");
                    expect(80,read(grid).getLong("Sent2"),"all North deliveries");
                    expect(2,read(grid).getLong("Switches"),"one cut and one restoration");
                    expect(116,read(grid).getLong("Out0"),"no phantom output");
                }).thenSucceed();
        });
    }
}
