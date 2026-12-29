package com.cybersicilian.exile_wilderness.world.atlas;

import com.cybersicilian.exile.rules.survey.MapSheets;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.NavigationPerks;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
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
public record AtlasPin(String dimension, int x, int z, String name) {
    public static final int LIMIT = 64, LENGTH = 32;
    private static final Codec<AtlasPin> PIN = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("dimension").forGetter(AtlasPin::dimension),
            Codec.INT.fieldOf("x").forGetter(AtlasPin::x),
            Codec.INT.fieldOf("z").forGetter(AtlasPin::z),
            Codec.string(1, LENGTH).fieldOf("name").forGetter(AtlasPin::name)).apply(i, AtlasPin::new));
    static final Codec<List<AtlasPin>> CODEC = PIN.listOf(0, LIMIT);
    private static final StreamCodec<ByteBuf, AtlasPin> WIRE = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, AtlasPin::dimension,
            ByteBufCodecs.VAR_INT, AtlasPin::x, ByteBufCodecs.VAR_INT, AtlasPin::z,
            ByteBufCodecs.stringUtf8(LENGTH), AtlasPin::name, AtlasPin::new);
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
            if (pins.size() >= LIMIT || !valid(next) || pins.stream().anyMatch(p ->
                    p.dimension.equals(dimension) && p.x == x && p.z == z)) return pins;
            out.add(new AtlasPin(dimension, x, z, next));
        } else if (index < 0 || next.equals(name)) {
            return pins;
        } else if (next.isEmpty()) {
            out.remove(index);
        } else if (valid(next)) {
            out.set(index, new AtlasPin(dimension, x, z, next));
        } else return pins;
        return List.copyOf(out);
    }

    public record Edit(int source, AtlasPin before, String after) implements CustomPacketPayload {
        private static final Type<Edit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "atlas_pin"));
        private static final StreamCodec<ByteBuf, Edit> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Edit::source, WIRE, Edit::before,
                ByteBufCodecs.stringUtf8(LENGTH), Edit::after, Edit::new);

        public static Edit from(InteractionHand hand, AtlasPin before, String after) {
            return new Edit(hand == null ? -1 : hand.ordinal(), before, after);
        }

        @Override public Type<Edit> type() { return TYPE; }

        static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToServer(TYPE, CODEC, (edit, ctx) -> ctx.enqueueWork(() -> {
                if (ctx.player() instanceof ServerPlayer p) edit.apply(p);
            }));
        }

        private void apply(ServerPlayer p) {
            if (p.isSpectator() || !p.isAlive() || source < -1 || source >= InteractionHand.values().length
                    || !before.dimension.equals(p.level().dimension().location().toString())) return;
            ItemStack book = source == -1 ? AtlasFinder.find(p) : p.getItemInHand(InteractionHand.values()[source]);
            if (!(book.getItem() instanceof AtlasItem)) return;
            if (!ExileSkills.has(p, NavigationPerks.WAYMARK)) {
                p.displayClientMessage(Component.translatable("screen.exile_wilderness.atlas.locked"), true);
                return;
            }
            if (before.name.isEmpty() && !charted(p.level(), AtlasItem.contents(book), before.x, before.z)) {
                p.displayClientMessage(Component.translatable("screen.exile_wilderness.atlas.uncharted"), true);
                return;
            }
            var pins = read(book);
            var changed = before.change(pins, after);
            if (changed != pins) book.set(Atlases.PINS.get(), changed);
        }
    }
}
