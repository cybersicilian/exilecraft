package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ServicePostsGameTest {
    private ServicePostsGameTest() {}

    static void use(ServerPlayer player,BlockPos at,Direction face,ItemStack stack) {
        var level=player.serverLevel();
        var hand=InteractionHand.MAIN_HAND;
        player.setPos(at.relative(face,2).getBottomCenter());
        player.setItemInHand(hand,stack);
        var hit=new BlockHitResult(at.getCenter().relative(face,.5),face,at,false);
        level.getBlockState(at).useItemOn(stack,level,player,hand,hit);
    }

    static FormedPartBlockEntity mount(GameTestHelper h,ServerPlayer actor,BlockPos pos,Direction side,Role role) {
        var item=FacadeItem.stack(role,PanelGrade.STEEL);
        use(actor,pos,side,item);
        h.assertTrue(item.isEmpty(),"unpaid fitting "+role);
        var part=(FormedPartBlockEntity)h.getLevel().getBlockEntity(pos);
        h.assertTrue(part!=null && ServicePosts.is(part) && part.rack().role(side)==role,"wrong attachment "+role);
        return part;
    }


    @GameTest(template="empty",batch="service_fittings")
    public static void nativeOnlyIsNotAnOffer(GameTestHelper h) {
        for (var id:java.util.List.of("create:item_vault","create:fluid_tank","oritech:pump_block",
                "ae2:controller","oritech:black_hole_block","cyberspace:virtual_machine_core")) {
            h.assertTrue(!FrameBenefits.external(id) && NativeFrames.get(id+ServicePosts.SUFFIX+"/0")==null,
                    "native-only assembly has a service offer "+id);
        }
        h.assertTrue(RetrofitPlans.available(Integer.MAX_VALUE).stream().noneMatch(d->
                d.id().getPath().startsWith("oritech/tainted_refinery_block/")),"restricted refinery exposed");
        for (var family:java.util.List.of(StationPanel.CLEAN,StationPanel.GROW,StationPanel.GREENHOUSE,StationPanel.ORBIT,StationPanel.REACTOR,StationPanel.RBMK)) {
            if (family.equals(StationPanel.RBMK) && !ModList.get().isLoaded("hbm")) continue;
            if (family.startsWith("oritech:") && !ModList.get().isLoaded("oritech")) continue;
            var id=ResourceLocation.parse("exile_rails:"+family.replace(':','/')+ServicePosts.SUFFIX);
            var def=RetrofitPlans.definition(id).orElseThrow();
            h.assertTrue(def.act()>0 && RetrofitPlans.available(def.act()-1).stream().noneMatch(d->d.id().equals(id)),
                    "drawing visible too early "+id);
            for (int r=0;r<4;r++) {
                var layout=NativeFrames.get(family+ServicePosts.SUFFIX+"/"+r);
                h.assertTrue(layout!=null && layout.service() && !layout.frames().contains(BlockPos.ZERO),
                        "station consumes the original host "+family);
                var p=layout.drawing().plan();
                h.assertTrue(p.ports().keySet().equals(StationPanel.gardening(family)
                        ?java.util.Set.of("receiver","fluid"):java.util.Set.of("receiver")),
                        "unexpected shared storage interface "+family);
            }
        }
        h.succeed();
    }
}
