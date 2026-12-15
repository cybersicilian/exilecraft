package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The Obsidian-faced shield (#2986): a TNT-sized blast goes off between three raised plate shields. The plated one
 * facing it takes no damage and no knockback; the bare one facing it is thrown back; the plated one facing away takes
 * the blast like anyone.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ObsidianFacingGameTest {
    private static final String SHIELD = "tconstruct:plate_shield";
    /** Tinkers' persistent-data key for the modifier a tool is being used through. */
    private static final ResourceLocation ACTIVE_MODIFIER = ResourceLocation.parse("tconstruct:active_modifier");
    /** Yaw toward -z, +z and +x (vanilla: yaw 0 faces south, +z). */
    private static final float NORTH = 180.0F;
    private static final float SOUTH = 0.0F;
    private static final float EAST = -90.0F;

    private ObsidianFacingGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aRaisedPlatedShieldStopsABlast(GameTestHelper helper) {
        // The blast's centre is (2, 1, 2); each bearer stands two blocks from it.
        Pig plated = bearer(helper, new BlockPos(2, 1, 4), NORTH, true);
        Pig bare = bearer(helper, new BlockPos(2, 1, 0), SOUTH, false);
        Pig turned = bearer(helper, new BlockPos(4, 1, 2), EAST, true);
        // Vanilla counts a shield raised five ticks after it is lifted.
        helper.runAfterDelay(10, () -> {
            for (Pig pig : new Pig[] {plated, bare, turned}) {
                helper.assertTrue(pig.isBlocking(), "each bearer has its shield raised (using " + pig.isUsingItem()
                        + ", use time " + pig.getUseItem().getUseDuration(pig) + ", left " + pig.getUseItemRemainingTicks()
                        + ", ticks lived " + pig.tickCount + ")");
            }
            Vec3 center = helper.absoluteVec(new Vec3(2.5, 1.5, 2.5));
            helper.assertTrue(ObsidianFacing.stopsBlast(plated, center), "the plated shield faces the blast");
            helper.assertFalse(ObsidianFacing.stopsBlast(turned, center), "a plated shield turned away stops nothing");
            helper.assertFalse(ObsidianFacing.stopsBlast(bare, center), "a bare shield is no plating");

            float full = plated.getHealth();
            float turnedFull = turned.getHealth();
            helper.getLevel().explode(null, center.x, center.y, center.z, 2.0F, Level.ExplosionInteraction.NONE);

            helper.assertTrue(plated.getHealth() == full, "the plated bearer takes no blast damage");
            helper.assertTrue(horizontal(plated) < 1.0E-6, "the plated bearer isn't knocked back");
            helper.assertTrue(horizontal(bare) > 0.05, "the bare bearer is knocked back, got " + horizontal(bare));
            helper.assertTrue(turned.getHealth() < turnedFull, "a plated bearer turned away takes the blast");
            for (Pig pig : new Pig[] {plated, bare, turned}) {
                pig.discard();
            }
            helper.succeed();
        });
    }

    /** A pig at {@code pos}, facing {@code yaw}, raising a plate shield in its main hand. */
    private static Pig bearer(GameTestHelper helper, BlockPos pos, float yaw, boolean faced) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.setYRot(yaw);
        pig.setYHeadRot(yaw);
        pig.setYBodyRot(yaw);
        pig.setItemInHand(InteractionHand.MAIN_HAND, shield(helper, faced));
        pig.startUsingItem(InteractionHand.MAIN_HAND);
        return pig;
    }

    private static ItemStack shield(GameTestHelper helper, boolean faced) {
        ResourceLocation id = ResourceLocation.parse(SHIELD);
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, SHIELD + " is a Tinkers tool");
        ItemStack stack = ToolBuildHandler.buildItemRandomMaterials((IModifiable) BuiltInRegistries.ITEM.get(id),
                helper.getLevel().random);
        ToolStack tool = ToolStack.from(stack);
        if (faced) {
            tool.addModifier(ObsidianFacing.OBSIDIAN_FACED, 1);
        }
        // A Tinkers tool is only in use for the modifier its use started: the shield's blocking trait writes itself here
        // on a right click (GeneralInteractionModifierHook.startUsing). A pig doesn't click, so the test writes it;
        // without it the shield's use time is 0 and it never counts as raised.
        tool.getPersistentData().putString(ACTIVE_MODIFIER, "tconstruct:blocking");
        tool.updateStack(stack);
        if (faced) {
            helper.assertTrue(ObsidianFacing.faced(stack), "the shield carries the plating");
        }
        return stack;
    }

    private static double horizontal(Pig pig) {
        Vec3 v = pig.getDeltaMovement();
        return Math.sqrt(v.x * v.x + v.z * v.z);
    }
}
