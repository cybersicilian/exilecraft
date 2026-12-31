package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.api.ExileServices;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllDataComponents;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

@GameTestHolder("exile_qa")
@PrefixGameTestTemplate(false)
public final class PortableTest {
    @GameTest(template="empty",batch="y_portable")
    public static void portable(GameTestHelper h) {
        var f=FormGameTest.build(h,ResourceLocation.parse("exile_core:lumber_factory"),FormGameTest.hammer());
        var c=f.controller();
        var level=h.getLevel();
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:steel_machine_frame"));
        for (int x:new int[]{-2,-1,1,2}) h.setBlock(c.offset(x,0,1),frame);
        if (h.getBlockState(c).isAir()) h.setBlock(c,Blocks.STONECUTTER);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"form filtered mill");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var side=Direction.SOUTH;
        var at=h.absolutePos(c.offset(1,0,1));
        var part=(FormedPartBlockEntity)level.getBlockEntity(at);
        h.assertTrue(FrameSocket.mount(m,at,side,FacadeItem.stack(Role.INPUT,PanelGrade.BRASS)),"input plate");
        var item=new ItemStack(Items.STRIPPED_OAK_LOG);
        var port=level.getCapability(Capabilities.ItemHandler.BLOCK,at,side);
        var filter=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:filter")));
        h.assertTrue(!ExileServices.itemSelectors().compile(level,filter).isPresent(),"empty sample became a rule");
        filter.set(AllDataComponents.FILTER_ITEMS,ItemContainerContents.fromItems(List.of(item.copy())));
        filter.set(AllDataComponents.FILTER_ITEMS_RESPECT_NBT,true);
        var special=item.copy();
        special.set(DataComponents.CUSTOM_NAME,Component.literal("Reserved log"));
        var player=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Sorter"));
        player.getInventory().clearContent();
        player.getAbilities().mayBuild=true;
        player.getAbilities().instabuild=false;
        player.setPos(Vec3.atCenterOf(at.south(2)));
        player.setItemInHand(InteractionHand.MAIN_HAND,filter);
        var hit=new BlockHitResult(Vec3.atCenterOf(at).relative(side,.5),side,at,false);
        Runnable teach=()->level.getBlockState(at).useItemOn(filter,level,player,InteractionHand.MAIN_HAND,hit);
        h.assertTrue(ExileServices.itemSelectors().compile(level,filter).isPresent(),"no programmed filter bridge");
        teach.run();
        h.assertTrue(filter.getCount()==1 && part.rack().rates(side).policy().usesSample()
                && port.getSlots()==0,"teaching failed or old grip survived");
        filter.set(AllDataComponents.FILTER_ITEMS_RESPECT_NBT,false);
        var real=level.getCapability(Capabilities.ItemHandler.BLOCK,at,side);
        h.assertTrue(real.insertItem(0,special,false).getCount()==1 && real.insertItem(0,item,true).isEmpty(),
                "predicate aliased the held filter or ignored components");
        var data=new CompoundTag();
        part.rack().write(data,level.registryAccess(),false);
        var reload=FaceRack.read(part,data,level.registryAccess()).rates(side);
        h.assertTrue(reload.permits(item) && !reload.permits(special),"saved sample lost specificity");
        player.setShiftKeyDown(true);
        teach.run();
        h.assertTrue(real.getSlots()==0 && !part.rack().rates(side).permits(item)
                && !part.rack().rates(side).permits(special) && filter.getCount()==1,"deny sample");
        data=new CompoundTag();
        part.rack().write(data,level.registryAccess(),false);
        data.getCompound("hatch_settings").getCompound("south").remove("sample");
        h.assertTrue(!FaceRack.read(part,data,level.registryAccess()).rates(side).policy().enabled(),
                "missing deny sample failed open");
        h.assertTrue(part.rack().configure(side,HatchPolicy.OPEN) && part.rack().rates(side).sample().isEmpty()
                && level.getCapability(Capabilities.ItemHandler.BLOCK,at,side).insertItem(0,item,false).isEmpty(),"clear filter");
        System.out.println("M3845-PORTABLE OK");
        FormGameTest.clear(h,f);
        h.succeed();
    }
}
