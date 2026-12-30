package com.cybersicilian.exile_wilderness.world.atlas;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.sense.Fidelity;
import com.cybersicilian.exile.rules.survey.MapSheets;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.NavigationPerks;
import com.cybersicilian.exile_core.skills.Senses;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Ink belongs to the book. Copying the book copies its pins, without linking later edits or changing shared sheets. */
public record AtlasPin(String dimension, int x, int z, String name, int radius) {
    public AtlasPin(String dimension, int x, int z, String name) {
        this(dimension, x, z, name, 0);
    }

    public enum Action { SAVE, SHARE, WITHDRAW, PING }

    private static final int MAX_RADIUS = 32;

    /** Largest horizontal error in blocks at the existing Navigation milestones. */
    public static int accuracy(int level) {
        return level >= Fidelity.LODESTONE ? 0 : level >= Fidelity.NEAR_FAR ? 4
                : level >= Fidelity.STEADY ? 8 : level >= Fidelity.WAYMARKS ? 16 : MAX_RADIUS;
    }

    /** Quantize once, on the server. The furthest corner of the odd-width cell is inside the stated radius.
     * Only the estimate is stored. Repeating a reading cannot average the error away. */
    public AtlasPin estimate(int level) {
        int error = accuracy(level);
        int half = (int) (error / Math.sqrt(2));
        int width = half * 2 + 1;
        int ax = Math.floorDiv(x, width) * width + half;
        int az = Math.floorDiv(z, width) * width + half;
        return new AtlasPin(dimension, ax, az, name, error);
    }

    public boolean sameSpot(AtlasPin other) {
        return x == other.x && z == other.z && dimension.equals(other.dimension);
    }

    private AtlasPin named(String next) { return new AtlasPin(dimension, x, z, next, radius); }

    public static final int LIMIT = 64, LENGTH = 32;
    static final Codec<AtlasPin> PIN = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("dimension").forGetter(AtlasPin::dimension),
            Codec.INT.fieldOf("x").forGetter(AtlasPin::x),
            Codec.INT.fieldOf("z").forGetter(AtlasPin::z),
            Codec.string(1, LENGTH).fieldOf("name").forGetter(AtlasPin::name),
            Codec.intRange(0, MAX_RADIUS).optionalFieldOf("radius", 0).forGetter(AtlasPin::radius)).apply(i, AtlasPin::new));
    static final Codec<List<AtlasPin>> CODEC = PIN.listOf(0, LIMIT);
    static final StreamCodec<ByteBuf, AtlasPin> WIRE = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, AtlasPin::dimension,
            ByteBufCodecs.VAR_INT, AtlasPin::x, ByteBufCodecs.VAR_INT, AtlasPin::z,
            ByteBufCodecs.stringUtf8(LENGTH), AtlasPin::name, ByteBufCodecs.VAR_INT, AtlasPin::radius, AtlasPin::new);
    static final StreamCodec<ByteBuf, List<AtlasPin>> STREAM = WIRE.apply(ByteBufCodecs.list(LIMIT));

    public static List<AtlasPin> read(ItemStack atlas) {
        return atlas.getOrDefault(Atlases.PINS.get(), List.of());
    }

    /** All overlapping sheets count, including the first pixel of the north and west edges. Never loads chunks. */
    public static boolean charted(Level level, AtlasContents contents, int x, int z) {
        String dim = level.dimension().location().toString();
        for (var sheet : contents.maps()) {
            if (!sheet.covers(dim, x, z)) continue;
            var data = level.getMapData(new MapId(sheet.id()));
            if (data == null) continue;
            // The client receives centres in the book, not in vanilla's colour patches.
            if (!level.isClientSide && (!data.dimension.equals(level.dimension()) || data.centerX != sheet.x()
                    || data.centerZ != sheet.z() || data.scale != sheet.scale())) continue;
            int px = ((x - sheet.x()) >> sheet.scale()) + 64;
            int pz = ((z - sheet.z()) >> sheet.scale()) + 64;
            if (px >= 0 && px < 128 && pz >= 0 && pz < 128 && MapSheets.drawn(data.colors[px + 128 * pz])) return true;
        }
        return false;
    }

    public static boolean valid(String name) {
        return !name.isBlank() && name.length() <= LENGTH && name.codePoints().noneMatch(c ->
                Character.isISOControl(c) || Character.getType(c) == Character.FORMAT || c == 0xa7);
    }

    /** Empty old name means add, empty new name means erase. A stale edit cannot replace another pin. */
    List<AtlasPin> change(List<AtlasPin> pins, String next) {
        int index = pins.indexOf(this);
        List<AtlasPin> out = new ArrayList<>(pins);
        if (name.isEmpty()) {
            if (pins.size() >= LIMIT || !valid(next) || pins.stream().anyMatch(this::sameSpot)) return pins;
            out.add(named(next));
        } else if (index < 0 || next.equals(name)) {
            return pins;
        } else if (next.isEmpty()) {
            out.remove(index);
        } else if (valid(next)) {
            out.set(index, named(next));
        } else return pins;
        return List.copyOf(out);
    }

    /** Party is the one visible when the player clicked. The server checks it again before sharing. */
    public record Edit(int source, AtlasPin before, String after, Action action, UUID party) implements CustomPacketPayload {
        private static final Type<Edit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "atlas_pin"));
        static final StreamCodec<ByteBuf, Edit> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Edit::source, WIRE, Edit::before,
                ByteBufCodecs.stringUtf8(LENGTH), Edit::after,
                ByteBufCodecs.stringUtf8(12).map(Action::valueOf, Action::name), Edit::action,
                UUIDUtil.STREAM_CODEC, Edit::party, Edit::new);

        public static Edit from(InteractionHand hand, AtlasPin before, String after, Action action, UUID party) {
            return new Edit(hand == null ? -1 : hand.ordinal(), before, after, action, party);
        }

        @Override public Type<Edit> type() { return TYPE; }

        static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("2").playToServer(TYPE, CODEC, (edit, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer p) edit.apply(p);
            }));
        }

        private static void notice(ServerPlayer p, String key) {
            p.displayClientMessage(Component.translatable("screen.exile_wilderness.atlas." + key), true);
        }

        private void apply(ServerPlayer p) {
            if (p.isSpectator() || !p.isAlive() || source < -1 || source >= InteractionHand.values().length
                    || !before.dimension.equals(p.level().dimension().location().toString())) return;
            ItemStack book = source == -1 ? AtlasFinder.find(p) : p.getItemInHand(InteractionHand.values()[source]);
            if (!(book.getItem() instanceof AtlasItem)) return;
            boolean inParty = !party.equals(PartySignals.NONE) && Fellows.party(p).filter(c -> party.equals(c.id())).isPresent();
            if (action != Action.SAVE && !inParty) {
                notice(p, "party_needed");
                return;
            }
            // An author may withdraw ink even after losing the book or the perk.
            if (action == Action.WITHDRAW) {
                if (PartySignals.publish(p, party, before, action)) notice(p, "withdrawn");
                return;
            }
            if (action != Action.PING && !ExileSkills.has(p, NavigationPerks.WAYMARK)) {
                notice(p, "locked");
                return;
            }
            AtlasPin point = before;
            if (before.name.isEmpty() || action == Action.PING) {
                if (!before.name.isEmpty() || !charted(p.level(), AtlasItem.contents(book), before.x, before.z)) {
                    notice(p, "uncharted");
                    return;
                }
                int level = Skill.byId(Senses.NAVIGATION).map(s -> ExileSkills.level(p, s)).orElse(0);
                point = before.estimate(level);
            }
            if (action == Action.PING) {
                if (!PartySignals.publish(p, party, point, action)) notice(p, "cooldown");
                return;
            }
            var pins = read(book);
            if (!point.name.isEmpty() && !pins.contains(point)) return;
            var changed = point.change(pins, after);
            if (changed == pins && !point.name.equals(after)) {
                notice(p, "occupied");
                return;
            }
            if (action == Action.SHARE) {
                if (!valid(after)) return;
                if (!PartySignals.publish(p, party, point.named(after), action)) {
                    notice(p, "party_full");
                    return;
                }
                notice(p, "shared");
            } else if (inParty && !point.name.isEmpty() && changed != pins) {
                // Save is private. A previous shared label must never pick up a private rename.
                PartySignals.publish(p, party, before, Action.WITHDRAW);
            }
            if (changed != pins) book.set(Atlases.PINS.get(), changed);
        }
    }
}
