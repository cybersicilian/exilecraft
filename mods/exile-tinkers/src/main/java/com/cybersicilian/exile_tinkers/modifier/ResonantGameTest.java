package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_core.automata.ManaSource;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Starsteel's Resonant (#934): with mana in the bar the echo lands through diamond armour and costs the bar its
 * price; with an empty bar there is no echo. A starsteel head carries the trait.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ResonantGameTest {
    private ResonantGameTest() {
    }

    @GameTest(template = "empty")
    public static void resonantSpendsTheBarThroughArmour(GameTestHelper helper) {
        TestPlayers.TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 1, 0))), "resonant_test");
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 1, 0));
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            zombie.setItemSlot(slot, new ItemStack(switch (slot) {
                case HEAD -> Items.DIAMOND_HELMET;
                case CHEST -> Items.DIAMOND_CHESTPLATE;
                case LEGS -> Items.DIAMOND_LEGGINGS;
                default -> Items.DIAMOND_BOOTS;
            }));
        }
        ManaSource before = ManaSource.active();
        int[] bar = {ResonantModifier.COST};
        try {
            ManaSource.install((p, wanted) -> {
                int n = Math.min(wanted, bar[0]);
                bar[0] -= n;
                return n;
            });
            float health = zombie.getHealth();
            float echo = ResonantModifier.echo(player, zombie, 8F);
            helper.assertTrue(echo == 4F, "a full bar echoes half the hit: " + echo);
            helper.assertTrue(bar[0] == 0, "the echo spends its price from the bar: " + bar[0] + " left");
            helper.assertTrue(health - zombie.getHealth() >= 3.9F, "the echo goes through diamond armour: "
                    + health + " -> " + zombie.getHealth());
            helper.assertTrue(ResonantModifier.echo(player, zombie, 8F) == 0F, "an empty bar gives no echo");
        } finally {
            ManaSource.install(before);
            TestPlayers.remove(player);
        }
        ItemStack sword = FightVerbsGameTest.build(helper, "tconstruct:sword", "exile_tinkers:starsteel", "tconstruct:wood", "tconstruct:wood");
        helper.assertTrue(ToolStack.from(sword).getModifierLevel(TinkersModifiers.RESONANT) == 1, "a starsteel blade is Resonant");
        helper.succeed();
    }
}
