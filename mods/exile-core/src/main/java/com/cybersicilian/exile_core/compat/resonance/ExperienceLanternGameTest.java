package com.cybersicilian.exile_core.compat.resonance;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.ExileCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Liquid XP is harvested (Ian, 2026-12-05): an orb's worth near an Experience Lantern becomes Liquid Resonance in its
 * tank, and still no orb joins the level (rule 8). Create and CEI are in Core's dev run only with {@code -PwithMagic};
 * without them this passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ExperienceLanternGameTest {
    private static final BlockPos LANTERN = new BlockPos(1, 2, 1);

    private ExperienceLanternGameTest() {}

    @GameTest(template = "empty")
    public static void xpNearALanternBecomesLiquidResonance(GameTestHelper helper) {
        ModList mods = ModList.get();
        if (!mods.isLoaded(LiquidResonance.MOD) || !mods.isLoaded(ExileCompat.CREATE)) {
            helper.succeed();
            return;
        }
        helper.setBlock(LANTERN, BuiltInRegistries.BLOCK.get(ExperienceLanterns.LANTERN));
        helper.runAfterDelay(2, () -> {
            Vec3 at = helper.absoluteVec(new Vec3(3.5, 2, 3.5));
            ExperienceOrb.award(helper.getLevel(), at, 12);
            helper.runAfterDelay(1, () -> {
                // CEI's lantern opens its tank only on the side facing its mount (FACING) or to a sideless ask, so it
                // is read sideless, as ExperienceLanterns.harvest falls back to (#2922).
                IFluidHandler tank = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                        helper.absolutePos(LANTERN), null);
                ResonanceTestKit.expectTrue(tank != null, "The Experience Lantern has no fluid face");
                ResonanceTestKit.expectTrue(LiquidResonance.is(tank.getFluidInTank(0)), "the lantern holds Liquid Resonance");
                ResonanceTestKit.expect(12, tank.getFluidInTank(0).getAmount(), "mB from 12 XP");
                ResonanceTestKit.expectTrue(helper.getEntities(EntityType.EXPERIENCE_ORB).isEmpty(), "no XP orbs in the level");
                helper.succeed();
            });
        });
    }
}
