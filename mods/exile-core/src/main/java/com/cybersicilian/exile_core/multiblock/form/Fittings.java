package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.PanelHost;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.state.BlockState;

/** Server-owned profiles. Positions are relative to a named part, in plan space. No client data pack required. */
public final class Fittings extends SimpleJsonResourceReloadListener {
    public static final Fittings INSTANCE = new Fittings();
    private volatile Map<ResourceLocation, Profile> profiles = Map.of();
    private Fittings() { super(new Gson(), "exile/fittings"); }

    public record Mount(String role, String part, Direction face, ResourceLocation block) {
        public Direction worldFace(int rotation) {
            Direction d = face;
            if (d.getAxis().isHorizontal()) for (int i = 0; i < Math.floorMod(rotation, 4); i++) d = d.getClockWise();
            return d;
        }
        public boolean matches(BlockState state) {
            return !state.isAir() && BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(block);
        }
    }

    public record Connection(String part, MachinePanel.Link link) {}

    public record Profile(String instrument, int gauge, Set<String> accepts, List<Mount> mounts, StrokeTrack stroke,
                          List<Connection> ports, Set<String> serviceOnly) {
        public Profile(String instrument, int gauge, Set<String> accepts, List<Mount> mounts, StrokeTrack stroke,
                       List<Connection> ports) {
            this(instrument, gauge, accepts, mounts, stroke, ports, Set.of());
        }

        /** Some upgrades work only at the eye of a complete service assembly. */
        public boolean acceptsLoose(String kind) { return accepts(kind) && !serviceOnly.contains(kind); }

        static final Profile EMPTY = new Profile("", 0, Set.of(), List.of(), StrokeTrack.NONE, List.of());
        public boolean accepts(String kind) { return accepts.isEmpty() || accepts.contains(kind); }
    }

    public record Site(Mount mount, BlockPos base, BlockPos at, Direction face) {}

    /** Kept controllers read the family rules even when their flexible shell has no named layout. */
    public static Profile family(String name) {
        return INSTANCE.profiles.getOrDefault(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name), Profile.EMPTY);
    }

    public static Profile of(FormedMachine m) {
        var id = m.definition();
        var group = m.spec().group();
        var family = group.isEmpty() ? id : ResourceLocation.fromNamespaceAndPath(id.getNamespace(), group);
        var profiles = INSTANCE.profiles;
        return profiles.getOrDefault(id, profiles.getOrDefault(family, Profile.EMPTY));
    }

    /** A blocked port stays at the same place. Never silently switch an outlet to another inventory. */
    public static Optional<Site> site(FormedMachine m, Mount mount) {
        if (!(m instanceof FormedMasterBlockEntity master)) return locate(m, mount);
        var profile = of(m);
        if (master.mountProfile != profile) {
            master.mountProfile = profile;
            master.sites.clear();
        }
        return master.sites.computeIfAbsent(mount, key -> locate(m, key));
    }

    private static Optional<Site> locate(FormedMachine m, Mount mount) {
        var face = mount.worldFace(m.rotation());
        var layout = m.layout();
        var axis = face.getAxis();
        int sign = face.getAxisDirection().getStep();
        int edge = Integer.MIN_VALUE;
        for (var c : layout.cells()) edge = Math.max(edge, sign * axis.choose(c.dx(), c.dy(), c.dz()));
        for (var c : layout.kept()) edge = Math.max(edge, sign * axis.choose(c.dx(), c.dy(), c.dz()));
        for (var c : layout.interior()) edge = Math.max(edge, sign * axis.choose(c.dx(), c.dy(), c.dz()));
        for (FormLayout.PartCell cell : layout.cellsOf(mount.part())) {
            if (sign * axis.choose(cell.dx(), cell.dy(), cell.dz()) != edge) continue;
            var at = m.worldPos(cell).relative(face);
            var delta = at.subtract(m.controllerPos());
            if (layout.partAt(delta.getX(), delta.getY(), delta.getZ()).isPresent()) continue;
            if (layout.kept().stream().anyMatch(k -> m.worldPos(k).equals(at))) continue;
            return Optional.of(new Site(mount, m.worldPos(cell), at, face));
        }
        return Optional.empty();
    }

    public static Optional<Site> port(FormedMachine m, String role) {
        for (Mount mount : of(m).mounts()) if (mount.role().equals(role)) return site(m, mount);
        return Optional.empty();
    }

    public static Optional<Site> fitted(FormedMachine m, String role) {
        return port(m, role).filter(s -> m.level().isLoaded(s.at()) && s.mount().matches(m.level().getBlockState(s.at())));
    }

    public static MachinePanel.State required(FormedMachine m, String role, String reason) {
        var state = MachinePanel.State.of(MachinePanel.Kind.BLOCKED, net.minecraft.network.chat.Component.translatable(reason));
        return of(m).mounts().stream().filter(a -> a.role().equals(role)).findFirst().flatMap(a -> site(m, a))
                .map(s -> state.pointing(s.at(), new ItemStack(BuiltInRegistries.BLOCK.get(s.mount().block())))).orElse(state);
    }

    public static boolean held(ItemStack stack) {
        return stack.getItem() instanceof net.minecraft.world.item.BlockItem block
                && INSTANCE.blocks.contains(BuiltInRegistries.BLOCK.getKey(block.getBlock()));
    }

    private volatile Set<ResourceLocation> blocks = Set.of();

    /** The same part coordinates drive the build guide, interaction and working animation. */
    public static void preview(FormedMachine m, ServerPlayer who) {
        preview(m, who, ItemStack.EMPTY);
    }

    public static void preview(FormedMachine m, ServerPlayer who, ItemStack filter) {
        for (Mount mount : of(m).mounts()) site(m, mount).ifPresent(s -> {
            if (!m.level().isLoaded(s.at())) return;
            var state = m.level().getBlockState(s.at());
            ItemStack icon = new ItemStack(BuiltInRegistries.BLOCK.get(mount.block()));
            if (icon.isEmpty() || (!filter.isEmpty() && !filter.is(icon.getItem()))) return;
            if (mount.matches(state)) Cue.mark(who, s.at());
            else if (state.canBeReplaced()) Cue.want(who, s.at(), icon);
            else Cue.no(who, s.at(), com.cybersicilian.exile_core.cue.Why.PLACE, icon);
        });
    }

    /** A production pulse is also the animation clock for event-driven hosts with no ticking panel source. */
    public static void produced(PanelHost host) {
        if (host instanceof FormedMachine m && m.level() instanceof ServerLevel level)
            m.data().putLong("work_motion_until", level.getGameTime() + 20);
        completed(host);
    }

    /** Tune a note block to hear a completed job or the onset of a fault. */
    public static void completed(PanelHost host) {
        if (!(host.level() instanceof ServerLevel level)) return;
        BlockPos at;
        if (host instanceof FormedMachine m) {
            if (m instanceof FormedMasterBlockEntity master && master.knownLayout().isEmpty()) return;
            var site = fitted(m, "chime").orElse(null);
            if (site == null) return;
            at = site.at();
        } else at = host.controllerPos().above();
        if (!level.isLoaded(at) || !level.getBlockState(at).hasProperty(NoteBlock.NOTE)) return;
        long now = level.getGameTime();
        if (host.data().contains("last_chime") && now - host.data().getLong("last_chime") < 20) return;
        host.data().putLong("last_chime", now);
        level.blockEvent(at, level.getBlockState(at).getBlock(), 0, 0);
    }

    /** A recipe event from another mod. Leave timing and add-on discovery to its controller. */
    public static void completed(ServerLevel level, net.minecraft.world.level.block.entity.BlockEntity be) {
        BlockPos at = be.getBlockPos().above();
        if (!level.isLoaded(at) || !level.getBlockState(at).hasProperty(NoteBlock.NOTE)) return;
        var tag = be.getPersistentData();
        long now = level.getGameTime();
        if (tag.contains("exile_core:last_chime") && now - tag.getLong("exile_core:last_chime") < 20) return;
        tag.putLong("exile_core:last_chime", now);
        level.blockEvent(at, level.getBlockState(at).getBlock(), 0, 0);
    }

    /** Comparator at the designated part reads the dial, elsewhere the status. No room scan on a redstone query. */
    public static int signal(FormedMasterBlockEntity m, BlockPos at) {
        var profile = of(m);
        if (profile == Profile.EMPTY || m.knownLayout().isEmpty()) return 0;
        if (FormService.partAt(m, at).equals(profile.instrument())) {
            var plate = MachinePlates.of(m.data()).orElse(null);
            if (plate != null && profile.gauge() < plate.gauges().size())
                return Math.clamp(Math.round(15 * plate.gauges().get(profile.gauge()).share()), 0, 15);
        }
        return status(m.body().state());
    }

    static int status(MachinePanel.Kind kind) {
        return switch (kind) {
            case IDLE -> 1;
            case WORKING -> 5;
            case STARVED -> 9;
            case BLOCKED -> 12;
            case HOT -> 15;
        };
    }

    /** Changes only. Notify the places with comparators, not every face of a large reactor each tick. */
    static void refresh(FormedMasterBlockEntity m) {
        var profile = of(m);
        if (profile == Profile.EMPTY || m.knownLayout().isEmpty()) return;
        var plate = MachinePlates.of(m.data()).orElse(null);
        int dial = plate != null && profile.gauge() < plate.gauges().size()
                ? Math.clamp(Math.round(15 * plate.gauges().get(profile.gauge()).share()), 0, 15) : 0;
        int value = status(m.body().state()) * 16 + dial;
        if (m.lastReading == value && m.lastProfile == profile) return;
        if (m.lastReading >= 0 && m.lastReading / 16 != value / 16 && value / 16 >= 9) {
            long before = m.data().getLong("last_chime");
            completed(m);
            if (before != m.data().getLong("last_chime")) m.changed();
        }
        boolean statusChanged = m.lastReading < 0 || m.lastReading / 16 != value / 16 || m.lastProfile != profile;
        m.lastReading = value;
        m.lastProfile = profile;
        for (var cell : statusChanged ? m.layout().cells() : m.layout().cellsOf(profile.instrument())) {
            var at = m.worldPos(cell);
            if (m.level().isLoaded(at)) m.level().updateNeighbourForOutputSignal(at, m.getBlockState().getBlock());
        }
    }

    static Profile parse(JsonObject o) {
        Set<String> accepts = new HashSet<>();
        if (o.has("accepts")) for (var e : o.getAsJsonArray("accepts")) accepts.add(e.getAsString());
        Set<String> serviceOnly = new HashSet<>();
        if (o.has("service_only")) for (var e : o.getAsJsonArray("service_only")) {
            String kind = e.getAsString();
            if (!accepts.contains(kind) || kind.isBlank() || kind.equals("extender") || !serviceOnly.add(kind))
                throw new IllegalArgumentException("Invalid service-only upgrade " + kind);
        }
        List<Mount> mounts = new ArrayList<>();
        if (o.has("mounts")) for (var e : o.getAsJsonArray("mounts")) {
            var a = e.getAsJsonObject();
            String role = GsonHelper.getAsString(a, "role");
            if (!Set.of("chime", "patient", "deliver", "dispatch", "laser", "acid", "brake", "release", "gutter", "exhaust").contains(role)
                    || mounts.stream().anyMatch(m -> m.role().equals(role))) throw new IllegalArgumentException("Invalid role " + role);
            mounts.add(new Mount(role, GsonHelper.getAsString(a,"part"),
                    Objects.requireNonNull(Direction.byName(GsonHelper.getAsString(a,"face"))),
                    ResourceLocation.parse(GsonHelper.getAsString(a,"block"))));
        }
        List<Connection> ports = new ArrayList<>();
        if (o.has("ports")) for (var row : o.getAsJsonObject("ports").entrySet()) {
            for (var role : row.getValue().getAsJsonArray()) {
                var link = MachinePanel.Link.valueOf(role.getAsString().toUpperCase(java.util.Locale.ROOT));
                var connection = new Connection(row.getKey(), link);
                if (ports.contains(connection)) throw new IllegalArgumentException("Duplicate port " + connection);
                ports.add(connection);
            }
        }
        int gauge = GsonHelper.getAsInt(o, "gauge", 0);
        if (gauge < 0 || gauge >= MachinePlates.MAX_GAUGES) throw new IllegalArgumentException("Invalid instrument");
        var stroke = GsonHelper.getAsJsonArray(o, "stroke", new com.google.gson.JsonArray());
        int[] keys = new int[stroke.size()];
        for (int i = 0; i < keys.length; i++) keys[i] = stroke.get(i).getAsBigDecimal().intValueExact();
        return new Profile(GsonHelper.getAsString(o, "instrument"), gauge, Set.copyOf(accepts), List.copyOf(mounts),
                StrokeTrack.of(keys), List.copyOf(ports), Set.copyOf(serviceOnly));
    }

    @Override protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Profile> next = new HashMap<>();
        new TreeMap<>(files).forEach((file,json) -> {
            if (!json.isJsonObject()) {
                ExileCore.LOGGER.error("Expected fitting profiles in {}", file);
                return;
            }
            json.getAsJsonObject().entrySet().forEach(row -> {
                try { next.put(ResourceLocation.parse(row.getKey()), parse(row.getValue().getAsJsonObject())); }
                catch (RuntimeException ex) { ExileCore.LOGGER.error("Invalid fitting {} in {}", row.getKey(), file, ex); }
            });
        });
        profiles = Map.copyOf(next);
        blocks = next.values().stream().flatMap(p -> p.mounts().stream()).map(Mount::block)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }
}
