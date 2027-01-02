package com.cybersicilian.exile_core.rockhound;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.SeamlessOres;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.net.ToClient;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The assay kit (#983): a stoppered drop of vinegar and an unglazed fired-clay streak plate. Used on a mineral (the ore
 * face or specimen in the world, or the stone held in the other hand) it shows that mineral's streak, as coloured dust
 * rubbed off on the plate (or a white scratch when the stone is harder than the plate), and, for a carbonate, a fizz of
 * bubbles. Until a player has assayed a mineral its tooltip reads "Unknown mineral"; after, its name and formula, its
 * makeup and the two results.
 *
 * <p>What each mineral shows is {@code data/exile_core/exile/assay/minerals.json}, read once from the jar on either
 * side. What a player has assayed is kept with their firsts ({@code assay:<item id>}) and sent to their client on
 * joining, on a datapack reload and after each new assay, the way PlantLatin sends plant names.
 */
public final class Assay {
    static final String TABLE = "/data/" + ExileCore.MODID + "/exile/assay/minerals.json";
    static final String KEY = "assay:";
    /** Uses in one kit: the vinegar runs out before the plate wears smooth. */
    static final int USES = 32;

    public static final DeferredItem<AssayKitItem> KIT = Specimens.ITEMS.register("assay_kit",
            () -> new AssayKitItem(new Item.Properties().durability(USES)));

    /** One mineral's results: its streak's name and colour ({@code color} -1 for a scratch), and whether it fizzes. */
    public record Result(String streak, int color, boolean fizz) {
        public boolean scratch() { return color < 0; }
    }

    private static volatile Map<String, Result> table;
    /** Client: the minerals the local player has assayed, as last sent. */
    private static volatile Set<String> known = Set.of();

    private Assay() {}

    /** Server to client: the item ids of the minerals the player has assayed. */
    public record Known(List<String> ids) implements CustomPacketPayload {
        public static final Type<Known> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "assayed"));
        public static final StreamCodec<FriendlyByteBuf, Known> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Known::ids, Known::new).cast();

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(Known.TYPE, Known.CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> known = Set.copyOf(msg.ids()))));
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent e) -> e.getRelevantPlayers().forEach(Assay::sync));
    }

    /** The id a stack's assay reads: its own, or a Seamless Ores variant's base ore. */
    public static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(SeamlessOres.base(stack.getItem())).toString();
    }

    /** What assaying {@code id} shows; {@code null} when the kit can tell nothing of it. */
    public static @Nullable Result result(String id) { return table().get(id); }

    /** Client: whether the local player must assay {@code id} before its mineral is named. */
    public static boolean hidden(String id) { return table().containsKey(id) && !known.contains(id); }

    /**
     * Assays {@code sample} at {@code at}: true when it is a mineral the kit reads (the client swings the arm); on the
     * server, shows the streak and fizz, wears the kit and teaches the player the mineral.
     */
    static boolean test(Level level, @Nullable Player player, ItemStack sample, ItemStack kit, InteractionHand hand, Vec3 at) {
        if (player == null || sample.isEmpty()) return false;
        String id = id(sample);
        Result r = result(id);
        if (r == null) return false;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) return true;
        Beats.beat(sp, WorkBeat.EXAMINE, "field");
        show(server, r, at);
        kit.hurtAndBreak(1, sp, LivingEntity.getSlotForHand(hand));
        sp.getCooldowns().addCooldown(kit.getItem(), 10);
        var progress = ExileXp.of(sp).progress();
        if (!progress.seen(KEY + id)) {
            progress.first(KEY + id);
            sync(sp);
        }
        return true;
    }

    private static void show(ServerLevel level, Result r, Vec3 at) {
        if (r.scratch()) {
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.06, 0.02, 0.06, 0.02);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.4f, 1.8f);
        } else {
            level.sendParticles(new DustParticleOptions(Vec3.fromRGB24(r.color()).toVector3f(), 0.8f),
                    at.x, at.y, at.z, 14, 0.08, 0.02, 0.08, 0);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 0.6f, 1.2f);
        }
        if (r.fizz()) {
            level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y + 0.05, at.z, 12, 0.08, 0.05, 0.08, 0.02);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.25f, 1.9f);
        }
    }

    /** Sends the player the minerals they have assayed. */
    static void sync(ServerPlayer p) {
        List<String> ids = ExileXp.of(p).progress().firsts().stream()
                .filter(k -> k.startsWith(KEY)).map(k -> k.substring(KEY.length())).toList();
        ToClient.send(p, new Known(ids));
    }

    /** Client: the assay line for an assayed mineral ("Streak red brown, fizzes in acid"); {@code null} for none. */
    public static @Nullable Component line(String id) {
        Result r = result(id);
        if (r == null || !known.contains(id)) return null;
        MutableComponent streak = r.scratch()
                ? Component.translatableWithFallback("exile_core.assay.scratch", "scratches the plate")
                : Component.translatableWithFallback("exile_core.assay.streak." + r.streak(), r.streak().replace('_', ' '))
                        .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(r.color())));
        MutableComponent line = Component.translatableWithFallback("exile_core.assay.line", "Streak: %s", streak);
        if (r.fizz()) line.append(Component.translatableWithFallback("exile_core.assay.fizz", ", fizzes in acid"));
        return line.withStyle(ChatFormatting.GRAY);
    }

    private static Map<String, Result> table() {
        Map<String, Result> t = table;
        if (t == null) table = t = load();
        return t;
    }

    private static Map<String, Result> load() {
        Map<String, Result> out = new HashMap<>();
        try (InputStream in = Assay.class.getResourceAsStream(TABLE)) {
            if (in == null) return Map.of();
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject streaks = root.getAsJsonObject("streaks");
                for (Map.Entry<String, JsonElement> en : root.getAsJsonObject("minerals").entrySet()) {
                    JsonObject o = en.getValue().getAsJsonObject();
                    String streak = o.get("streak").getAsString();
                    int color = streaks.has(streak) ? Integer.parseInt(streaks.get(streak).getAsString(), 16) & 0xFFFFFF : -1;
                    boolean fizz = o.has("fizz") && o.get("fizz").getAsBoolean();
                    out.put(en.getKey(), new Result(streak, color, fizz));
                }
            }
        } catch (Exception ex) { // a broken table costs the kit its readings, not the game
            ExileCore.LOGGER.warn("Assay: could not read {}: {}", TABLE, ex.getMessage());
        }
        return Map.copyOf(out);
    }
}
