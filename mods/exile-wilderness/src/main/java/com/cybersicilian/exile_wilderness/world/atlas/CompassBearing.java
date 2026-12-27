package com.cybersicilian.exile_wilderness.world.atlas;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.skills.NavigationPerks;
import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.world.DepositConfig;
import com.cybersicilian.exile_wilderness.world.places.Places;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.cybersicilian.exile_wilderness.world.rings.RingLayout;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A brass compass takes one bearing. The full ore overlay still belongs to the theodolite. */
public record CompassBearing(int choice) implements CustomPacketPayload {
    private static final Type<CompassBearing> TYPE = new Type<>(ExileWilderness.id("compass_bearing"));
    private static final StreamCodec<ByteBuf, CompassBearing> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, CompassBearing::choice, CompassBearing::new);
    private static final String ISSUED = "exile_wilderness_brass_compass";
    private static final int MAX_PROBES = 16;
    private static final int DURATION = 20 * 60 * 20;

    /** Only early deposit names and guaranteed surface biomes. Cave maps keep their own job. */
    public enum Target {
        LEAD("lead", "tfmg:lead_ore"),
        SILVER("silver", "immersiveengineering:ore_silver"),
        GOLD("gold", "minecraft:gold_ore"),
        TIN("tin", "exile_wilderness:cassiterite_ore"),
        ZINC("zinc", "create:zinc_ore"),
        DISSONANCE("exile_frontier:dissonance", "minecraft:amethyst_cluster"),
        SWAMP("minecraft:swamp", "minecraft:lily_pad"),
        TAIGA("minecraft:taiga", "minecraft:spruce_sapling"),
        DARK_FOREST("minecraft:dark_forest", "minecraft:dark_oak_sapling"),
        HEATHMOOR("exile_wilderness:heathmoor", "minecraft:fern");

        final String id;
        public final ResourceLocation icon;

        Target(String id, String icon) {
            this.id = id;
            this.icon = ResourceLocation.parse(icon);
        }

        public boolean ore() { return !id.contains(":"); }

        public Component label() {
            return ore() ? text(id) : Component.translatable(ResourceLocation.parse(id).toLanguageKey("biome"));
        }
    }

    public static Component text(String key, Object... args) {
        return Component.translatable("exile_wilderness.compass." + key, args);
    }

    @Override
    public Type<CompassBearing> type() { return TYPE; }

    static void init(IEventBus modBus) {
        Acts.listen(CompassBearing::issue);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) issue(p, Acts.of(p));
        });
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional()
                .playToServer(TYPE, CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer p) msg.take(p);
                })));
    }

    /** The act supplies the instrument, including on older saves. A crafted one works just as well. */
    private static void issue(ServerPlayer p, int act) {
        if (NicheActs.real(p) && !p.isSpectator()) supply(p, act);
    }

    static void supply(ServerPlayer p, int act) {
        if (act < 2) return;
        CompoundTag data = p.getPersistentData();
        CompoundTag kept = data.getCompound(Player.PERSISTED_NBT_TAG);
        if (kept.getBoolean(ISSUED)) return;
        var compass = Survey.BRASS_COMPASS.get();
        boolean dropped = false;
        if (!p.getInventory().hasAnyMatching(stack -> stack.is(compass))) {
            ItemStack gift = new ItemStack(compass);
            if (p.getInventory().getFreeSlot() < 0) {
                var item = p.drop(gift, false);
                if (item == null) return;
                item.setTarget(p.getUUID());
                dropped = true;
            } else {
                p.getInventory().placeItemBackInInventory(gift);
            }
        }
        kept.putBoolean(ISSUED, true);
        data.put(Player.PERSISTED_NBT_TAG, kept);
        Cue.show(p, dropped ? p.position() : Cue.hands(p), new ItemStack(compass));
    }

    private void take(ServerPlayer p) {
        var compass = Survey.BRASS_COMPASS.get();
        if (choice < 0 || choice >= Target.values().length || !NicheActs.real(p) || p.isSpectator()
                || !p.isAlive() || !p.isHolding(compass) || p.getCooldowns().isOnCooldown(compass)) return;
        p.getCooldowns().addCooldown(compass, 40);
        ServerLevel level = p.serverLevel();
        if (level.dimension() != Level.OVERWORLD) {
            Cue.no(p, Why.PLACE);
            return;
        }
        Target target = Target.values()[choice];
        Optional<Reading> reading = find(level, p.blockPosition(), target);
        if (reading.isEmpty()) {
            Cue.no(p, Why.EMPTY);
            return;
        }
        Reading hit = reading.get();
        int distance = (int) Math.round(Math.sqrt(distanceSquared(p.blockPosition(), hit.at())));
        NavigationPerks.lead(p, hit.at(), DURATION);
        Component direction = distance < 4 ? text("here") : text("follow", distance);
        Cue.read(p, List.of(target.ore()
                ? text("ground", target.label(), direction, hit.deposit().minY(), hit.deposit().maxY())
                : text("biome", target.label(), direction)));
    }

    record Reading(BlockPos at, DepositConfig deposit) {}

    static Optional<Reading> find(ServerLevel level, BlockPos from, Target target) {
        Geography geo = Places.of(level);
        if (geo == null || !(level.getChunkSource().getGenerator().getBiomeSource() instanceof RingBiomeSource source)
                || source.layout() == null) return Optional.empty();
        RingLayout layout = source.layout();
        if (!target.ore()) {
            ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, ResourceLocation.parse(target.id));
            return surface(level, geo, source, from, layout.anchorProbes(key), b -> b.is(key))
                    .map(at -> new Reading(at, null));
        }
        if (!layout.rock().on()) return Optional.empty();
        for (var deposit : SurveyReadings.deposits(level.registryAccess())) {
            if (!target.id.equals(deposit.ore()) || !(deposit.feature().feature().value().config() instanceof DepositConfig cfg)) continue;
            List<BlockPos> centres = new ArrayList<>();
            for (int i = 0; i < layout.ringCount(); i++) {
                for (long cell : layout.cellsInRing(i)) {
                    double[] c = layout.centre(cell);
                    int x = (int) c[0], z = (int) c[1];
                    if (layout.boundarySea(x, z)) continue;
                    var rock = layout.rock().of(layout, layout.cellAt(x, z));
                    if (deposit.allows(layout, rock.id(), x, z)) centres.add(new BlockPos(x, 0, z));
                }
            }
            return surface(level, geo, source, from, centres, b -> b.value().getGenerationSettings().hasFeature(deposit.feature()))
                    .map(at -> new Reading(at, cfg));
        }
        return Optional.empty();
    }

    /** Check the closest samples against the surface without loading chunks or searching blocks. */
    private static Optional<BlockPos> surface(ServerLevel level, Geography geo, RingBiomeSource source, BlockPos from,
                                               List<BlockPos> sites, Predicate<Holder<Biome>> accepts) {
        var sampler = level.getChunkSource().randomState().sampler();
        return sites.stream().filter(pos -> level.getWorldBorder().isWithinBounds(pos))
                .sorted(Comparator.comparingDouble(pos -> distanceSquared(from, pos))).limit(MAX_PROBES)
                .filter(pos -> !geo.terrain().ground(pos.getX(), pos.getZ()).water())
                .filter(pos -> {
                    int x = pos.getX(), z = pos.getZ(), y = geo.terrain().height(x, z);
                    return accepts.test(source.getNoiseBiome(x >> 2, y >> 2, z >> 2, sampler));
                }).findFirst();
    }

    private static double distanceSquared(BlockPos from, BlockPos to) {
        double x = to.getX() - from.getX(), z = to.getZ() - from.getZ();
        return x * x + z * z;
    }
}
