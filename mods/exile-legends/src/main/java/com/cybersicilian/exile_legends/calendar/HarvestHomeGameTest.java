package com.cybersicilian.exile_legends.calendar;

import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Festivals;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.Gatherings;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.folk.Towns;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A town's festival (#1181): a meeting bell rung by day in a fed town with a tavern gathers the town at its square,
 * lifts its Community once, marks it festive (merchants detour there) and rests a week; a hungry town's bell calls
 * nothing. Has a batch of its own: it sets the level's time.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HarvestHomeGameTest {
    private static final GameProfile RINGER = new GameProfile(UUID.fromString("c0a71e00-0000-4000-8000-0000000fea57"), "bell_test");

    private HarvestHomeGameTest() {}

    private static SettlementData.Town town(GameTestHelper h, String name, boolean fed) {
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), h.absolutePos(new BlockPos(1, 2, 1)), name);
        for (int i = 0; i < 3; i++) town.settlement.people.add(new Townsperson(UUID.randomUUID(), null));
        town.settlement.rooms.put(RoomType.TAVERN, 1);
        if (fed) town.settlement.market.setStock("meals", 100);
        return town;
    }

    private static void ring(ServerPlayer player, BlockPos bell) {
        HarvestHome.onBell(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, bell,
                new BlockHitResult(Vec3.atCenterOf(bell), Direction.UP, bell, false)));
    }

    @GameTest(template = "empty", batch = "harvest_home")
    public static void aRungBellCallsAFeastOnceAWeek(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        level.setDayTime(6000);
        BlockPos bell = h.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState());
        ServerPlayer ringer = FakePlayerFactory.get(level, RINGER);

        SettlementData.Town hungry = town(h, "Leanholt", false);
        ring(ringer, bell);
        boolean hungryFeasts = hungry.lastDay.containsKey(Festivals.LAST);
        SettlementData.get(server).forget(hungry.settlement.id);
        if (hungryFeasts) { h.fail("a hungry town's bell should call no feast"); return; }

        SettlementData.Town town = town(h, "Fairhollow", true);
        double community = town.settlement.community;
        ring(ringer, bell);
        boolean gathered = Gatherings.held(level.getGameTime()).stream().anyMatch(g -> g.town().equals(town.settlement.id));
        boolean lifted = town.settlement.community == Math.min(100, community + Festivals.LIFT);
        boolean festive = HarvestHome.festive(server, town.settlement.id);
        ring(ringer, bell);
        boolean once = town.settlement.community == Math.min(100, community + Festivals.LIFT);
        boolean noPresent = !HarvestHome.giftable(server, town, new ItemStack(Items.DIRT));
        long kept = town.lastDay.getOrDefault(Festivals.LAST, -1L);
        Gatherings.end(town.settlement.id);
        SettlementData.get(server).forget(town.settlement.id);
        if (!gathered) h.fail("the bell should gather the town at its square");
        else if (!lifted) h.fail("the feast should lift Community by " + Festivals.LIFT);
        else if (!festive) h.fail("the town should be festive, so merchants detour there");
        else if (!once) h.fail("the bell rests a week: a second ring calls no second feast");
        else if (kept != Towns.day(server)) h.fail("the feast's day should be kept with the town");
        else if (!noPresent) h.fail("only presents are a feast's gift");
        else h.succeed();
    }
}
