package com.cybersicilian.exile_core.multiblock.form;
import com.cybersicilian.exile_core.wiring.WireGameTest;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
@GameTestHolder("exile_qa")
@PrefixGameTestTemplate(false)
public final class Suite {
    @GameTest(template="empty",batch="a_grip")
    public static void grip(GameTestHelper h) {
        // The default test origin may be millions of cells outside Exilecraft's playing area.
        var zero=net.minecraft.core.BlockPos.ZERO;
        var base=new net.minecraft.core.BlockPos(76,202,76);
        h.assertTrue(h.getLevel().getWorldBorder().isWithinBounds(base),"aim test outside border");
        var at=base.subtract(h.absolutePos(zero));
        com.cybersicilian.exile_core.gametest.Arena.whenLoaded(h,at,at.offset(15,9,13),()->
                com.cybersicilian.exile_core.multiblock.panel.PanelRefreshGameTest.checkGrip(h,at));
    }
    @GameTest(template="empty",batch="b_refresh")
    public static void delta(GameTestHelper h) {
        com.cybersicilian.exile_core.multiblock.panel.PanelRefreshGameTest.progressAndCrewRefreshSeparately(h);
    }
    @GameTest(template="empty",batch="n_designs")
    public static void designs(GameTestHelper h) { FrameDesignGameTest.designTable(h); }
    @GameTest(template="empty",batch="n_grade")
    public static void load(GameTestHelper h) { FrameDesignGameTest.loadGrade(h); }
    @GameTest(template="empty",batch="n_riddle",timeoutTicks=150)
    public static void riddle(GameTestHelper h) { FrameDesignGameTest.primitive(h); }
    @GameTest(template="empty",batch="n_multi")
    public static void tanks(GameTestHelper h) { FrameDesignGameTest.twoTanks(h); }
    @GameTest(template="empty",batch="p_recovery")
    public static void recover(GameTestHelper h) { FrameRecoveryGameTest.recover(h); }
    @GameTest(template="empty",batch="p_liquid")
    public static void liquid(GameTestHelper h) { FrameRecoveryGameTest.tankAndStack(h); }
    @GameTest(template="empty",batch="p_preform",timeoutTicks=180)
    public static void install(GameTestHelper h) {
        FacadeGameTest.fitBeforeFormation(h);
    }
    @GameTest(template="empty",batch="q_parts")
    public static void parts(GameTestHelper h) {
        FrameCraftGameTest.stockAndModules(h);
    }
    @GameTest(template="empty",batch="q_bench",setupTicks=1)
    public static void bench(GameTestHelper h) {
        h.assertTrue(net.neoforged.fml.ModList.get().isLoaded("chipped"),"test needs a real Carpenter's Table");
        com.cybersicilian.exile_core.crafting.BenchTierGameTest.itsWorkroomAndCarpentersTableRaiseTheWorkbench(h);
    }
    @GameTest(template="empty",batch="q_assembly",setupTicks=1)
    public static void assembly(GameTestHelper h) {
        h.assertTrue(FormGameTest.placeable(com.cybersicilian.exile_core.crafting.GrandAssemblyForm.ID),"grand assembly needs all parts");
        com.cybersicilian.exile_core.crafting.BenchTierGameTest.theGrandTableIsAMultiblock(h);
    }
    @GameTest(template="empty",batch="q_grid")
    public static void tier(GameTestHelper h) {
        com.cybersicilian.exile_core.crafting.BenchTierGameTest.aBiggerPatternNeedsAHigherTier(h);
    }

    @GameTest(template="empty", batch="a_hatch", timeoutTicks=120)
    public static void hatch(GameTestHelper h) {
        System.out.println("EXILE_MACHINE_START sharedHatches");
        FrameSocketGameTest.sharedHatches(h);
        System.out.println("EXILE_MACHINE_END sharedHatches");
    }
    @GameTest(template="empty",batch="b_wire",timeoutTicks=120)
    public static void wire(GameTestHelper h) {
        System.out.println("EXILE_MACHINE_START twoFacesOneStore");
        WireGameTest.twoFacesOneStore(h);
    }
    @GameTest(template="empty",batch="f_facade",timeoutTicks=160)
    public static void mount(GameTestHelper h) {
        System.out.println("EXILE_MACHINE_START mountAndRecover");
        FacadeGameTest.mountAndRecover(h);
        System.out.println("EXILE_MACHINE_END mountAndRecover");
    }
    @GameTest(template="empty",batch="g_grid",timeoutTicks=160)
    public static void grid(GameTestHelper h) {
        FrameCraftGameTest.construction(h);
    }
}
