package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** Thunderstrike (#765): a full swing calls a bolt on the target, a half swing doesn't, and the bolt waits out its cooldown. */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ThunderstrikeGameTest {
    private ThunderstrikeGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aFullSwingCallsTheBolt(GameTestHelper helper) {
        TestPlayers.TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(new BlockPos(0, 1, 0)), "thunder_test");
        Zombie target = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 0));
        ItemStack stack = pickaxe(helper);
        ToolStack tool = ToolStack.from(stack);
        tool.addModifier(TinkersModifiers.THUNDERSTRIKE, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);

        ToolAttackUtil.attackEntity(tool, player, InteractionHand.MAIN_HAND, target, () -> 0.3, false);
        helper.assertTrue(bolts(helper, target) == 0, "a half swing calls no bolt");
        target.invulnerableTime = 0;
        ToolAttackUtil.attackEntity(tool, player, InteractionHand.MAIN_HAND, target, ToolAttackUtil.NO_COOLDOWN, false);
        helper.assertTrue(bolts(helper, target) == 1, "a full swing calls one bolt on the target");
        target.invulnerableTime = 0;
        ToolAttackUtil.attackEntity(tool, player, InteractionHand.MAIN_HAND, target, ToolAttackUtil.NO_COOLDOWN, false);
        helper.assertTrue(bolts(helper, target) == 1, "the next full swing waits out the cooldown");

        helper.runAfterDelay(10, () -> {
            helper.assertTrue(player.hits.stream().noneMatch(s -> s.is(DamageTypeTags.IS_LIGHTNING)),
                    "the wielder's own bolt spares them");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static int bolts(GameTestHelper helper, Zombie target) {
        return helper.getLevel().getEntitiesOfClass(LightningBolt.class, new AABB(target.blockPosition()).inflate(2)).size();
    }

    private static ItemStack pickaxe(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("tconstruct", "pickaxe");
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, "Tinkers' pickaxe");
        return ToolBuildHandler.buildItemFromMaterials((IModifiable) BuiltInRegistries.ITEM.get(id), new MaterialNBT(List.of(
                MaterialVariant.of(MaterialVariantId.parse("tconstruct:iron")),
                MaterialVariant.of(MaterialVariantId.parse("tconstruct:wood")),
                MaterialVariant.of(MaterialVariantId.parse("tconstruct:wood")))));
    }
}
