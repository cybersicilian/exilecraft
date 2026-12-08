package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

/**
 * A deep people's cavern kit (#2759, docs/cavern-towns.md § Living below, "The kit"): the blocks its wall rooms, ledges,
 * bridges and shelf farms are dressed in, one JSON per people in {@code data/<ns>/command_cavern_kits/<people>.json}
 * ({@code default} for any people without one, kobolds among them, who never lead). The shapes are the same for every
 * people ({@link CavernKitPlan}); only the dressing differs, and each dressing block is a variant of an existing Chipped
 * group ({@code group}, Chipped's block tag), never a new block family. The layer's own rock (the site's {@code wall}
 * and {@code paving}) stays the rock the rooms are cut in.
 *
 * <p>A {@link Pick} names the block it wants; where that block is not registered (Chipped or the farm's mod absent) it
 * falls back to {@code else}, then to the group's base block ({@code chipped:deepslate} is {@code minecraft:deepslate}).
 * Farms are keyed by dimension ({@code default} for any other), so the overworld's holdouts grow overworld cave crops
 * and the Undergarden's its own.
 */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class CavernKit {
    private static final Logger LOG = LogUtils.getLogger();
    public static final String DEFAULT = "default", FOLDER = "command_cavern_kits";

    /** A block, the Chipped group it is a variant of, and what stands in where it is missing. */
    public record Pick(ResourceLocation block, Optional<ResourceLocation> group, Optional<ResourceLocation> orElse) {
        public static final Codec<Pick> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("block").forGetter(Pick::block),
                ResourceLocation.CODEC.optionalFieldOf("group").forGetter(Pick::group),
                ResourceLocation.CODEC.optionalFieldOf("else").forGetter(Pick::orElse)
        ).apply(i, Pick::new));

        public static Pick of(String block) {
            return new Pick(ResourceLocation.parse(block), Optional.empty(), Optional.empty());
        }

        /** The group's base block: Chipped names each group for the vanilla block it varies. */
        public Optional<ResourceLocation> base() {
            return group.map(g -> ResourceLocation.withDefaultNamespace(g.getPath()));
        }

        /** The block as placed: the wanted one, else the fallback, else the group's base; air when none is registered. */
        public BlockState state() {
            for (Optional<ResourceLocation> id : List.of(Optional.of(block), orElse, base())) {
                Optional<Block> b = id.flatMap(BuiltInRegistries.BLOCK::getOptional);
                if (b.isPresent() && b.get() != Blocks.AIR) return b.get().defaultBlockState();
            }
            return Blocks.AIR.defaultBlockState();
        }
    }

    /** One terrace of a shelf farm: the soil and the crop on it. */
    public record Row(Pick soil, Pick crop) {
        public static final Codec<Row> CODEC = RecordCodecBuilder.create(i -> i.group(
                Pick.CODEC.fieldOf("soil").forGetter(Row::soil),
                Pick.CODEC.fieldOf("crop").forGetter(Row::crop)
        ).apply(i, Row::new));
    }

    /** A layer's shelf farm: its terraces front to back (repeated when fewer), and the glowing plant hung over them. */
    public record Farm(List<Row> rows, Optional<Pick> glow) {
        public static final Codec<Farm> CODEC = RecordCodecBuilder.create(i -> i.group(
                Row.CODEC.listOf().fieldOf("rows").forGetter(Farm::rows),
                Pick.CODEC.optionalFieldOf("glow").forGetter(Farm::glow)
        ).apply(i, Farm::new));
    }

    /**
     * The dressing: {@code trim} frames doors and lines the farm's cistern, {@code floor} paves rooms and ledges,
     * {@code planks} deck bridges and hold shelves, {@code lamp} hangs in rooms, on ledges and at a bridge's posts,
     * {@code rail} guards ledges (a fence), {@code rope} a bridge's sides, {@code steps} climb to the ledge (stairs), {@code bed} and
     * {@code store} furnish a room, {@code door} hangs in its doorway (#2784); {@code farms} by dimension.
     */
    public record Kit(Pick trim, Pick floor, Pick planks, Pick lamp, Pick rail, Pick rope, Pick steps, Pick bed, Pick store,
                      Pick door, Map<String, Farm> farms) {
        public static final Codec<Kit> CODEC = RecordCodecBuilder.create(i -> i.group(
                Pick.CODEC.fieldOf("trim").forGetter(Kit::trim),
                Pick.CODEC.fieldOf("floor").forGetter(Kit::floor),
                Pick.CODEC.fieldOf("planks").forGetter(Kit::planks),
                Pick.CODEC.fieldOf("lamp").forGetter(Kit::lamp),
                Pick.CODEC.fieldOf("rail").forGetter(Kit::rail),
                Pick.CODEC.optionalFieldOf("rope", ROPE).forGetter(Kit::rope),
                Pick.CODEC.fieldOf("steps").forGetter(Kit::steps),
                Pick.CODEC.optionalFieldOf("bed", Pick.of("minecraft:brown_bed")).forGetter(Kit::bed),
                Pick.CODEC.optionalFieldOf("store", Pick.of("minecraft:barrel")).forGetter(Kit::store),
                Pick.CODEC.optionalFieldOf("door", DOOR).forGetter(Kit::door),
                Codec.unboundedMap(Codec.STRING, Farm.CODEC).optionalFieldOf("farms", Map.of()).forGetter(Kit::farms)
        ).apply(i, Kit::new));

        /** The farm for a dimension, else the kit's {@code default} one. */
        public Optional<Farm> farm(String dimension) {
            return Optional.ofNullable(farms.get(dimension)).or(() -> Optional.ofNullable(farms.get(DEFAULT)));
        }

        /** Every pick it names, for the checks that each is a real variant of its group. */
        public List<Pick> picks() {
            List<Pick> out = new java.util.ArrayList<>(List.of(trim, floor, planks, lamp, rail, rope, steps, bed, store, door));
            farms.values().forEach(f -> {
                f.rows().forEach(r -> {
                    out.add(r.soil());
                    out.add(r.crop());
                });
                f.glow().ifPresent(out::add);
            });
            return out;
        }
    }

    /** A bridge's sides: Farmer's Delight's rope fence, a spruce fence without it. */
    static final Pick ROPE = new Pick(ResourceLocation.parse("farmersdelight:rope_fence"), Optional.empty(),
            Optional.of(ResourceLocation.parse("minecraft:spruce_fence")));

    /** A room's door where the kit names none. */
    static final Pick DOOR = Pick.of("minecraft:spruce_door");

    /** The plain kit when no data is loaded at all: the layer's look in vanilla deepslate and spruce. */
    static final Kit PLAIN = new Kit(Pick.of("minecraft:deepslate_bricks"), Pick.of("minecraft:deepslate_tiles"),
            Pick.of("minecraft:spruce_planks"), Pick.of("minecraft:lantern"), Pick.of("minecraft:spruce_fence"), ROPE,
            Pick.of("minecraft:cobbled_deepslate_stairs"), Pick.of("minecraft:brown_bed"), Pick.of("minecraft:barrel"), DOOR,
            Map.of(DEFAULT, new Farm(List.of(new Row(Pick.of("minecraft:podzol"), Pick.of("minecraft:brown_mushroom"))), Optional.empty())));

    private static volatile Map<String, Kit> kits = Map.of();

    private static final SimpleJsonResourceReloadListener FILES = new SimpleJsonResourceReloadListener(new com.google.gson.Gson(), FOLDER) {
        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<String, Kit> next = new LinkedHashMap<>();
            files.forEach((rl, json) -> Kit.CODEC.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(e -> LOG.error("Cavern kit {} skipped: {}", rl, e))
                    .ifPresent(k -> next.put(rl.getPath(), k)));
            kits = Map.copyOf(next);
            LOG.info("Cavern towns: {} kits", next.size());
        }
    };

    private CavernKit() {
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent e) {
        e.addListener(FILES);
    }

    /** A people's kit, else the {@code default} one, else {@link #PLAIN}. */
    public static Kit of(String people) {
        Map<String, Kit> k = kits;
        return Optional.ofNullable(k.get(people)).or(() -> Optional.ofNullable(k.get(DEFAULT))).orElse(PLAIN);
    }

    /** Every loaded kit by people. */
    public static Map<String, Kit> all() {
        return kits;
    }

    /** A crop grown: every {@code age} at its last stage, any {@code berries} or {@code glowy} on, so a fresh farm reads as tended. */
    static BlockState ripe(BlockState s) {
        for (Property<?> p : s.getProperties()) {
            if (p instanceof IntegerProperty age && p.getName().equals("age")) {
                s = s.setValue(age, age.getPossibleValues().stream().max(Integer::compare).orElse(0));
            } else if (p instanceof BooleanProperty b && (p.getName().equals("berries") || p.getName().equals("glowy"))) {
                s = s.setValue(b, true);
            }
        }
        return s;
    }

    /** A lamp hung from the rock over it, where the block can hang (a lantern). */
    static BlockState hung(BlockState s, boolean hanging) {
        return s.hasProperty(BlockStateProperties.HANGING) ? s.setValue(BlockStateProperties.HANGING, hanging) : s;
    }
}
