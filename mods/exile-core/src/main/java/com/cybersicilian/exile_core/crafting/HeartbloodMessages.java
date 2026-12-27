package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** Server snapshots include the resolved datapack patterns. A cast request carries no prices or effect parameters. */
public final class HeartbloodMessages {
    private HeartbloodMessages() {}
    public enum Action { NONE, STORM_SIGHT, FEATHERFALL, CANCEL, REFRESH }
    public enum State { BUILD, PATTERN, LOCKED, EMPTY, LOW, ACTIVE, BUSY, READY, CHANNEL, QUIET, BROKEN, DONE }

    public record Spell(School school, List<Item> pattern, int seconds, int radius, int cost, int ticks) {
        void write(RegistryFriendlyByteBuf b) {
            b.writeEnum(school);
            for (Item i : pattern) b.writeResourceLocation(BuiltInRegistries.ITEM.getKey(i));
            b.writeVarInt(seconds); b.writeVarInt(radius); b.writeVarInt(cost); b.writeVarInt(ticks);
        }
        static Spell read(RegistryFriendlyByteBuf b) {
            School school = b.readEnum(School.class);
            var items = new java.util.ArrayList<Item>(6);
            for (int n=0; n<6; n++) items.add(BuiltInRegistries.ITEM.get(b.readResourceLocation()));
            return new Spell(school, List.copyOf(items), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt());
        }
    }

    public record Panel(BlockPos pos, boolean open, Spell storm, Spell feather, State state, Action matched,
                        int tier, int cups, int mana, int elapsed, int pots, int lower, int bottom) implements CustomPacketPayload {
        public static final Type<Panel> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "heartblood_panel_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Panel> CODEC = StreamCodec.of(
                (b, m) -> {
                    b.writeBlockPos(m.pos); b.writeBoolean(m.open);
                    m.storm.write(b); m.feather.write(b);
                    b.writeEnum(m.state); b.writeEnum(m.matched);
                    b.writeVarInt(m.tier); b.writeVarInt(m.cups); b.writeVarInt(m.mana);
                    b.writeVarInt(m.elapsed); b.writeVarInt(m.pots); b.writeVarInt(m.lower); b.writeVarInt(m.bottom);
                }, b -> new Panel(b.readBlockPos(), b.readBoolean(), Spell.read(b), Spell.read(b),
                        b.readEnum(State.class), b.readEnum(Action.class), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                        b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()));
        @Override public Type<Panel> type() { return TYPE; }
    }

    public record Cast(BlockPos pos, Action action) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "heartblood_cast_v2"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Cast> CODEC = StreamCodec.of(
                (b, m) -> { b.writeBlockPos(m.pos); b.writeEnum(m.action); },
                b -> new Cast(b.readBlockPos(), b.readEnum(Action.class)));
        @Override public Type<Cast> type() { return TYPE; }
    }
}
