package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.ExperienceLanterns;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import com.cybersicilian.exile_core.wiring.Wiring;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.*;
import static com.cybersicilian.exile_core.compat.resonance.ResonanceTestKit.*;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RunePowerGameTest {
    private RunePowerGameTest(){}

    /** Exercise the actual section write, including silent updates, independently of the sentry. */
    @GameTest(template="empty",batch="rune_inputs")
    public static void ninthCropInvalidatesOnlyItsEnrolledPlot(GameTestHelper h){
        if(absent(h))return;
        var world=h.getLevel();
        var center=h.absolutePos(new BlockPos(2,2,2));
        var last=center.offset(1,0,1);
        var site=new RuneSites.Site(RuneSites.Type.PLOT,center,"minecraft:carrots","",null);
        var crop=(net.minecraft.world.level.block.CropBlock)Blocks.CARROTS;
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var at=center.offset(x,0,z);
            world.setBlock(at.below(),Blocks.FARMLAND.defaultBlockState(),2);
            world.setBlock(at,crop.getStateForAge(at.equals(last)?6:7),2);
        }
        var index=CropSignals.index(world);
        var survey=new com.cybersicilian.exile.rules.spellcraft.RuneRipeness(1,0);
        long chunk=new net.minecraft.world.level.ChunkPos(last).toLong();
        index.watch(chunk,last.asLong(),survey,0);
        try{
            survey.reconcile(i->RunePlots.stage(world,site));
            h.assertTrue(!survey.pending(),"eight ripe");
            world.setBlock(last,crop.getStateForAge(7),2);
            h.assertTrue(survey.needsCheck(),"native silent age change never arrived");
            survey.reconcile(i->RunePlots.stage(world,site));
            h.assertTrue(survey.pending(),"ninth ripe");
            world.setBlock(last,crop.getStateForAge(1),2);
            h.assertTrue(!survey.pending(),"old edge reused after replant");
            survey.reconcile(i->RunePlots.stage(world,site));
            world.setBlock(last,((net.minecraft.world.level.block.CropBlock)Blocks.POTATOES).getStateForAge(7),2);
            survey.reconcile(i->RunePlots.stage(world,site));
            h.assertTrue(!survey.pending(),"wrong crop");
        }finally{index.unwatch(chunk,last.asLong(),survey,0);}
        h.succeed();
    }
    private static final BlockPos FIRST=new BlockPos(1,2,2);
    private static final UUID OWNER=new UUID(123,987);
    private static boolean absent(GameTestHelper h){
        if(ModList.get().isLoaded("ars_nouveau") && ModList.get().isLoaded(LiquidResonance.MOD))return false;
        h.succeed();
        return true;
    }
    private static RuneEntity counter(GameTestHelper h,BlockPos pos,boolean inlet,UUID owner){
        h.setBlock(pos.below(),Blocks.STONE);
        h.setBlock(pos,Runes.RUNE.get().defaultBlockState().setValue(RuneBlock.CONDUIT,inlet));
        var rune=(RuneEntity)h.getBlockEntity(pos);
        var tag=new CompoundTag();
        tag.putUUID("Owner",owner);
        tag.putString("Face","north");
        tag.put("Spell",new ItemStack(Wiring.TIMER_1S_ITEM.get()).save(h.getLevel().registryAccess()));
        rune.loadAdditional(tag,h.getLevel().registryAccess());
        return rune;
    }
    private static CompoundTag saved(RuneEntity rune){
        return rune.saveWithoutMetadata(rune.getLevel().registryAccess());
    }
    private static int power(RuneEntity rune){return saved(rune).getInt("Energy");}

    @GameTest(template="empty",batch="rune_inputs")
    public static void sourceConduitIsAnInletOnlyForItsOwnCircle(GameTestHelper h) {
        if(absent(h))return;
        RuneEntity entry=counter(h,FIRST,true,OWNER);
        RuneEntity neighbor=counter(h,FIRST.east(),false,OWNER);
        RuneEntity foreign=counter(h,FIRST.south(),false,new UUID(456,654));
        RuneEntity behind=counter(h,FIRST.south(2),false,OWNER);
        for(Direction d:Direction.values()){
            var face=h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,h.absolutePos(FIRST),d);
            h.assertTrue(face!=null,"inlet on "+d);
            expect(4,face.fill(LiquidResonance.stack(100),SIMULATE),"full demand");
            expect(0,face.fill(new FluidStack(Fluids.WATER,1000),EXECUTE),"water refused");
        }
        expect(0,power(entry)+power(neighbor),"simulation");
        var face=faceOrFail(h,FIRST,"Conduit");
        expect(3,face.fill(LiquidResonance.stack(3),EXECUTE),"partial feed");
        expect(2,power(entry),"nearest first");
        expect(1,power(neighbor),"one to neighbor");
        expect(1,face.fill(LiquidResonance.stack(100),EXECUTE),"one missing");
        expect(0,face.fill(LiquidResonance.stack(100),EXECUTE),"no duplicate");
        expect(0,face.drain(1000,EXECUTE).getAmount(),"no siphoning");
        expect(4,power(entry)+power(neighbor),"total after repeated requests");
        expect(0,power(foreign)+power(behind),"foreign boundary");
        h.succeed();
    }

    @GameTest(template="empty",batch="rune_inputs",timeoutTicks=80)
    public static void harvestedResonanceReachesTheCircleThroughAJar(GameTestHelper h) {
        if(absent(h))return;
        var lantern=FIRST.south(2);
        h.setBlock(lantern,BuiltInRegistries.BLOCK.get(ExperienceLanterns.LANTERN));
        h.setBlock(VESSEL,BuiltInRegistries.BLOCK.get(ResourceLocation.parse("ars_nouveau:source_jar")));
        var first=counter(h,FIRST,true,OWNER);
        var second=counter(h,FIRST.east(),false,OWNER);
        h.runAfterDelay(3,()->{
            expect(12,ExperienceLanterns.harvest(h.getLevel(),h.absolutePos(lantern).getCenter(),12),"harvested");
            var source=h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,h.absolutePos(lantern),null);
            h.assertTrue(source!=null,"lantern tank");
            var jar=faceOrFail(h,VESSEL,"Source Jar");
            expect(12,FluidUtil.tryFluidTransfer(jar,source,12,true).getAmount(),"lantern to jar");
            expect(0,source.getFluidInTank(0).getAmount(),"single debit");
            h.runAfterDelay(24,()->{
                expect(8,jar.getFluidInTank(0).getAmount(),"shared reserve");
                expect(4,power(first)+power(second),"four in circle");
                h.succeed();
            });
        });
    }

    @GameTest(template="empty",batch="rune_inputs",timeoutTicks=260)
    public static void obstructionFreezesReserveAndDropsSignals(GameTestHelper h) {
        if(absent(h))return;
        var at=FIRST;
        var rune=counter(h,at,true,OWNER);
        var port=faceOrFail(h,at,"Rune");
        h.setBlock(at.below(),Blocks.STONE_SLAB);
        expect(0,port.fill(LiquidResonance.stack(12),EXECUTE),"partial support");
        h.setBlock(at.below(),Blocks.POLISHED_BLACKSTONE);
        expect(1,port.fill(LiquidResonance.stack(1),EXECUTE),"initial charge");
        h.setBlock(at.above(),Blocks.WHITE_CARPET);
        expect(0,port.fill(LiquidResonance.stack(1),SIMULATE),"non-solid obstruction");
        h.setBlock(at.above(),Blocks.GLASS);
        h.setBlock(at.east(),Blocks.REDSTONE_BLOCK);
        h.runAfterDelay(210,()->{
            var tag=saved(rune);
            expect(1,power(rune),"no upkeep while covered");
            expect(0,tag.getInt("Count"),"covered Rune fired");
            h.assertTrue(!rune.live() && !rune.getBlockState().getValue(RuneBlock.ACTIVE),"false flare");
            h.setBlock(at.above(),Blocks.AIR);
        });
        h.runAfterDelay(214,()->{
            expect(0,saved(rune).getInt("Count"),"released a stale signal");
            h.setBlock(at.east(),Blocks.AIR);
        });
        h.runAfterDelay(217,()->h.setBlock(at.east(),Blocks.REDSTONE_BLOCK));
        h.runAfterDelay(220,()->{
            expect(1,saved(rune).getInt("Count"),"new edge did not fire");
            h.assertTrue(rune.getBlockState().getValue(RuneBlock.ACTIVE),"no execution flare");
        });
        h.runAfterDelay(230,()->{
            h.assertTrue(!rune.getBlockState().getValue(RuneBlock.ACTIVE),"flare did not end");
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="rune_inputs")
    public static void cropAtTheOuterStrokeBlocksBothEnds(GameTestHelper h){
        if(absent(h))return;
        var middle=new BlockPos(2,2,2);
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)h.setBlock(middle.offset(x,0,z),Blocks.STONE);
        var left=counter(h,middle.west(),false,OWNER);
        var right=counter(h,middle.east(),false,OWNER);
        var fork=counter(h,middle,true,OWNER);
        fork.parchment=new ItemStack(net.minecraft.world.item.Items.PRISMARINE_SHARD);
        var edge=middle.north(2);
        var port=faceOrFail(h,middle,"Fork");
        expect(6,port.fill(LiquidResonance.stack(10),SIMULATE),"clear disk");
        h.setBlock(edge,Blocks.FARMLAND);
        h.setBlock(edge.above(),Blocks.WHEAT);
        expect(0,port.fill(LiquidResonance.stack(10),EXECUTE),"edge crop charged a Rune");
        h.assertTrue(!left.clearSite() && !right.clearSite(),"a branch bypassed the blocked disk");
        h.setBlock(edge.above(),Blocks.AIR);
        expect(0,port.fill(LiquidResonance.stack(10),SIMULATE),"farmland is short of full height");
        h.setBlock(edge,Blocks.POLISHED_BLACKSTONE);
        expect(6,port.fill(LiquidResonance.stack(10),EXECUTE),"repair did not re-arm");
        h.succeed();
    }

    @GameTest(template="empty",batch="rune_inputs")
    public static void materialsAreReadFromRealSurfacesRatherThanItems(GameTestHelper h){
        if(absent(h))return;
        var center=new BlockPos(2,2,2);
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)h.setBlock(center.offset(x,0,z),Blocks.POLISHED_BLACKSTONE);
        var west=counter(h,center.west(),false,OWNER);
        var east=counter(h,center.east(),false,OWNER);
        var fork=counter(h,center,true,OWNER);
        fork.parchment=new ItemStack(net.minecraft.world.item.Items.PRISMARINE_SHARD);
        h.setBlock(center.west().below(),Blocks.POLISHED_BLACKSTONE);
        h.setBlock(center.east().below(),Blocks.POLISHED_BLACKSTONE);
        h.assertTrue(fork.clearSite() && west.clearSite() && east.clearSite(),"construction");
        expect(80,fork.floor().upkeep(),"full blackstone");
        h.setBlock(center.below(),Blocks.COPPER_BLOCK);
        h.setBlock(center.west().below(),Blocks.WAXED_OXIDIZED_COPPER);
        h.assertTrue(fork.clearSite(),"new floor");
        expect(6,fork.floor().delay(Direction.WEST.get2DDataValue()),"touching copper grants no path bonus");
        expect(6,fork.floor().delay(Direction.EAST.get2DDataValue()),"plain east link");
        h.setBlock(center.west().below(),Blocks.STONE);
        h.setBlock(center.below(),Blocks.GOLD_BLOCK);
        h.assertTrue(fork.clearSite(),"refit");
        expect(8,fork.floor().delay(1),"no previous copper retained");
        expect(41,fork.floor().charge(45,false),"live gold discount");
        h.setBlock(center.below(),Blocks.AIR);
        h.assertTrue(!fork.clearSite() && !east.clearSite(),"gap deactivates both sides");
        expect(45,fork.floor().charge(45,false),"invalid site grants no benefit");
        h.succeed();
    }

    @GameTest(template="empty",batch="rune_inputs")
    public static void pathUsesTheRelayBelowTheInk(GameTestHelper h){
        if(absent(h))return;
        var center=new BlockPos(2,2,2);
        var near=counter(h,center.south(),false,OWNER);
        var wire=counter(h,center,false,OWNER);
        var far=counter(h,center.north(),false,OWNER);
        wire.parchment=new ItemStack(net.minecraft.world.item.Items.GOLD_NUGGET);
        h.setBlock(center.south().below(),Blocks.GOLD_BLOCK);
        h.setBlock(center.north().below(),Blocks.LAPIS_BLOCK);
        h.setBlock(center.below(),Blocks.COPPER_BLOCK);
        h.setBlock(center.below(2),Blocks.EMERALD_BLOCK);
        h.assertTrue(near.clearSite() && far.clearSite(),"separate substrates");
        expect(7,near.floor().delay(2),"copper conducts between gold and lapis");
        expect(41,near.floor().charge(45,false),"local gold");
        expect(5,(int)far.floor().range(4),"local lapis");
        h.assertTrue(RuneGround.material(h.getLevel(),h.absolutePos(center),true)
                ==com.cybersicilian.exile.rules.spellcraft.RuneMaterials.Base.EMERALD,"separate crossing layer");
        h.setBlock(center.south().below(),Blocks.COPPER_BLOCK);
        h.setBlock(center.north().below(),Blocks.COPPER_BLOCK);
        h.setBlock(center.below(),Blocks.STONE);
        h.assertTrue(near.clearSite(),"changed support");
        expect(6,near.floor().delay(2),"stone path gives no link bonus");
        h.setBlock(center.above(),Blocks.GLASS);
        h.assertTrue(!near.clearSite() && !far.clearSite(),"obstruction on the path");
        h.succeed();
    }

    @GameTest(template="empty",batch="rune_inputs")
    public static void firstLinkSurvivesRefillBeforeTheReceivingTick(GameTestHelper h){
        if(absent(h))return;
        var source=counter(h,FIRST.south(),true,OWNER);
        var sink=counter(h,FIRST,false,OWNER);
        var port=faceOrFail(h,FIRST.south(),"Conduit");
        h.runAfterDelay(3,()->{
            h.assertTrue(saved(sink).getBoolean("Asleep"),"the receiver began without supply");
            source.circuit.launched(h.getLevel(),java.util.Set.of());
            expect(4,port.fill(LiquidResonance.stack(4),EXECUTE),"fund both sockets");
            h.assertTrue(sink.live() && saved(sink).getBoolean("Asleep"),"charged before first receiving tick");
            source.circuit.launched(h.getLevel(),java.util.Set.of());
        });
        h.runAfterDelay(15,()->{
            expect(1,saved(sink).getInt("Count"),"only the first powered link arrived");
            source.circuit.launched(h.getLevel(),java.util.Set.of());
        });
        h.runAfterDelay(26,()->{
            expect(2,saved(sink).getInt("Count"),"already awake");
            source.circuit.launched(h.getLevel(),java.util.Set.of());
            h.setBlock(FIRST.above(),Blocks.STONE);
        });
        h.runAfterDelay(30,()->h.setBlock(FIRST.above(),Blocks.AIR));
        h.runAfterDelay(38,()->{
            expect(2,saved(sink).getInt("Count"),"stale interrupted signal discarded");
            source.circuit.launched(h.getLevel(),java.util.Set.of());
        });
        h.runAfterDelay(50,()->{
            expect(3,saved(sink).getInt("Count"),"fresh delivery after recovering");
            h.succeed();
        });
    }

    @GameTest(template="empty",batch="rune_inputs",timeoutTicks=510)
    public static void unpoweredCounterDropsEdgesAndRecoversAfterReload(GameTestHelper h) {
        if(absent(h))return;
        var rune=counter(h,FIRST,true,OWNER);
        var power=FIRST.east();
        var port=faceOrFail(h,FIRST,"Source Conduit");
        expect(2,port.fill(LiquidResonance.stack(2),EXECUTE),"charged");
        h.runAfterDelay(210,()->{
            expect(1,power(rune),"charged one idle unit");
            rune.loadAdditional(saved(rune),h.getLevel().registryAccess());
        });
        h.runAfterDelay(410,()->{
            expect(0,power(rune),"exhausted");
            h.assertTrue(!rune.live(),"dormant");
            h.setBlock(power,Blocks.REDSTONE_BLOCK);
        });
        h.runAfterDelay(415,()->{
            var tag=saved(rune);
            expect(0,tag.getInt("Count"),"no free signal");
            rune.loadAdditional(tag,h.getLevel().registryAccess());
            h.assertTrue(rune.circuit.mark()==Mark.COUNT && OWNER.equals(rune.owner),"retained");
            expect(2,port.fill(LiquidResonance.stack(2),EXECUTE),"reconnected");
        });
        h.runAfterDelay(420,()->{
            expect(0,saved(rune).getInt("Count"),"no replay");
            h.setBlock(power,Blocks.AIR);
        });
        h.runAfterDelay(425,()->h.setBlock(power,Blocks.REDSTONE_BLOCK));
        h.runAfterDelay(430,()->{
            expect(1,saved(rune).getInt("Count"),"new edge");
            h.succeed();
        });
    }
}
