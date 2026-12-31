package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.gametest.Arena;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Dedicated batch only. The test assembles each real definition in an otherwise
 * empty, loaded volume. Reuse the space only after checking restoration. */
@GameTestHolder("exile_atlas")
@PrefixGameTestTemplate(false)
public final class AtlasTest {
    @GameTest(template="empty",batch="atlas",timeoutTicks=1200)
    public static void shapes(GameTestHelper h) {
        var at=new BlockPos(1,53,1);
        var level=h.getLevel();
        var base=h.absolutePos(at);
        var actor=h.makeMockPlayer(GameType.SURVIVAL);
        var rig=new AtlasFixture(level);
        var designs=AtlasFixture.designs();
        var problems=new ArrayList<String>();
        System.out.println("M3845-ATLAS-DESIGNS "+designs.size());
        Arena.whenLoaded(h,at.offset(-3,-2,-3),at.offset(51,42,50),new Runnable(){
            int index=0, ok=0;
            @Override public void run() {
                if (index==designs.size()*3) {
                    System.out.println("M3845-ATLAS-TOTAL "+ok+" errors="+problems.size());
                    h.assertTrue(designs.size()==90 && problems.isEmpty(),"Incomplete registry or failed designs "+problems.stream().limit(4).toList());
                    h.succeed();
                    return;
                }
                var id=designs.get(index/3);
                int variant=index++%3;
                String key=id+" "+variant;
                try {
                    rig.prepare(id,variant,base);
                    rig.form(actor);
                    rig.verify();
                    var master=rig.machine();
                    int faces=rig.fittings();
                    if (Boolean.getBoolean("exile.qa.paid")) AtlasStroke.check(h,master,variant);
                    if (variant>0) {
                        AtlasConnections.verify(master,variant,0);
                        var observation=new AtlasTransfer(master);
                        rig.remove();
                        observation.checkClearance();
                        rig.mount(2-variant);
                        rig.verify();
                        AtlasConnections.verify(master,variant,1);
                        observation.finish(variant);
                        rig.remove();
                    }
                    String detail=master.rotation()+" "+master.frameOffsets().size()+" "+faces+" "+master.model();
                    rig.clear(true);
                    System.out.println("M3845-ATLAS-OK "+key+" "+detail);
                    ok++;
                } catch (RuntimeException e) {
                    String reason=key+" "+e;
                    problems.add(reason);
                    System.out.println("M3845-ATLAS-FAIL "+reason);
                    if (problems.size()==1) e.printStackTrace();
                    rig.clear(false);
                }
                h.runAfterDelay(1,this);
            }
        });
    }
}
