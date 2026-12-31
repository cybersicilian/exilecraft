package com.cybersicilian.exile_core.multiblock.form;
import com.cybersicilian.exile_core.wiring.WireGameTest;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
@GameTestHolder("exile_qa")
@PrefixGameTestTemplate(false)
public final class Suite {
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
