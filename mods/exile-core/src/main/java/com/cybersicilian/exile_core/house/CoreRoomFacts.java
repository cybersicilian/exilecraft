package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.CleanRoom;
import com.cybersicilian.exile.rules.GrowRoom;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.house.RoomCard.Fact;
import com.cybersicilian.exile_core.house.RoomCard.Tone;
import com.cybersicilian.exile_core.workshop.WorkshopDomains;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import com.cybersicilian.exile_core.workshop.Workshops;
import com.cybersicilian.exile_core.world.CleanRooms;
import com.cybersicilian.exile_core.world.GrowRooms;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Core's lines on the room card ({@link RoomFacts}): your home's quality and looks and what it lacks, the room's own
 * climate and how it keeps food, a grow room's lamps, a clean room's verdict, the workshops it holds, and its beds.
 * Every line is read from systems that already judge rooms (houses, {@link RoomClimate}, {@link GrowRoom},
 * {@link CleanRoom}, the workshop domains); none has rules of its own.
 */
final class CoreRoomFacts {
    private CoreRoomFacts() {}

    static void init() {
        RoomFacts.register(CoreRoomFacts::home);
        RoomFacts.register(CoreRoomFacts::climate);
        RoomFacts.register(CoreRoomFacts::air);
        RoomFacts.register(CoreRoomFacts::grow);
        RoomFacts.register(CoreRoomFacts::clean);
        RoomFacts.register(CoreRoomFacts::workshops);
        RoomFacts.register(PanelRoomFacts::add);   // what the room's machines are doing (#2454)
        RoomFacts.register(CoreRoomFacts::beds);
    }

    /** A room of your own home: what it adds, the Realtor's grade, and what keeps it from counting. */
    private static void home(RoomFacts.Here h, List<Fact> out) {
        String dim = h.level().dimension().location().toString();
        for (HouseData.House house : HouseData.get(h.level().getServer()).all()) {
            if (!Characters.is(h.player(), house.owner) || !dim.equals(house.dimension)) continue;
            for (HouseData.Room r : house.rooms) {
                if (!r.holds(h.feet())) continue;
                RoomReading reading = r.reading();
                out.add(Fact.of("minecraft:oak_stairs", figure(reading.quality()),
                        tr("quality", figure(reading.quality())), Tone.PLAIN));
                out.add(reading.assessed()
                        ? Fact.of("minecraft:painting", figure(reading.aesthetics()),
                                tr("looks", Component.translatable("exile_core.ledger.grade." + reading.grade())), Tone.PLAIN)
                        : Fact.of("minecraft:painting", "?", tr("looks_unseen"), Tone.PLAIN));
                for (String problem : r.problems()) {
                    out.add(Fact.of("minecraft:barrier", "", Component.translatable("exile_core.ledger.lack." + problem), Tone.LACK));
                }
                return;
            }
        }
    }

    /** Its own temperature and air, how it keeps food, and whether crops in it are too cold to grow. */
    private static void climate(RoomFacts.Here h, List<Fact> out) {
        RoomSummary s = h.summary();
        RoomClimate.Reading r = RoomClimate.read(s.climate(), RoomClimates.outdoor(h.level(), h.feet()), RoomClimates.sunNow(h.level(), h.feet()));
        RoomClimate.Warmth w = r.warmth();
        String icon = switch (w) {
            case FREEZING -> "minecraft:packed_ice";
            case COLD -> "minecraft:snowball";
            case COOL -> "minecraft:light_blue_dye";
            case WARM -> "minecraft:orange_dye";
            case HOT -> "minecraft:blaze_powder";
        };
        String degrees = String.format(Locale.ROOT, "%.0f", r.tempC());
        out.add(Fact.of(icon, degrees + "°", tr("climate", Component.translatable("exile_core.ledger.warmth." + w.name().toLowerCase(Locale.ROOT)),
                Component.translatable("exile_core.ledger.wetness." + r.wetness().name().toLowerCase(Locale.ROOT)), degrees), Tone.PLAIN));
        Spoilage.Storage keeps = r.storage();
        if (keeps == Spoilage.Storage.CELLAR || keeps == Spoilage.Storage.ICEBOX || keeps == Spoilage.Storage.COLD_ROOM) {
            String id = keeps.name().toLowerCase(Locale.ROOT);
            out.add(Fact.of("minecraft:barrel", tr("keeps_figure." + id).getString(), tr("keeps." + id), Tone.GOOD));
        }
        if (s.crops() > 0 && !r.cropsGrow()) out.add(Fact.of("minecraft:wheat", "", tr("too_cold_for_crops"), Tone.LACK));
    }

    /** In vacuum (#1075): whether the room holds air, the clean room's SEALED test. */
    private static void air(RoomFacts.Here h, List<Fact> out) {
        if (!GrowRooms.vacuum(h.level())) return;
        boolean sealed = CleanRoom.sealed(h.summary(), CleanRooms.INSTANCE.spec());
        out.add(sealed
                ? Fact.of("minecraft:iron_door", "", Component.translatableWithFallback("exile_core.room_card.air_sealed",
                        "Sealed: it holds air, so it can be lived in and grown in"), Tone.GOOD)
                : Fact.of("minecraft:iron_door", "", Component.translatableWithFallback("exile_core.room_card.air_open",
                        "Not sealed: no air here; close it in with two doors at most"), Tone.LACK));
    }

    /** Grow lights: whether there are enough for crops to grow without the sun. Only where it has lamps or sunless crops. */
    private static void grow(RoomFacts.Here h, List<Fact> out) {
        RoomClimate.Effects fx = h.summary().climate();
        GrowRoom.Spec spec = GrowRooms.INSTANCE.spec();
        boolean sunless = h.summary().crops() > 0 && GrowRoom.skyFails(GrowRooms.place(h.level(), h.feet()), spec);
        if (fx.lamps() == 0 && !sunless) return;
        GrowRoom.Verdict v = GrowRoom.judge(h.summary(), Set.of(GrowRoom.Test.LIT), spec, CleanRooms.INSTANCE.spec());
        String lamps = v.lamps() + "/" + v.lampsNeeded();
        out.add(Fact.of("minecraft:wheat", lamps, tr(v.passes() ? "grow_ok" : "grow_lack", v.lamps(), v.lampsNeeded()),
                v.passes() ? Tone.GOOD : Tone.LACK));
    }

    /** A room with an air filter: whether it is a clean room, and if not, the first thing it fails. */
    private static void clean(RoomFacts.Here h, List<Fact> out) {
        CleanRoom.Spec spec = CleanRooms.INSTANCE.spec();
        if (h.summary().hints().getOrDefault(spec.filterHint(), 0) == 0) return;
        CleanRoom.Verdict v = CleanRoom.judge(h.summary(), spec);
        String filters = v.filters() + "/" + v.filtersNeeded();
        Component line = v.clean() ? tr("clean_ok")
                : tr("clean." + v.failed().orElseThrow().id(), v.filters(), v.filtersNeeded());
        out.add(Fact.of("minecraft:iron_trapdoor", filters, line, v.clean() ? Tone.GOOD : Tone.LACK));
    }

    /** Each workshop whose table or appliances stand in the room, with how many appliances. */
    private static void workshops(RoomFacts.Here h, List<Fact> out) {
        for (WorkshopDomains.Domain d : WorkshopDomains.INSTANCE.all()) {
            DeferredBlock<?> table = Workshops.TABLES.get(d.id());
            int appliances = 0;
            boolean hasTable = false;
            String icon = null;
            for (String id : h.summary().workBlocks()) {
                Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
                BlockState s = b.defaultBlockState();
                if (table != null && b == table.get()) {
                    hasTable = true;
                } else if (s.is(WorkshopScanner.appliances(d.prefix()))) {
                    appliances++;
                    if (icon == null) icon = id;
                }
            }
            if (!hasTable && appliances == 0) continue;
            if (hasTable) icon = BuiltInRegistries.BLOCK.getKey(table.get()).toString();
            Component name = Component.translatableWithFallback("exile_core.room_card.workshop." + d.id(), title(d.id()));
            out.add(Fact.of(icon, String.valueOf(appliances), tr("workshop", name, appliances), Tone.PLAIN));
        }
    }

    private static void beds(RoomFacts.Here h, List<Fact> out) {
        int beds = h.summary().count("bed");
        if (beds > 0) out.add(Fact.of("minecraft:red_bed", String.valueOf(beds), tr("beds", beds), Tone.PLAIN));
    }

    private static Component tr(String key, Object... args) { return Component.translatable("exile_core.room_card." + key, args); }

    private static String figure(double v) { return String.format(Locale.ROOT, "%.1f", v); }

    private static String title(String id) {
        return id.isEmpty() ? id : Character.toUpperCase(id.charAt(0)) + id.substring(1).replace('_', ' ');
    }
}
