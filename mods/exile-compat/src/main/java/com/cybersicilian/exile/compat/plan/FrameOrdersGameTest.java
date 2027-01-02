package com.cybersicilian.exile.compat.plan;

import com.cybersicilian.exile.compat.ExileCompat;
import com.cybersicilian.exile_core.multiblock.ConstructionPlans;
import com.cybersicilian.exile_core.multiblock.FrameGuide;
import com.cybersicilian.exile_core.multiblock.MultiblockDefinition;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FrameDrawings;
import com.cybersicilian.exile_core.multiblock.form.RetrofitPlans;
import com.projectreddog.minetorio.blueprint.Blueprint;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Use real MineTorio placement order. A strong cell cannot silently migrate to a working part. */
@PrefixGameTestTemplate(false)
public final class FrameOrdersGameTest {
    private FrameOrdersGameTest() {}

    @GameTest(template="empty",templateNamespace=ExileCompat.MOD_ID,batch="exile_frame_orders")
    public static void mixedStock(GameTestHelper h) {
        int n=0;
        for (var id : MultiblockTable.INSTANCE.ids()) {
            var base=MultiblockTable.INSTANCE.get(id).orElseThrow();
            var frame=FrameDrawings.alternative(base);
            if (frame.isPresent() && check(h,frame.get())) n++;
        }
        for (var rail : RetrofitPlans.available(Integer.MAX_VALUE)) {
            h.assertTrue(PlanBlueprints.blueprint(rail.id(),"Test",block -> 1).isEmpty(),"exported "+rail.id());
            h.assertTrue(check(h,rail),"missing rail blocks "+rail.id());
        }
        h.assertTrue(n>0,"no complete modular blueprints");
        h.succeed();
    }

    private static boolean check(GameTestHelper h,MultiblockDefinition def) {
        var plan=ConstructionPlans.resolve(def,id -> id.endsWith("_machine_frame") ? 1 : 0);
        if (!plan.complete()) return false; // optional dependencies are checked by PlanGameTest
        var guide=FrameGuide.of(def,plan);
        var layout=PlanBlueprints.layout(guide);
        h.assertTrue(layout.cells().size()==plan.cells().size(),"dropped a cell in "+def.id());
        var map=new HashMap<BlockPos,String>();
        for (var c:layout.cells()) map.put(new BlockPos(c.x(),c.y(),c.z()),c.block());
        for (var c:plan.cells())
            h.assertTrue(c.block().equals(map.remove(new BlockPos(c.x(),c.y(),c.z()))),"material mismatch "+def.id());
        h.assertTrue(map.isEmpty(),"extra cells "+def.id());
        var page=PlanBlueprints.blueprint(plan);
        for (var facing:Direction.Plane.HORIZONTAL) {
            var root=new BlockPos(31,8,43);
            boolean rails=RetrofitPlans.is(def.id());
            var at=rails ? root.subtract(RetrofitPlans.offset(guide,facing)) : root;
            var entries=Blueprint.entries(h.getLevel(),page,Blueprint.stampCorner(page,at,facing),Blueprint.rotation(page,facing));
            h.assertTrue(entries.size()==plan.cells().size(),"incomplete order "+def.id());
            int anchors=0;
            for (int i=0;i<entries.size();i++) {
                var cell=plan.cells().get(i);
                var placed=entries.get(i);
                var expected=guide.position(at,facing,cell.x(),cell.y(),cell.z());
                h.assertTrue(expected.equals(placed.offset()),"rotation "+def.id()+" "+facing);
                var block=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(placed.state().getBlock());
                h.assertTrue(block.toString().equals(cell.block()),"robot substitution "+def.id());
                if (rails && expected.equals(root)) {
                    h.assertTrue(cell.key()==RetrofitPlans.ANCHOR,"moved host "+def.id());
                    anchors++;
                }
            }
            h.assertTrue(anchors==(rails ? 1 : 0),"invalid controller count "+def.id());
        }
        return true;
    }
}
