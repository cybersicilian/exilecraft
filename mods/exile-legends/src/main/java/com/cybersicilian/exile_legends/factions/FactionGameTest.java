package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.FactionStanding;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1239: gifts of a faction's wants raise a town's standing past friendly (its bands and musters spare the town) and
 * allied, a member killed by a player drops it back with a Chronicle line, and a member near a wary town won't take a
 * townsperson as its target unless struck. Runs on the first open faction whose mod is loaded.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FactionGameTest {
    private FactionGameTest() {}

    @GameTest(template = "empty")
    public static void giftsWinAFriendAndAKillLosesIt(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        Optional<Faction> open = Factions.INSTANCE.all().stream().filter(f -> !f.locked()).findFirst();
        if (open.isEmpty()) { skipWithout(h, "an open faction"); return; }
        Faction f = open.get();
        Optional<ItemStack> want = BuiltInRegistries.ITEM.stream().map(ItemStack::new)
                .filter(s -> FactionHooks.wanted(f, s)).findFirst();
        if (want.isEmpty()) { h.fail(f.id() + " wants nothing registered"); return; }
        BlockPos center = h.absolutePos(new BlockPos(1, 2, 1));
        SettlementData.Town town = SettlementData.get(server).found(level, center, "Giftwick");
        FactionStandings standings = FactionStandings.get(server);
        Mob member = member(h, f);
        if (member == null) { h.fail(f.id() + " has no member that spawns"); return; }

        int before = standings.standing(town.settlement.id, f);
        ServerPlayer player = MockPlayers.join(h, "faction_friend");
        player.setItemInHand(InteractionHand.MAIN_HAND, want.get().copyWithCount(2));
        player.interactOn(member, InteractionHand.MAIN_HAND);
        if (player.getMainHandItem().getCount() != 1) { h.fail("the member should take one gift"); return; }
        if (standings.standing(town.settlement.id, f) != before + FactionStandings.TUNING.gift()) { h.fail("a gift should raise standing"); return; }

        long day = ChronicleData.day(server) + 1;
        while (!standings.tier(town.settlement.id, f).spares()) standings.apply(town.settlement.id, f, FactionStanding.Event.GIFT, day++);
        if (FactionHooks.spares(server, town.settlement.id, "exile_legends:none")) { h.fail("a force with no faction is never spared"); return; }
        while (standings.tier(town.settlement.id, f) != FactionStanding.Tier.ALLIED) standings.apply(town.settlement.id, f, FactionStanding.Event.GIFT, day++);
        int allied = standings.standing(town.settlement.id, f);

        member.hurt(level.damageSources().playerAttack(player), Float.MAX_VALUE);
        int after = standings.standing(town.settlement.id, f);
        if (after != allied - FactionStandings.TUNING.memberKilled()) { h.fail("a kill should drop standing: " + allied + " -> " + after); return; }
        boolean fell = ChronicleData.get(server).chronicle.all().stream()
                .anyMatch(e -> e.kind().equals("faction_friendly_fell") && "Giftwick".equals(e.args().get("town")));
        if (!fell) { h.fail("the Chronicle should note the fall from allied"); return; }
        MockPlayers.leave(player);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aWaryMemberLeavesTheTownBeUntilStruck(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<Faction> open = Factions.INSTANCE.all().stream().filter(f -> !f.locked()).findFirst();
        if (open.isEmpty()) { skipWithout(h, "an open faction"); return; }
        Faction f = open.get();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, h.absolutePos(new BlockPos(1, 2, 1)), "Warywell");
        FactionStandings standings = FactionStandings.get(level.getServer());
        while (standings.tier(town.settlement.id, f) == FactionStanding.Tier.HOSTILE) standings.lift(town.settlement.id, f, 0);
        Mob member = member(h, f);
        if (member == null) { h.fail(f.id() + " has no member that spawns"); return; }
        ServerPlayer player = MockPlayers.join(h, "faction_friend");
        member.setTarget(player);
        if (member.getTarget() != null) { h.fail("a wary member should not take a townsperson as its target"); return; }
        member.setLastHurtByMob(player);
        member.setTarget(player);
        if (member.getTarget() != player) { h.fail("a struck member should fight back"); return; }
        MockPlayers.leave(player);
        h.succeed();
    }

    private static Mob member(GameTestHelper h, Faction f) {
        for (String id : f.members()) {
            Optional<EntityType<?>> type = EntityType.byString(id);
            if (type.isPresent() && h.spawn(type.get(), new BlockPos(1, 2, 1)) instanceof Mob m) return m;
        }
        return null;
    }

    /**
     * Passes a test whose faction comes from a mod missing from this run (#1995): Legends' dev run carries none of the
     * factions' member mods, so these run only in a pack run. The reason goes to the log, so a skip is never silent.
     */
    static void skipWithout(GameTestHelper h, String what) {
        ExileLegends.LOG.info("faction GameTest skipped: no faction with {} is loaded in this run", what);
        h.succeed();
    }
}
