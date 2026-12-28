package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.CleanRoom;
import com.cybersicilian.exile.rules.DryExposure;
import com.cybersicilian.exile.rules.GrowRoom;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.RoomExposure;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile.rules.ThermalExposure;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.house.RoomCard.Fact;
import com.cybersicilian.exile_core.house.RoomCard.Tone;
import com.cybersicilian.exile_core.workshop.WorkshopDomains;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import com.cybersicilian.exile_core.workshop.Workshops;
import com.cybersicilian.exile_core.world.CleanRooms;
import com.cybersicilian.exile_core.world.GrowRooms;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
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
        var line = tr("climate", Component.translatable("exile_core.ledger.warmth." + w.name().toLowerCase(Locale.ROOT)),
                Component.translatable("exile_core.ledger.wetness." + r.wetness().name().toLowerCase(Locale.ROOT)), degrees).copy();
        var exposure = RoomExposure.of(s.climate().enclosed(), r);
        var thermal = exposure.thermal();
        if (thermal != ThermalExposure.NONE) line.append(" ").append(tr("thermal." + thermal.name().toLowerCase(Locale.ROOT)));
        out.add(Fact.of(icon, degrees + "°", line, Tone.PLAIN));
        var air = s.climate().ventilation();
        if (air.local() < 1) {
            String key = air.crossDraft() ? "draft" : air.sharedFaces() == 0 ? "outside"
                    : air.outdoor() > 0 ? "mixed" : "linked";
            long exchange = Math.max(1, Math.round(100 * (1 - air.local())));
            out.add(Fact.of("minecraft:feather", exchange + "%",
                    tr("airflow." + key, exchange, (int) (r.humidity() * 100)), Tone.PLAIN));
        }
        if ("sauna".equals(h.type())) {
            var mode = Sauna.mode(s, r);
            String iconId = switch (mode) {
                case COLD -> "minecraft:flint_and_steel";
                case HEAT -> "minecraft:campfire";
                case STEAM -> "minecraft:water_bucket";
            };
            out.add(Fact.of(iconId, mode.seconds == 0 ? "" : mode.seconds + "s",
                    tr("sauna." + mode.name().toLowerCase(Locale.ROOT)),
                    mode.seconds == 0 ? Tone.LACK : Tone.GOOD));
        }
        if (r.wetness() == RoomClimate.Wetness.DRY && s.workBlocks().stream().anyMatch(id -> id.endsWith("drying_rack"))) {
            out.add(Fact.of("exile_core:cured_planks", "", tr("curing"), Tone.GOOD));
        }
        if (exposure.fire() != DryExposure.Risk.NONE) {
            String key = exposure.frozen() ? "frozen_parched" : exposure.fire().name().toLowerCase(Locale.ROOT);
            out.add(Fact.of("minecraft:flint_and_steel", (int) (r.humidity() * 100) + "%", tr(key), Tone.LACK));
        }
        if (exposure.damp()) {
            if (exposure.mushroomGrowth()) out.add(Fact.of("minecraft:brown_mushroom", "", tr("damp_beds"), Tone.GOOD));
            else out.add(Fact.of("minecraft:brown_mushroom", "", tr("dormant_beds"), Tone.LACK));
            if (exposure.frozen()) out.add(Fact.of("minecraft:ice", "", tr("frozen_damp"), Tone.PLAIN));
            else if (thermal.hot()) out.add(Fact.of("minecraft:honeycomb", "2×", tr("hot_damp"), Tone.LACK));
            else out.add(Fact.of("minecraft:honeycomb", "", tr("damp_timber"), Tone.LACK));
        }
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

    /** Shared chests and crates join every workshop as storage, so on their own they say nothing about one. */
    private static final TagKey<Block> SHARED_STORAGE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "workshop/" + WorkshopScanner.STORAGE));
    /** How many appliances a workshop line names before it says how many more. */
    private static final int NAMED = 3;

    /**
     * Each workshop whose table or own appliances stand in the room: which appliances, by name, and how many. Storage
     * every workshop shares (a chest) names no workshop by itself, or one chest would list them all. Without its table
     * the line says so: the table is what makes the appliances a workshop (docs/workshops.md).
     */
    private static void workshops(RoomFacts.Here h, List<Fact> out) {
        for (WorkshopDomains.Domain d : WorkshopDomains.INSTANCE.all()) {
            DeferredBlock<?> table = Workshops.TABLES.get(d.id());
            TagKey<Block> tag = WorkshopScanner.appliances(d.prefix());
            int appliances = 0;
            boolean hasTable = false, own = false;
            String icon = null;
            Set<Block> kinds = new LinkedHashSet<>();
            for (String id : h.summary().workBlocks()) {
                Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
                BlockState s = b.defaultBlockState();
                if (table != null && b == table.get()) {
                    hasTable = true;
                } else if (s.is(tag)) {
                    appliances++;
                    boolean shared = s.is(SHARED_STORAGE);
                    own |= !shared;
                    kinds.add(b);
                    if (icon == null && !shared) icon = id;
                }
            }
            if (!hasTable && !own) continue;
            if (hasTable) icon = BuiltInRegistries.BLOCK.getKey(table.get()).toString();
            Component name = Component.translatableWithFallback("exile_core.room_card.workshop." + d.id(), title(d.id()));
            Component which = appliances == 0 ? tr("workshop_none") : named(kinds);
            out.add(Fact.of(icon, String.valueOf(appliances),
                    hasTable ? tr("workshop", name, which) : tr("workshop_no_table", name, which),
                    hasTable ? Tone.PLAIN : Tone.LACK));
        }
    }

    /** The appliances by name, the first {@value #NAMED} of them, then how many kinds more. */
    private static Component named(Collection<Block> blocks) {
        MutableComponent names = Component.empty();
        int i = 0;
        for (Block b : blocks) {
            if (i == NAMED) return tr("workshop_more", names, blocks.size() - NAMED);
            if (i++ > 0) names.append(", ");
            names.append(b.getName());
        }
        return names;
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
