package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.multiblock.service.BatchFuel;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Actual block entities, live recognition, component destruction and paid fire. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FortGameTest {
    private static final BlockPos SITE=new BlockPos(6,3,0);
    private static final GameProfile BUILDER=new GameProfile(
            UUID.fromString("da681500-7714-40be-826f-000000000001"),"defense_test");

    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="fortification_fire")
    public static void graveBellChargesOneBatch(GameTestHelper h) {
        var plan=FortPlan.get(ResourceLocation.parse("exile_core:fortifications/grave_bell"));
        var fuel=plan.fuel();
        var credit=new BatchFuel.Reserve();
        var stock=new ItemStackHandler(3);
        var token=new ItemStack(RoleMaterials.CONGEALED_BLOOD.get());
        token.set(DataComponents.CUSTOM_NAME,Component.literal("Keepsake"));
        stock.setStackInSlot(0,token);
        stock.setStackInSlot(1,new ItemStack(RoleMaterials.CONGEALED_BLOOD.get(),2));
        stock.setStackInSlot(2,new ItemStack(Items.ROTTEN_FLESH));
        for (int n=0;n<fuel.uses();n++) h.assertTrue(credit.pay(fuel,stock),"batch ran short");
        h.assertTrue(stock.getStackInSlot(0)==token && stock.getStackInSlot(1).getCount()==1
                && stock.getStackInSlot(2).getCount()==1 && credit.left()==0,"spent more than one batch");
        stock.setStackInSlot(1,ItemStack.EMPTY);
        h.assertTrue(credit.pay(fuel,stock) && stock.getStackInSlot(2).isEmpty(),"single fallback");
        h.assertFalse(credit.pay(fuel,stock),"spent the keepsake");
        h.succeed();
    }

    @GameTest(template="empty",batch="fortification_fire",timeoutTicks=400)
    public static void rotatedNest(GameTestHelper h) {
        Arena.whenLoaded(h,SITE.offset(-2,-2,-2),SITE.offset(8,2,2),() -> {
            Arena.clear(h,SITE,31);
            var level=h.getLevel();
            var at=h.absolutePos(SITE);
            var plan=FortPlan.get(ResourceLocation.parse("exile_core:fortifications/archers_nest"));
            h.assertTrue(plan!=null,"Nest missing from the loaded fortification plans");
            var pattern=plan.definition().pattern();
            int turn=3;
            for (var c:pattern.cells(turn)) {
                var id=ResourceLocation.parse(pattern.keys().get(c.key()).getFirst().value());
                level.setBlock(at.offset(c.dx(),c.dy(),c.dz()),BuiltInRegistries.BLOCK.get(id).defaultBlockState(),Block.UPDATE_CLIENTS);
            }
            level.setBlockAndUpdate(at,DefenseRegistry.ARROW_TURRET.get().defaultBlockState());
            var turret=(TurretBlockEntity)level.getBlockEntity(at);
            var site=turret.fort();
            var player=FakePlayerFactory.get(level,BUILDER);
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            h.assertTrue(site.inspect(turret,level,player) && site.online(),"Did not commission the nest");
            h.assertTrue(site.display().turn()==turn,"Wrong rotation");
            var optic=at.offset(site.point('O'));
            var drive=at.offset(site.point('!'));
            level.removeBlock(optic,false);
            site.inspect(turret,level,player);
            h.assertTrue(site.online() && site.radius()<plan.range(),"Broken sight should reduce range");
            level.setBlockAndUpdate(optic,Blocks.TINTED_GLASS.defaultBlockState());
            var driveState=level.getBlockState(drive);
            level.removeBlock(drive,false);
            site.inspect(turret,level,player);
            h.assertTrue(!site.online(),"A broken drive fired");
            level.setBlockAndUpdate(drive,driveState);
            site.inspect(turret,level,player);
            h.assertTrue(site.online() && site.radius()>plan.range(),"Replacement lens or drive did not work");
            level.setBlockAndUpdate(at.below(),Blocks.STONE.defaultBlockState());
            site.inspect(turret,level,player);
            h.assertTrue(!site.online(),"Wrong magazine stayed online");
            level.setBlockAndUpdate(at.below(),StorageRegistry.BARRELS.get("spruce").get().defaultBlockState());
            site.inspect(turret,level,player);
            h.assertTrue(site.online(),"A spruce barrel could not replace oak");
            var store=level.getCapability(Capabilities.ItemHandler.BLOCK,at.below(),Direction.UP);
            h.assertTrue(store!=null && store.insertItem(0,new ItemStack(Items.ARROW,16),false).isEmpty(),
                    "Magazine refused arrows");
            var support=h.absolutePos(SITE.east(6)).below();
            var oldFloor=level.getBlockState(support);
            level.setBlockAndUpdate(support,Blocks.STONE.defaultBlockState());
            var spider=h.spawn(EntityType.SPIDER,SITE.east(6));
            spider.setNoAi(true);
            h.succeedWhen(() -> {
                h.assertTrue(store.getStackInSlot(0).getCount()<16,"No ammunition spent");
                h.assertTrue(spider.getHealth()<spider.getMaxHealth(),"No hit");
                store.extractItem(0,16,false);
                level.removeBlock(at,false);
                for (var cell:pattern.cells(turn)) level.removeBlock(at.offset(cell.dx(),cell.dy(),cell.dz()),false);
                level.setBlockAndUpdate(support,oldFloor);
                spider.discard();
            });
        });
    }
}
