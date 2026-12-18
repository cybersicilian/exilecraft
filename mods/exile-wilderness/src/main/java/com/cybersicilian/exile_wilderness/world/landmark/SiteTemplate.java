package com.cybersicilian.exile_wilderness.world.landmark;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A compiled site (docs/wayworks.md) laid through a {@link Placer}: a structure template for its blocks and, beside
 * it, a list of marks for what the host places itself (a chest with its loot, a creature, a block of another mod).
 * A hand builder that wants a compiled place inside its own frame uses this, where a whole structure of its own would
 * use the template pieces: the Placer clips to the chunk, turns the place to its facing, and passes every block
 * through the pack's rewrites and finds as it does a hand-laid one.
 *
 * <p>Both files are the mod's own resources: {@code data/<namespace>/structure/<path>.nbt} and
 * {@code data/<namespace>/wayworks/<name>.json} ({@code size}, {@code centre}: the template cell that stands on the
 * Placer's origin, {@code marks}, each a {@code kind}, a place {@code at} from that origin and, for some, a
 * {@code facing}, and {@code fallbacks}: for a block of an optional mod, the block laid in its place where that mod is
 * absent). Read once and kept.
 */
public final class SiteTemplate {
    /** A mark: where the host puts something of its own. {@code facing} is local, null where the mark has none. */
    public record Mark(String kind, int x, int y, int z, Direction facing) {
    }

    private record Cell(int x, int y, int z, BlockState state) {
    }

    private record Plan(int[] size, int[] centre, List<RawMark> marks, Map<String, String> fallbacks) {
    }

    private record RawMark(String kind, int[] at, String facing) {
    }

    private static final Map<ResourceLocation, SiteTemplate> LOADED = new ConcurrentHashMap<>();

    private final List<Cell> cells = new ArrayList<>();
    private final List<Mark> marks = new ArrayList<>();
    private final int[] low = new int[3], high = new int[3];

    private SiteTemplate(ResourceLocation template, ResourceLocation plan) {
        Plan read;
        try (InputStream in = open("wayworks/" + plan.getPath() + ".json", plan)) {
            read = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), Plan.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        for (RawMark m : read.marks()) {
            marks.add(new Mark(m.kind(), m.at()[0], m.at()[1], m.at()[2], m.facing() == null ? null : Direction.byName(m.facing())));
        }
        CompoundTag tag;
        try (InputStream in = open("structure/" + template.getPath() + ".nbt", template)) {
            tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<BlockState> palette = new ArrayList<>();
        for (Tag entry : tag.getList("palette", Tag.TAG_COMPOUND)) {
            CompoundTag state = (CompoundTag) entry;
            String standIn = read.fallbacks() == null ? null : read.fallbacks().get(state.getString("Name"));
            if (standIn != null && !BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(state.getString("Name")))) {
                state = state.copy();       // its mod is not here: the stand-in, with what properties the two share
                state.putString("Name", standIn);
            }
            palette.add(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), state));
        }
        int[] c = read.centre();
        for (Tag block : tag.getList("blocks", Tag.TAG_COMPOUND)) {
            ListTag pos = ((CompoundTag) block).getList("pos", Tag.TAG_INT);
            cells.add(new Cell(pos.getInt(0) - c[0], pos.getInt(1) - c[1], pos.getInt(2) - c[2],
                    palette.get(((CompoundTag) block).getInt("state"))));
        }
        for (int i = 0; i < 3; i++) {
            low[i] = -c[i];
            high[i] = read.size()[i] - 1 - c[i];
        }
    }

    private static InputStream open(String path, ResourceLocation id) throws IOException {
        String file = "/data/" + id.getNamespace() + "/" + path;
        InputStream in = SiteTemplate.class.getResourceAsStream(file);
        if (in == null) {
            throw new IOException("No compiled site at " + file);
        }
        return in;
    }

    /** The compiled site {@code structure/<template>.nbt} with its marks {@code wayworks/<plan>.json}. */
    public static SiteTemplate of(ResourceLocation template, ResourceLocation plan) {
        return LOADED.computeIfAbsent(template, t -> new SiteTemplate(t, plan));
    }

    /** Whether any of it falls in the chunk being built. */
    public boolean touches(Placer pl) {
        return pl.touches(low[0], low[2], high[0], high[2]);
    }

    /** A column of the site's floor: a block of the template's lowest course. */
    public interface Column {
        void at(int x, int z);
    }

    /** Every column the site has a floor block in (its lowest course): where a host that carries its own ground lays it. */
    public void floor(Column column) {
        for (Cell cell : cells) {
            if (cell.y() == 0 && !cell.state().isAir()) {
                column.at(cell.x(), cell.z());
            }
        }
    }

    /** From the origin to its highest block. */
    public int height() {
        return high[1];
    }

    public List<Mark> marks() {
        return marks;
    }

    /** Lays every block that falls in the Placer's chunk, the template's centre on the Placer's origin. */
    public void lay(Placer pl) {
        Rotation turn = switch (pl.turn(Direction.SOUTH)) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        for (Cell cell : cells) {
            pl.set(cell.x(), cell.y(), cell.z(), cell.state().rotate(turn));
        }
    }
}
