package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.Vec3;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * What a held item would do to a brew, for the scheme's ghosts (Ian, 2026-12-03: "like Potion Craft", "nice to use"):
 * each ingredient's fully ground legs and each salt's turn, with the items that count as them. The server sends it on
 * login and on every reload, and the client keeps the last one. Lookups only: the brew itself is still worked on the
 * server, by {@link AlchemyTables}.
 */
public final class HandTable {
    private HandTable() {}

    /** An ingredient's fully ground legs, or a salt's turn in degrees (no legs). */
    public record Entry(List<String> items, List<Vec3> legs, double degrees) {
        public boolean salt() { return legs.isEmpty(); }
    }

    public record Sync(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "alchemy_hands"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = ByteBufCodecs.COMPOUND_TAG.map(Sync::new, Sync::data).cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Client: the table as last sent. */
    private static volatile List<Entry> entries = List.of();

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional().playToClient(Sync.TYPE, Sync.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> entries = read(msg.data()))));
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent e) -> {
            Sync table = new Sync(write());
            e.getRelevantPlayers().forEach(p -> ToClient.send(p, table));
        });
    }

    /** Client: every ingredient and salt as last sent, for the scheme's strip to show one of each. */
    public static List<Entry> entries() { return entries; }

    /** Client: what the stack would do in the pot, or null. Salts first, as the cauldron takes them. */
    public static Entry of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Entry ingredient = null;
        for (Entry e : entries) {
            if (!AlchemyTables.matchesAny(stack, e.items())) continue;
            if (e.salt()) return e;
            if (ingredient == null) ingredient = e;
        }
        return ingredient;
    }

    private static CompoundTag write() {
        ListTag out = new ListTag();
        for (AlchemyTables.Salt s : AlchemyTables.salts()) {
            CompoundTag t = items(s.items());
            t.putDouble("deg", s.degrees());
            out.add(t);
        }
        for (AlchemyTables.Ingredient i : AlchemyTables.ingredients()) {
            CompoundTag t = items(i.items());
            List<Vec3> legs = i.rules().legs();
            int[] flat = new int[legs.size() * 3];
            for (int k = 0; k < legs.size(); k++) {
                flat[3 * k] = c100(legs.get(k).x());
                flat[3 * k + 1] = c100(legs.get(k).y());
                flat[3 * k + 2] = c100(legs.get(k).z());
            }
            t.putIntArray("legs", flat);
            out.add(t);
        }
        CompoundTag root = new CompoundTag();
        root.put("e", out);
        return root;
    }

    private static List<Entry> read(CompoundTag root) {
        List<Entry> out = new ArrayList<>();
        for (Tag tag : root.getList("e", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) tag;
            List<String> items = new ArrayList<>();
            for (Tag s : t.getList("items", Tag.TAG_STRING)) items.add(s.getAsString());
            int[] flat = t.getIntArray("legs");
            List<Vec3> legs = new ArrayList<>();
            for (int k = 0; k + 2 < flat.length; k += 3) legs.add(new Vec3(flat[k] / 100.0, flat[k + 1] / 100.0, flat[k + 2] / 100.0));
            out.add(new Entry(List.copyOf(items), List.copyOf(legs), t.getDouble("deg")));
        }
        return List.copyOf(out);
    }

    private static CompoundTag items(List<String> items) {
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        for (String s : items) l.add(StringTag.valueOf(s));
        t.put("items", l);
        return t;
    }

    private static int c100(double v) { return (int) Math.round(v * 100); }
}
