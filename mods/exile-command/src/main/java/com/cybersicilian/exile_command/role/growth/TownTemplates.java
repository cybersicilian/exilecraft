package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * A town's own templates (#3188, call 1 of docs/plans/command-post-rts.md phase 7, default (c)): from the post's view
 * a commander boxes a building players raised on the town's ground, and the town keeps a copy it can stamp again
 * beside the pack's catalogue ({@link Stamps}). The capture takes blocks only (no inventories, no entities), saved as a
 * structure under {@code exile_command:captured/...} in the world's generated structures, and a one-stage blueprint
 * kept here; {@link Blueprints#get} finds it, so the builders raise a copy as they raise any template.
 */
public final class TownTemplates extends SavedData {
    private static final String NAME = "exile_command_town_templates";
    /** The folder captured blueprints and their structures live under. */
    public static final String FOLDER = "captured/";
    /** The widest and tallest box a capture takes. */
    public static final int MOST_SIDE = 32, MOST_HEIGHT = 24;
    /** The most templates one town keeps. */
    public static final int MOST_PER_TOWN = 16;

    /** The folder commissioned blueprints live under (docs/commissions.md); their structures are Wayworks' own files. */
    public static final String COMMISSIONED = "commissioned/";

    /**
     * One kept template: the town it belongs to and its blueprint. A commissioned one also keeps what it was planned
     * as (its kind, the trades it houses, its work spot), so it is the same building after a restart.
     */
    public record Kept(UUID town, Blueprint blueprint, String kind) {
        Kept(UUID town, Blueprint blueprint) {
            this(town, blueprint, "");
        }

        boolean commissioned() {
            return !kind.isEmpty();
        }
    }

    private final Map<ResourceLocation, Kept> kept = new LinkedHashMap<>();

    public static TownTemplates get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(TownTemplates::new, TownTemplates::load, null), NAME);
    }

    /** A captured blueprint by id, for {@link Blueprints#get}; empty off the server or for any other id. */
    static Optional<Blueprint> find(ResourceLocation id) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !id.getNamespace().equals(ExileCommand.MODID)
                || !(id.getPath().startsWith(FOLDER) || id.getPath().startsWith(COMMISSIONED))) return Optional.empty();
        return Optional.ofNullable(get(server.overworld()).kept.get(id)).map(Kept::blueprint);
    }

    /** The town's captured templates, oldest first: what its tray offers. A commissioned building is planned for one outline and is not offered again. */
    public List<Blueprint> of(UUID town) {
        List<Blueprint> out = new ArrayList<>();
        for (Kept k : kept.values()) if (k.town().equals(town) && !k.commissioned()) out.add(k.blueprint());
        return out;
    }

    /** What a commissioned blueprint was planned as ("smithy"); "" for any other id. */
    public String kind(ResourceLocation id) {
        Kept k = kept.get(id);
        return k == null ? "" : k.kind();
    }

    /**
     * Keeps a building Wayworks planned for this town (docs/commissions.md): a one-stage blueprint over the planner's
     * structure, housing {@code trades}, with a work point at {@code work} (plan coordinates) so the builders fit the
     * trade's station and crates there ({@link Fittings}).
     */
    public Blueprint commission(UUID town, ResourceLocation structure, BlockPos size, int act, String kind, List<String> trades, Optional<BlockPos> work) {
        ResourceLocation id = ExileCommand.id(COMMISSIONED + town.toString().substring(0, 8) + "_" + kept.size());
        Blueprint bp = commissioned(id, structure, size, act, trades, work);
        kept.put(id, new Kept(town, bp, kind));
        setDirty();
        return bp;
    }

    /** A planned building's bottom layer is its floor, which replaces the topsoil, as a capture's does. */
    static final int GROUND = -1;

    static Blueprint commissioned(ResourceLocation id, ResourceLocation structure, BlockPos size, int act, List<String> trades, Optional<BlockPos> work) {
        List<Blueprint.Point> points = work.map(w -> List.of(new Blueprint.Point("work", w, ""))).orElse(List.of());
        Blueprint.Stage stage = new Blueprint.Stage(0, act, structure, size, 0, GROUND, 0, Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), points);
        Blueprint.Variant v = new Blueprint.Variant("commissioned", 0, Set.of(), List.of(stage));
        return new Blueprint(id, "commissioned", "workshop", 0, List.copyOf(trades), Set.of("commissioned"), List.of(v), "", "");
    }

    /**
     * Captures the building boxed between ground spots {@code a} and {@code b} (the open blocks over the ground at two
     * opposite corners): its floor is the layer under the lower spot, its top the highest block in the box. Empty when
     * the box leaves the town's ground, is too big, holds nothing, or the town keeps its most already.
     */
    public Optional<Blueprint> capture(ServerLevel level, CommonsTowns.View town, BlockPos a, BlockPos b, int act) {
        int x0 = Math.min(a.getX(), b.getX()), z0 = Math.min(a.getZ(), b.getZ());
        int x1 = Math.max(a.getX(), b.getX()), z1 = Math.max(a.getZ(), b.getZ());
        if (x1 - x0 + 1 > MOST_SIDE || z1 - z0 + 1 > MOST_SIDE || of(town.id()).size() >= MOST_PER_TOWN) return Optional.empty();
        if (!town.contains(x0, z0) || !town.contains(x1, z1) || !town.contains(x0, z1) || !town.contains(x1, z0)) return Optional.empty();
        int y0 = Math.min(a.getY(), b.getY()) - 1, top = y0;
        for (BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y0 + MOST_HEIGHT - 1, z1)) {
            if (!level.isLoaded(p)) return Optional.empty();
            if (!level.getBlockState(p).isAir()) top = Math.max(top, p.getY());
        }
        if (top <= y0) return Optional.empty();   // only a floor: nothing raised on it
        Vec3i size = new Vec3i(x1 - x0 + 1, top - y0 + 1, z1 - z0 + 1);
        ResourceLocation id = ExileCommand.id(FOLDER + town.id().toString().substring(0, 8) + "_" + kept.size());
        StructureTemplate t = level.getStructureManager().getOrCreate(id);
        t.fillFromWorld(level, new BlockPos(x0, y0, z0), size, false, Blocks.STRUCTURE_VOID);
        t.load(level.holderLookup(Registries.BLOCK), blocksOnly(t.save(new CompoundTag())));
        level.getStructureManager().save(id);
        Blueprint bp = blueprint(id, BlockPos.containing(size.getX(), size.getY(), size.getZ()), act);
        kept.put(id, new Kept(town.id(), bp));
        setDirty();
        return Optional.of(bp);
    }

    /** A capture's structure without its block entities' contents: the copy is the building, not what was in it. */
    static CompoundTag blocksOnly(CompoundTag nbt) {
        ListTag blocks = nbt.getList("blocks", Tag.TAG_COMPOUND);
        for (Tag t : blocks) ((CompoundTag) t).remove("nbt");
        nbt.remove("entities");
        nbt.put("entities", new ListTag());
        return nbt;
    }

    /** The one-stage blueprint a capture is stamped from: the floor replaces the topsoil, as the pack's stamps do. */
    static Blueprint blueprint(ResourceLocation id, BlockPos size, int act) {
        Blueprint.Stage stage = new Blueprint.Stage(0, act, id, size, 0, -1, 0, Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), List.of());
        Blueprint.Variant v = new Blueprint.Variant("captured", 0, Set.of(), List.of(stage));
        return new Blueprint(id, "captured", "residential", 0, List.of(), Set.of("captured"), List.of(v), "", "");
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Kept k : kept.values()) {
            Blueprint.Stage s = k.blueprint().variants().get(0).stages().get(0);
            CompoundTag c = new CompoundTag();
            c.putString("id", k.blueprint().id().toString());
            c.putUUID("town", k.town());
            c.put("size", NbtUtils.writeBlockPos(s.size()));
            c.putInt("act", s.act());
            if (k.commissioned()) {
                c.putString("kind", k.kind());
                c.putString("structure", s.structure().toString());
                ListTag trades = new ListTag();
                for (String t : k.blueprint().trades()) trades.add(net.minecraft.nbt.StringTag.valueOf(t));
                c.put("trades", trades);
                s.points().stream().findFirst().ifPresent(p -> c.put("work", NbtUtils.writeBlockPos(p.pos())));
            }
            list.add(c);
        }
        tag.put("templates", list);
        return tag;
    }

    private static TownTemplates load(CompoundTag tag, HolderLookup.Provider registries) {
        TownTemplates out = new TownTemplates();
        for (Tag t : tag.getList("templates", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ResourceLocation id = ResourceLocation.tryParse(c.getString("id"));
            Optional<BlockPos> size = NbtUtils.readBlockPos(c, "size");
            if (id == null || size.isEmpty()) continue;
            ResourceLocation structure = ResourceLocation.tryParse(c.getString("structure"));
            if (c.contains("kind") && structure != null) {
                List<String> trades = new ArrayList<>();
                for (Tag tr : c.getList("trades", Tag.TAG_STRING)) trades.add(tr.getAsString());
                out.kept.put(id, new Kept(c.getUUID("town"),
                        commissioned(id, structure, size.get(), c.getInt("act"), trades, NbtUtils.readBlockPos(c, "work")), c.getString("kind")));
                continue;
            }
            out.kept.put(id, new Kept(c.getUUID("town"), blueprint(id, size.get(), c.getInt("act"))));
        }
        return out;
    }
}
