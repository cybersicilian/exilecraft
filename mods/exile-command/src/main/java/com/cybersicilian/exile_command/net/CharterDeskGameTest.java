package com.cybersicilian.exile_command.net;

import com.cybersicilian.exile.rules.command.BuildQueue;
import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsCamp;
import com.cybersicilian.exile_command.compat.CommonsSkills;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.growth.RaiseGameTest;
import com.cybersicilian.exile_command.role.growth.Stamps;
import com.cybersicilian.exile_command.role.growth.WorksBook;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.gametest.Arena;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Follow the survival player's Charter entry and the same order handlers used by the planning screen. */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CharterDeskGameTest {
    private CharterDeskGameTest() {}

    @GameTest(template = "field", batch = "charter_desk", timeoutTicks = 100, skyAccess = true)
    public static void placeCharterReserveStreetAndRecruit(GameTestHelper h) {
        var lo = new BlockPos(0, 10, 0);
        var hi = new BlockPos(34, 17, 26);
        Arena.forceLoad(h, lo, hi);
        RaiseGameTest.ownGround(h, lo, hi);
        for (var p : BlockPos.betweenClosed(lo, hi)) h.setBlock(p, p.getY() == 10 ? Blocks.STONE : Blocks.AIR);
        var hall = h.absolutePos(new BlockPos(12, 11, 12));
        var level = h.getLevel();
        var frame = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        for (int x = 0; x < 2; x++) {
            var foot = hall.offset(x, 0, 5);
            level.setBlock(foot, frame, 2);
            level.setBlock(foot.south(), frame.setValue(BedBlock.PART, BedPart.HEAD), 2);
        }
        h.runAfterDelay(3, () -> {
            var player = MockPlayers.join(h, "TownPlanner");
            try {
                inspect(h, player, hall);
                h.succeed();
            } finally {
                Sessions.left(player);
                MockPlayers.leave(player);
                var towns = SettlementData.get(level.getServer());
                towns.townAt(level, hall).filter(t -> t.center.equals(hall)).ifPresent(t -> towns.forget(t.settlement.id));
            }
        });
    }

    private static void use(ServerPlayer p, BlockPos at) {
        var hit = new BlockHitResult(at.getCenter().add(0, 0.5, 0), Direction.UP, at, false);
        p.gameMode.useItemOn(p, p.serverLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static <T> T packet(StreamCodec<ByteBuf, T> codec, T msg) {
        var bytes = Unpooled.buffer();
        try {
            codec.encode(bytes, msg);
            return codec.decode(bytes);
        } finally {
            bytes.release();
        }
    }

    private static void inspect(GameTestHelper h, ServerPlayer p, BlockPos hall) {
        var level = h.getLevel();
        p.teleportTo(level, hall.getX() + 0.5, hall.getY(), hall.getZ() + 2.5, 180, 20);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CommonsRegistries.CHARTER_ITEM.get()));
        use(p, hall.below());
        h.assertTrue(p.getMainHandItem().isEmpty() && level.getBlockState(hall).is(CommonsRegistries.CHARTER.get()),
                "survival player could not place the Charter");
        var town = SettlementData.get(level.getServer()).townAt(level, hall).orElseThrow();
        var s = town.settlement;
        h.assertTrue(s.crew.directed() && s.people.isEmpty(), "an empty Charter must wait for orders");
        p.setShiftKeyDown(true);
        use(p, hall);
        var session = Sessions.civic(p);
        h.assertTrue(session != null && session.planning() && session.charter().equals(s.id), "missing planning session");
        h.assertTrue(Sessions.get(p) == null && !Sessions.open().containsKey(p.getUUID()), "military orders available");
        p.setShiftKeyDown(false);

        var catalogue = packet(StampNetwork.Book.CODEC, StampNetwork.book(level, hall));
        var shed = catalogue.rows().stream().filter(r -> r.id().endsWith("/builders_shed")).findFirst().orElseThrow();
        var first = hall.east(8).south(3);
        var order = new StampNetwork.Order(shed.id(), first, first.east(7), 0, true, "birch");
        StampNetwork.order(p, packet(StampNetwork.Order.CODEC, order));
        var plans = StampNetwork.book(level, hall);
        h.assertTrue(plans.pins().size() == 2 && plans.pins().stream().allMatch(pin -> pin.mode() == BuildQueue.Mode.DRAFT),
                "the founder could not reserve the street " + plans.pins());
        var zone = new DistrictNetwork.Paint(DistrictKind.MINE.id(), hall.west(9), hall.west(4).south(6), false);
        DistrictNetwork.paint(p, packet(DistrictNetwork.Paint.CODEC, zone));
        h.assertTrue(town.districts.largest(DistrictKind.MINE).isPresent(), "the pit was not painted");
        var pit = town.districts.largest(DistrictKind.MINE).orElseThrow();
        var rank = packet(DistrictNetwork.Priority.CODEC, new DistrictNetwork.Priority(s.id, pit.id, 2, 0));
        DistrictNetwork.priority(p, rank);
        var ground = packet(DistrictNetwork.Book.CODEC, DistrictNetwork.list(level, hall));
        h.assertTrue(pit.paused() && ground.town().equals(s.id) && ground.districts().stream()
                .anyMatch(v -> v.id() == pit.id && v.priority() == 0), "the map missed a paused pit");
        DistrictNetwork.priority(p, new DistrictNetwork.Priority(s.id, pit.id, 2, 1));
        DistrictNetwork.priority(p, new DistrictNetwork.Priority(java.util.UUID.randomUUID(), pit.id, 0, 1));
        DistrictNetwork.priority(p, new DistrictNetwork.Priority(s.id, pit.id, 0, 9));
        h.assertTrue(pit.paused(), "an old or invalid priority changed this pit");
        DistrictNetwork.priority(p, new DistrictNetwork.Priority(s.id, pit.id, 0, 1));
        h.assertTrue(pit.priority().number == 1, "a paused pit could not resume");
        var post = new JobNetwork.Order(JobNetwork.Act.POSTS, "miner", 1, List.of(), s.id, 0);
        JobNetwork.order(p, packet(JobNetwork.Order.CODEC, post));
        h.assertTrue(s.jobs.posts("miner") == 1 && s.people.isEmpty(), "vacancies should precede recruitment");

        var view = Stamps.townAt(level, hall);
        var works = packet(BuildNetwork.Works.CODEC, WorksBook.of(level, view, "", "", "", true, 0, BuildNetwork.Feedback.NONE, ""));
        var start = BuildNetwork.Order.edit(works, works.rows().getFirst().site(), BuildQueue.Change.TOGGLE);
        BuildNetwork.control(p, packet(BuildNetwork.Order.CODEC, start));
        h.assertTrue(StampNetwork.book(level, hall).pins().stream().filter(pin -> pin.mode() == BuildQueue.Mode.NORMAL).count() == 1,
                "starting one draft should leave its neighbour held");

        var live = packet(BuildNetwork.Works.CODEC, WorksBook.of(level, view, "", "", "", true, 0,
                BuildNetwork.Feedback.NONE, ""));
        var door = live.batches().stream().filter(b -> b.product().equals("minecraft:birch_door")).findFirst().orElseThrow();
        h.assertTrue(door.gives() == 3 && door.parts().equals(List.of(new BuildNetwork.Need("minecraft:birch_planks", 6, 0, true))),
                "the door bill must show a real birch batch " + door);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 4));
        var book = packet(CampNetwork.Book.CODEC, CommonsCamp.order(p, session, CampNetwork.Order.ask()));
        h.assertTrue(book.offer().ready() && book.offer().beds() == 2 && book.stone().missing() == 47
                && book.timber().missing() == 49, "wrong offer or draft billed " + book);
        var invite = packet(CampNetwork.Order.CODEC, CampNetwork.Order.from(book, CampNetwork.Act.INVITE));
        var signed = CommonsCamp.order(p, session, invite);
        h.assertTrue(signed.result() == CampNetwork.Result.SIGNED && signed.people().size() == 1
                && signed.offer().beds() == 1 && s.jobs.posts("builder") == 1, "no signed invitation");
        h.assertTrue(CommonsCamp.order(p, session, invite).result() == CampNetwork.Result.STALE
                && p.getMainHandItem().getCount() == 2, "an old offer spent another meal");
        var query = new SkillNetwork.Query(s.id, "builder", 0, 0, 0);
        var roster = packet(SkillNetwork.Book.CODEC, CommonsSkills.request(p, session,
                new SkillNetwork.Request(1, query, java.util.Optional.empty())));
        var worker = s.people.getFirst();
        h.assertTrue(roster.header().mayEdit() && roster.people().size() == 1 && roster.people().getFirst().worker().equals(worker.id)
                && roster.skills().getFirst().equals("construction") && roster.people().getFirst().cells().size() == 6,
                "founding hand missing from Skills " + roster);
        for (int i = 0; i < roster.skills().size(); i++) {
            String skill = roster.skills().get(i);
            var cell = roster.people().getFirst().cells().get(i);
            h.assertTrue(cell.learning() == worker.skills.learning(skill) && cell.xp() == worker.skillXp.getOrDefault(skill, 0L),
                    "incorrect practice detail for " + skill);
        }
        var preference = packet(SkillNetwork.Request.CODEC, new SkillNetwork.Request(4, query,
                java.util.Optional.empty(), java.util.Optional.of(new SkillNetwork.Order(worker.id, "dig", 2, 1))));
        var refreshed = packet(SkillNetwork.Book.CODEC, CommonsSkills.request(p, session, preference));
        var profile = refreshed.people().getFirst();
        h.assertTrue(!profile.name().isBlank() && !profile.state().profile().nature().isBlank()
                && profile.state().profile().work().size() == 7 && profile.state().plan() == worker.workPlan.bits()
                && worker.workPlan.rank(com.cybersicilian.exile.rules.work.job.WorkPlan.Work.DIG).number == 1,
                "the roster did not reflect a personal order");
        h.assertTrue(CommonsSkills.request(p, session, preference).header().changed(), "replayed priority");
        var assign = packet(SkillNetwork.Request.CODEC, new SkillNetwork.Request(2, query,
                java.util.Optional.of(new SkillNetwork.Change(worker.id, "", false))));
        var both = new SkillNetwork.Request(5, query, assign.change(), preference.order());
        h.assertTrue(CommonsSkills.request(p, session, both).header().changed() && s.jobs.pin(worker.id).isEmpty(),
                "combining two changes must not authorize either");
        var result = CommonsSkills.request(p, session, assign);
        h.assertTrue(result.people().getFirst().pin().equals("builder") && worker.profession == null,
                "a pin must wait for the workshop");
        h.assertTrue(CommonsSkills.request(p, session, assign).header().changed(), "replayed worker assignment");
        var release = new SkillNetwork.Request(3, query, java.util.Optional.of(new SkillNetwork.Change(worker.id, "builder", true)));
        h.assertTrue(CommonsSkills.request(p, session, release).people().getFirst().pin().isEmpty(), "pin stuck");
        var another = CampNetwork.Order.from(signed, CampNetwork.Act.INVITE);
        p.teleportTo(level, hall.getX() + 14, hall.getY(), hall.getZ() + 2, 0, 0);
        DistrictNetwork.priority(p, new DistrictNetwork.Priority(s.id, pit.id, 1, 0));
        h.assertTrue(pit.priority().number == 1, "remote zoning was accepted");
        h.assertTrue(CommonsSkills.request(p, session, assign).people().isEmpty()
                && s.jobs.pin(worker.id).isEmpty(), "a revoked session could still assign a worker");
        h.assertTrue(Sessions.civic(p) == null && CommonsCamp.order(p, session, another).result() == CampNetwork.Result.DENIED
                && s.people.size() == 1 && p.getMainHandItem().getCount() == 2, "old desk still issued orders");
    }
}
