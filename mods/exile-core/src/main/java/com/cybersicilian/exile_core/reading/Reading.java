package com.cybersicilian.exile_core.reading;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Reading (docs/reading.md): how well you make out writing in the world. {@link com.cybersicilian.exile.rules.sense.Legibility}
 * holds the rules; this tells the client its level (at login, on respawn, and when it changes) and pays the acts:
 * {@link NicheMakes#READ} for a book opened the first time ({@code event/NicheMakes}), {@link #READ_SIGN} for a sign
 * you look at whose words you have never read, from within {@link #SIGN_LOOK} blocks, checked once a second.
 * The client side ({@code reading/client/LegibleText}) writes signs and books as they are read.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class Reading {
    public static final String SKILL = "reading";
    public static final ResourceLocation READ_SIGN = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "read_sign");
    /** The first-time list of signs read (by their words), kept by {@link NicheMakes#firstTime}. */
    static final String SIGNS_KEY = "signs";
    /** How far a sign may be and still be read for XP, in blocks. */
    static final double SIGN_LOOK = 8;
    /** Ticks between looks for a sign. */
    static final int LOOK_EVERY = 20;

    /** Server to client: the Reading level the sign and book renderers read. */
    public record Sync(int level) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "reading"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC =
                StreamCodec.of((buf, s) -> buf.writeVarInt(s.level), buf -> new Sync(buf.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    private static final Map<UUID, Integer> SENT = new ConcurrentHashMap<>();
    /** What this client was last told; level 0 until the server says otherwise. Plain data, safe on either side. */
    private static volatile int client;

    private Reading() {}

    @SubscribeEvent
    public static void onPayloads(RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> client = msg.level()));
    }

    @SubscribeEvent
    public static void onSetup(FMLCommonSetupEvent e) {
        e.enqueueWork(() -> ExileXp.onTrained((p, s) -> { if (SKILL.equals(s.id())) sync(p, false); }));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent ev) -> sync(ev.getEntity(), true));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent ev) -> sync(ev.getEntity(), true));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent ev) -> SENT.remove(ev.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener(Reading::onTick);
    }

    /** The local player's Reading level, as the server last said. Client side. */
    public static int level() { return client; }

    /** A player's Reading level. Server side. */
    public static int level(ServerPlayer p) { return Skill.byId(SKILL).map(s -> ExileSkills.level(p, s)).orElse(0); }

    /** Tells the client its level when it changed since it was last told, or always when {@code force}. */
    static void sync(Player player, boolean force) {
        if (!(player instanceof ServerPlayer p)) return;
        int next = level(p);
        Integer was = SENT.get(p.getUUID());
        if (!force && was != null && was == next) return;
        SENT.put(p.getUUID(), next);
        ToClient.send(p, new Sync(next));
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % LOOK_EVERY != 0 || !NicheActs.real(p)) return;
        lookedAtSign(p);
    }

    /** Pays Reading the first time this player looks at a sign with these words on the side they face. */
    static void lookedAtSign(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        Vec3 to = eye.add(p.getViewVector(1f).scale(SIGN_LOOK));
        BlockHitResult hit = p.level().clip(new ClipContext(eye, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK
                || !(p.level().getBlockEntity(hit.getBlockPos()) instanceof SignBlockEntity sign)) return;
        String words = words(sign.getText(sign.isFacingFrontText(p)));
        if (words.isBlank()) return;
        if (NicheMakes.firstTime(p, SIGNS_KEY, "sign:" + Integer.toHexString(words.hashCode()))) {
            NicheActs.credit(p, READ_SIGN, BuiltInRegistries.BLOCK.getKey(sign.getBlockState().getBlock()), 0);
        }
    }

    /** A sign side's words as one line (unfiltered), lines joined by a space. */
    static String words(SignText text) {
        StringBuilder out = new StringBuilder();
        for (Component line : text.getMessages(false)) {
            String s = line.getString().strip();
            if (!s.isEmpty()) out.append(out.isEmpty() ? "" : " ").append(s);
        }
        return out.toString();
    }
}
