package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.order.CoreFaction;
import com.cybersicilian.exile.rules.story.Reward;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #2112's done-when: the four core factions load; a character swears to the Hollowed by a bargain (an evoker takes a
 * totem of undying) and a Hollowed band then leaves them be until struck; the standing and rank show in the Ledger;
 * an order line's title gives a rank and the standing to hold it. Vanilla mobs only, so it runs in Legends' dev run.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CoreFactionGameTest {
    private CoreFactionGameTest() {}

    @GameTest(template = "empty")
    public static void aSwornCharacterIsLeftBeByTheBands(GameTestHelper h) {
        for (String id : new String[] {"crown", "starwatch", "hollowed", "vigil"}) {
            if (CoreFactions.INSTANCE.get(id).isEmpty()) { h.fail("core faction " + id + " should load"); return; }
        }
        Optional<Faction> people = Factions.INSTANCE.get("exile_legends:hollowed");
        CoreFaction hollowed = CoreFactions.INSTANCE.get("hollowed").orElseThrow();
        if (people.isEmpty()) { h.fail("the Hollowed people should load"); return; }
        if (CoreFactions.INSTANCE.ofPeople(people.get().id()).filter(hollowed::equals).isEmpty()) {
            h.fail("the Hollowed core faction should front its people"); return;
        }
        ServerPlayer player = MockPlayers.join(h, "hollowed_sworn");
        player.moveTo(h.absolutePos(new BlockPos(1, 2, 4)).getCenter());
        Mob band = h.spawn(EntityType.PILLAGER, new BlockPos(1, 2, 1));
        band.setTarget(player);
        if (band.getTarget() != player) { h.fail("an unsworn stranger is fair game"); return; }
        band.setTarget(null);

        Mob evoker = h.spawn(EntityType.EVOKER, new BlockPos(3, 2, 1));
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.interactOn(evoker, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
        if (!player.getMainHandItem().isEmpty()) { h.fail("the evoker should take the bargain"); return; }
        if (!CoreFactionHooks.sworn(player, people.get())) { h.fail("the bargain should swear the character"); return; }
        if (CoreStandingData.get(h.getLevel().getServer()).rules().rank(Characters.id(player), hollowed) != 1) {
            h.fail("the sworn hold the first rank"); return;
        }

        band.setTarget(player);
        if (band.getTarget() != null) { h.fail("a band should leave the sworn be"); return; }
        band.setLastHurtByMob(player);
        band.setTarget(player);
        if (band.getTarget() != player) { h.fail("a struck band member should fight back"); return; }

        if (!CoreFactionHooks.title(player, "crown", Reward.Title.Rank.WARDEN)) { h.fail("a Crown title should rank"); return; }
        CoreFaction crown = CoreFactions.INSTANCE.get("crown").orElseThrow();
        if (CoreStandingData.get(h.getLevel().getServer()).rules().rank(Characters.id(player), crown) != 2) {
            h.fail("a Warden's title gives rank 2 and the standing to hold it"); return;
        }
        if (CoreFactionHooks.notes(player).size() != 2) { h.fail("the Ledger should show the Crown and the Hollowed"); return; }
        MockPlayers.leave(player);
        h.succeed();
    }
}
