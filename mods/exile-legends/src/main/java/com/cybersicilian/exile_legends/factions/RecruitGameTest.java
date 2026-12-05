package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.FactionStanding;
import com.cybersicilian.exile.rules.command.Squads;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.squad.SquadData;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1282: at allied standing a faction's fighter is enlisted by a sneaking player's want, becomes an Exile Command unit,
 * eats a want a day from the stores (its squad's crate once it is in a squad with one, #1049), goes home unfed or once the town falls below allied, and a player killing it
 * costs the town {@code RECRUIT_KILLED}. Runs on the first faction with recruits whose mod is loaded (the Deep Ones'
 * knights with Alex's Caves).
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecruitGameTest {
    private RecruitGameTest() {}

    private record Setup(Faction f, SettlementData.Town town, PathfinderMob recruit, ServerPlayer player, ItemStack want, long day) {}

    @GameTest(template = "empty", batch = "exile_legends_recruits", timeoutTicks = 100)
    public static void anAlliedTownEnlistsAFighterPaidInWants(GameTestHelper h) {
        Setup s = enlisted(h, "Knightsford");
        if (s == null) return;
        ServerLevel level = h.getLevel();
        FactionStandings standings = FactionStandings.get(level.getServer());
        UUID id = s.town().settlement.id;
        if (s.player().getMainHandItem().getCount() != 1) { h.fail("enlisting should take one want as the first day's upkeep"); return; }
        if (!Roles.unit(s.recruit())) { h.fail("a recruit should be a unit the town's posts order"); return; }
        if (standings.recruits(id, s.f()) != 1) { h.fail("the recruit should be on the town's roll"); return; }

        // Its upkeep is one want a day from the stores near it.
        BarrelBlockEntity stores = barrel(h, new BlockPos(2, 2, 1), s.want().copyWithCount(1));
        Enlistment.serve(level, s.recruit(), s.day() + 1);
        if (!stores.getItem(0).isEmpty()) { h.fail("the recruit should eat its want from the stores"); return; }
        if (s.recruit().getPersistentData().getInt(Enlistment.DRY) != 0) { h.fail("a fed recruit has no dry days"); return; }

        // Killed by a player, it costs the town the recruit amount.
        int before = standings.standing(id, s.f());
        s.recruit().hurt(level.damageSources().playerAttack(s.player()), Float.MAX_VALUE);
        int after = standings.standing(id, s.f());
        if (after != before - FactionStandings.TUNING.recruitKilled()) { h.fail("a recruit's death should cost " + FactionStandings.TUNING.recruitKilled() + ": " + before + " -> " + after); return; }
        MockPlayers.leave(s.player());
        h.succeedWhen(() -> { if (standings.recruits(id, s.f()) != 0) h.fail("a dead recruit should leave the roll"); });
    }

    @GameTest(template = "empty", batch = "exile_legends_recruits")
    public static void aRecruitGoesHomeUnfedOrWhenTheTownFallsBelowAllied(GameTestHelper h) {
        Setup s = enlisted(h, "Dryditch");
        if (s == null) return;
        ServerLevel level = h.getLevel();
        FactionStandings standings = FactionStandings.get(level.getServer());
        UUID id = s.town().settlement.id;
        for (int d = 1; d < Enlistment.DRY_DAYS; d++) Enlistment.serve(level, s.recruit(), s.day() + d);
        if (!Roles.unit(s.recruit())) { h.fail("a recruit should stay through " + (Enlistment.DRY_DAYS - 1) + " dry days"); return; }
        Enlistment.serve(level, s.recruit(), s.day() + Enlistment.DRY_DAYS);
        if (Roles.unit(s.recruit()) || standings.recruits(id, s.f()) != 0) { h.fail("three dry days should send it home"); return; }
        if (!s.recruit().getPersistentData().getString(FactionHooks.ROLE).isEmpty()) { h.fail("a discharged recruit isn't the town's"); return; }

        // Enlisted again, it goes home as soon as the town falls below allied.
        s.player().setItemInHand(InteractionHand.MAIN_HAND, s.want().copyWithCount(1));
        s.player().interactOn(s.recruit(), InteractionHand.MAIN_HAND);
        if (!Roles.unit(s.recruit())) { h.fail("it should enlist again at allied"); return; }
        long day = s.day() + 10;
        while (standings.tier(id, s.f()) == FactionStanding.Tier.ALLIED) standings.apply(id, s.f(), FactionStanding.Event.MEMBER_KILLED, day++);
        Enlistment.serve(level, s.recruit(), day);
        if (Roles.unit(s.recruit()) || standings.recruits(id, s.f()) != 0) { h.fail("falling below allied should release it"); return; }
        MockPlayers.leave(s.player());
        h.succeed();
    }

    /** In a squad with a supply crate (Exile Command, #1049), a recruit eats its want from the crate, not the stores. */
    @GameTest(template = "empty", batch = "exile_legends_recruits")
    public static void aRecruitInASquadEatsFromItsSquadsCrate(GameTestHelper h) {
        Setup s = enlisted(h, "Cratewick");
        if (s == null) return;
        ServerLevel level = h.getLevel();
        BarrelBlockEntity stores = barrel(h, new BlockPos(2, 2, 1), s.want().copyWithCount(1));
        BlockPos at = new BlockPos(0, 2, 1);
        h.setBlock(at, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.IN));
        WorkCrateBlockEntity crate = (WorkCrateBlockEntity) h.getBlockEntity(at);
        crate.worker().setStackInSlot(0, s.want().copyWithCount(1));
        SquadData data = SquadData.get(level.getServer());
        UUID key = UUID.randomUUID();
        Squads squads = data.squads(key);
        squads.assign(1, List.of(s.recruit().getUUID()), u -> true);
        squads.supply(1, OptionalLong.of(h.absolutePos(at).asLong()));
        Enlistment.serve(level, s.recruit(), s.day() + 1);
        boolean ateFromCrate = crate.worker().getStackInSlot(0).isEmpty() && !stores.getItem(0).isEmpty();
        squads.disband(1);
        data.tidy();
        if (!ateFromCrate) { h.fail("a squad recruit should eat from its squad's crate and leave the stores alone"); return; }
        if (s.recruit().getPersistentData().getInt(Enlistment.DRY) != 0) { h.fail("fed from the crate, it has no dry days"); return; }
        MockPlayers.leave(s.player());
        h.succeed();
    }

    /** A town allied with the first faction with recruits, and one of its fighters enlisted by a sneaking player. */
    private static Setup enlisted(GameTestHelper h, String name) {
        ServerLevel level = h.getLevel();
        MinecraftServer server = level.getServer();
        Optional<Faction> recruiting = Factions.INSTANCE.all().stream().filter(f -> f.recruits().isPresent()).findFirst();
        if (recruiting.isEmpty()) { h.fail("no faction with recruits is loaded"); return null; }
        Faction f = recruiting.get();
        Optional<ItemStack> want = BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(st -> FactionHooks.wanted(f, st)).findFirst();
        if (want.isEmpty()) { h.fail(f.id() + " wants nothing registered"); return null; }
        SettlementData.Town town = SettlementData.get(server).found(level, h.absolutePos(new BlockPos(1, 2, 1)), name);
        FactionStandings standings = FactionStandings.get(server);
        UUID id = town.settlement.id;
        long day = ChronicleData.day(server) + 1;
        while (standings.tier(id, f) == FactionStanding.Tier.HOSTILE) standings.lift(id, f, 0);
        while (standings.tier(id, f) != FactionStanding.Tier.ALLIED) standings.apply(id, f, FactionStanding.Event.GIFT, day++);

        Optional<EntityType<?>> type = EntityType.byString(f.recruits().get().entities().get(0));
        if (type.isEmpty() || !(h.spawn(type.get(), new BlockPos(1, 2, 2)) instanceof PathfinderMob recruit)) {
            h.fail(f.id() + "'s recruit doesn't spawn");
            return null;
        }
        ServerPlayer player = MockPlayers.join(h, "recruiter");
        player.setItemInHand(InteractionHand.MAIN_HAND, want.get().copyWithCount(2));
        player.setShiftKeyDown(true);
        player.interactOn(recruit, InteractionHand.MAIN_HAND);
        if (!"recruit".equals(recruit.getPersistentData().getString(FactionHooks.ROLE))) { h.fail("the fighter should enlist at allied"); return null; }
        return new Setup(f, town, recruit, player, want.get(), ChronicleData.day(server));
    }

    private static BarrelBlockEntity barrel(GameTestHelper h, BlockPos at, ItemStack stack) {
        h.setBlock(at, Blocks.BARREL);
        BarrelBlockEntity b = (BarrelBlockEntity) h.getBlockEntity(at);
        b.setItem(0, stack);
        return b;
    }
}
