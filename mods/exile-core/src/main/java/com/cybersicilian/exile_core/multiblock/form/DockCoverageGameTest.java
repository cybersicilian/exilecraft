package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DockCoverageGameTest {
    private DockCoverageGameTest() {}
    private record Fit(String id,String tool,Role port) {}
    private static List<Fit> fittings() {
        return List.of(
                new Fit("celestech:cryogenizer","heat_exchanger",Role.RECEIVER),
                new Fit("celestech:gas_centrifuge","heat_exchanger",Role.RECEIVER),
                new Fit("celestech:pem_electrolyzer","heat_exchanger",Role.RECEIVER),
                new Fit("celestech:plasma_arc_furnace","heat_exchanger",Role.RECEIVER),
                new Fit("celestech:dwarf_reactor","heat_exchanger",null),
                new Fit("celestech:launch_platform","pressure_vessel",Role.INPUT),
                new Fit("celestech:forge_core","recovery_assembly",Role.OUTPUT),
                new Fit("celestech:magnetic_rolling_mill","recovery_assembly",Role.OUTPUT),
                new Fit("celestech:stellar_fabricator","recovery_assembly",Role.OUTPUT),
                new Fit("oritech:deep_drill_block","recovery_assembly",Role.OUTPUT));
    }

    @GameTest(template="empty",batch="exile_machine_frame")
    public static void sixAgeServicesKeepTheirOwnPorts(GameTestHelper h) {
        for (var grade:PanelGrade.values()) {
            for (var fit:fittings()) {
                int bank=DockInterlock.bank(fit.id());
                for (var id:List.of("heat_exchanger","pressure_vessel","recovery_assembly")) {
                    var tool=(FrameTool)FrameTool.stack(id,grade).getItem();
                    h.assertTrue(tool.grade()==grade && DockInterlock.accepts(fit.id(),tool)==fit.tool().equals(id),
                            fit.id()+" "+grade+" "+id);
                    if (!fit.tool().equals(id)) continue;
                    h.assertTrue(tool.spec.matches(ResourceLocation.parse(fit.id())),"Host whitelist "+fit.id());
                    for (int priority=0;priority<3;priority++)
                        h.assertTrue(tool.bank(priority)==(bank==DockInterlock.MONITOR?DockInterlock.COOLING:bank),
                                "Tool indexed outside its service bank "+fit.id());
                    h.assertTrue(!DockInterlock.accepts("oritech:tainted_refinery_block",tool),"Gated host");
                }
                for (var role:Role.values())
                    h.assertTrue(DockInterlock.canArm(bank,role)==(role==fit.port()),"Wrong port "+fit.id()+" "+role);
            }
            var regulator=(FrameTool)FrameTool.stack("efficiency_regulator",grade).getItem();
            for (String id:List.of(StationPanel.ORBIT,StationPanel.REACTOR)) {
                h.assertTrue(StationTools.accepts(id,regulator) && regulator.bank(0)==StationTools.REGULATOR,
                        "Regulator cannot reach its paid meter "+id);
                h.assertTrue(DockInterlock.bank(id)==0,"A station gained a controller gate "+id);
            }
        }
        h.succeed();
    }
}
