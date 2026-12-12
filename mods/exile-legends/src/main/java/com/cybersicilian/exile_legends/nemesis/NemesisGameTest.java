package com.cybersicilian.exile_legends.nemesis;

import com.cybersicilian.exile.rules.NemesisRules;
import com.cybersicilian.exile.rules.story.Bond;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.ledger.WantedPage;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest for nemesis killers (#3376): a Hollowed pillager that kills a character takes a Peoples name, rank and
 * the player's held item, records a {@link Bond.Kind#NEMESIS} tie, and lists on {@link WantedPage}.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NemesisGameTest {
    private NemesisGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hollowedKillerBecomesNamedNemesisWithTakenItem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NemesisData data = NemesisData.get(level.getServer());
        data.clearForTest();

        ServerPlayer victim = MockPlayers.join(helper, "nemesis_victim");
        Pillager pillager = helper.spawn(EntityType.PILLAGER, new BlockPos(1, 2, 1));
        try {
            ItemStack blade = new ItemStack(Items.IRON_SWORD);
            blade.set(DataComponents.CUSTOM_NAME, Component.literal("Alder Blade"));
            victim.setItemInHand(InteractionHand.MAIN_HAND, blade);

            boolean killed = victim.hurt(level.damageSources().mobAttack(pillager), 1000.0F);
            helper.assertTrue(killed && !victim.isAlive(), "lethal pillager hit must kill mock player");

            helper.assertTrue(Nemeses.isNemesis(pillager), "pillager must be promoted to a nemesis");
            helper.assertTrue(pillager.hasCustomName() && pillager.getCustomName() != null
                    && pillager.getCustomName().getString().startsWith(NemesisRules.Rank.TRACKER.title() + " "),
                    "nemesis must hold Peoples name with Tracker rank");
            helper.assertTrue(pillager.getMainHandItem().is(Items.IRON_SWORD)
                    && "Alder Blade".equals(pillager.getMainHandItem().getHoverName().getString()),
                    "nemesis must hold the victim's taken Alder Blade");
            helper.assertTrue(victim.getMainHandItem().isEmpty(), "victim must lose the taken item");

            List<NemesisData.Record> records = data.forCharacter(Characters.id(victim));
            helper.assertTrue(records.size() == 1, "one nemesis record saved");
            NemesisData.Record rec = records.get(0);
            helper.assertTrue(rec.bond().kind() == Bond.Kind.NEMESIS, "nemesis uses Bond.Kind.NEMESIS");
            helper.assertTrue("Alder Blade".equals(rec.takenItemName), "taken item name recorded");

            List<WantedPage.Entry> wanted = WantedPage.forPlayer(victim).entries();
            helper.assertTrue(wanted.size() == 1 && wanted.get(0).name().equals(rec.name)
                    && !wanted.get(0).defeated(), "Ledger WantedPage lists the active nemesis");

            pillager.hurt(level.damageSources().genericKill(), 1000.0F);
            List<WantedPage.Entry> after = WantedPage.forPlayer(victim).entries();
            helper.assertTrue(after.size() == 1 && after.get(0).defeated(),
                    "slaying the nemesis marks its WantedPage entry defeated");
            helper.succeed();
        } finally {
            MockPlayers.leave(victim);
            pillager.discard();
            data.clearForTest();
        }
    }
}
