package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.ledger.Diary;
import com.cybersicilian.exile_legends.emporium.HouseRules.Station;
import com.cybersicilian.exile_legends.emporium.HouseRules.Step;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Items;

final class HouseCases {
    private HouseCases() {}

    static void init() {
        Diary.source((p, tasks, lines) -> {
            var data = HouseData.get(p.server);
            var file = data.files.get(Characters.id(p));
            if (file == null) return;
            if (file.step == Step.FILED) HouseAssignments.diary(p,data,file.docket,lines);
            int chapter = file.step.chapter;
            if (file.step != Step.FILED) {
                BlockPos a = data.arch;
                String where = a == null ? "House of Boul" : "Twisted Arch · " + a.toShortString();
                lines.add(line(Diary.Kind.ACTIVE, chapter, WorldCalendar.today(p.server), file.step.objective, where));
            }
            for (int i = chapter - 1; i >= 0; i--) {
                String receipt = HouseRules.CASES.get(i).receipt().formatted(file.town);
                lines.add(line(Diary.Kind.DONE, i, file.days[i], receipt, "House of Boul"));
            }
        });
    }

    private static Diary.Line line(Diary.Kind kind, int index, long day, String body, String where) {
        var task = HouseRules.CASES.get(index);
        return new Diary.Line(kind, null, day, Component.literal(task.title()), Component.literal(body),
                Component.literal(task.by()), Component.literal(where));
    }

    static void arrive(ServerPlayer p, HouseData data) {
        var file = data.files.computeIfAbsent(Characters.id(p), id -> new HouseData.File());
        data.setDirty();
        Cue.read(p, List.of(Component.literal("The House of Boul"), Component.literal(objective(file)),
                Component.literal(BoulCity.enabled(p.serverLevel()) ?
                        "Middle register for cases. East register for the city. The arch takes you home." :
                        "Staff register in the middle of the hall. The arch takes you back.")));
    }

    private static String objective(HouseData.File file) {
        if (file.step != Step.FILED || file.docket.done()) return file.step.objective;
        if (file.docket.farm()) return "Take the arch outside. " + file.docket.objective();
        return "Use the staff register for " + file.docket.task().title() + ". Crouch to read the names.";
    }

    static void inspect(ServerPlayer p, HouseData data, BlockPos pos) {
        var file = data.files.get(Characters.id(p));
        if (file == null) return;
        if (pos.equals(HouseRooms.REGISTER)) {
            Cue.read(p, HouseRules.DIRECTORY.stream().map(Component::literal).toList());
            return;
        }
        Station station = HouseRooms.DESKS.get(pos);
        if (station == null) return;
        if (file.step.station != station) {
            Cue.read(p, List.of(Component.literal("House of Boul"), Component.literal(file.step.objective)));
            return;
        }
        advance(p, data, file, station);
    }

    /** Validate the character, place and offering together. A second use cannot post another consignment. */
    static boolean deliver(ServerPlayer p, HouseData data, BlockPos pos) {
        if (!p.isShiftKeyDown() || !p.getMainHandItem().is(Items.WHEAT)) return false;
        var file = data.files.get(Characters.id(p));
        if (file == null || file.step != Step.DELIVERY) return false;
        var towns = SettlementData.get(p.server);
        var town = towns.townAt(p.serverLevel(), pos).orElse(null);
        if (town == null || !p.serverLevel().getBlockState(pos).isFaceSturdy(p.serverLevel(), pos,
                net.minecraft.core.Direction.UP)) return false;
        if (!p.getAbilities().instabuild) p.getMainHandItem().shrink(1);
        town.settlement.market.addStock("grain", 17);
        towns.setDirty();
        file.town = town.settlement.name;
        advance(p, data, file, Station.TOWN);
        return true;
    }

    private static void advance(ServerPlayer p, HouseData data, HouseData.File file, Station station) {
        Step before = file.step;
        file.advance(before.use(station), WorldCalendar.today(p.server));
        data.setDirty();
        p.serverLevel().playSound(null, p.blockPosition(), station == Station.BELL ? SoundEvents.BELL_BLOCK :
                SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.7F, 0.8F);
        String heading = station == Station.TOWN ? before.heading + " · " + file.town : before.heading;
        var page = new java.util.ArrayList<Component>();
        page.add(Component.literal(heading));
        before.text(file.town).lines().map(Component::literal).forEach(page::add);
        page.add(Component.literal(objective(file)));
        Cue.read(p, page);
    }
}
