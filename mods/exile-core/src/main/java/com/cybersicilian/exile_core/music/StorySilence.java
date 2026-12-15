package com.cybersicilian.exile_core.music;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The story's one silence that is an event ({@code docs/score-and-scenes.md} "Silence rules from the story", #1256):
 * the night after the Warden falls has no music and no bed. When a Warden dies, everyone in the world is owed that
 * night: it starts at once where it is already night over them, else at their next dusk, and ends at their dawn
 * (each player's own, under a local sky). While it lasts they hold {@link ExileMusic#SILENCE} on the Event layer,
 * which stops the ground music, the beds and vanilla's music, and yields to a boss or a scene. It is kept on the
 * player through death and logging out.
 *
 * <p>The other two silences are not events and live elsewhere: the first night is the client's
 * ({@code music/client/AmbientScore}), and the Dark Realm has only D12 by its ground rule.
 */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class StorySilence {
    /** Nothing owed; the night is owed and comes at dusk; the night is on. */
    static final int NONE = 0, OWED = 1, NIGHT = 2;
    static final String KEY = "exile_core:warden_night";
    /** How often each player's night is read, in ticks. */
    private static final int EVERY = 40;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    static final Supplier<AttachmentType<Integer>> QUIET = ATTACHMENTS.register("warden_night",
            () -> AttachmentType.builder(() -> NONE).serialize(Codec.INT).copyOnDeath().build());

    private StorySilence() {}

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    @SubscribeEvent
    static void fell(LivingDeathEvent e) {
        if (e.getEntity().getType() != EntityType.WARDEN || e.getEntity().level().isClientSide()) return;
        for (ServerPlayer p : e.getEntity().getServer().getPlayerList().getPlayers()) {
            if (p.getData(QUIET) == NONE) p.setData(QUIET, OWED);
            step(p);
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post e) {
        if (e.getServer().getTickCount() % EVERY != 0) return;
        for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) {
            if (p.getData(QUIET) != NONE) step(p);
        }
    }

    /** A client forgets its tracks when it leaves: a night still on is held again. */
    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.getData(QUIET) == NIGHT) hold(p);
    }

    /**
     * Moves a player's owed night on: it starts when it is night over them and ends at the first day after. Where the
     * sky keeps no time (the Nether, the End) nothing changes: the night waits for them.
     */
    static void step(ServerPlayer p) {
        if (p.level().dimensionType().hasFixedTime()) return;
        boolean night = LocalSky.isNightAt(p.level(), p.blockPosition());
        int state = p.getData(QUIET);
        if (state == OWED && night) {
            p.setData(QUIET, NIGHT);
            hold(p);
        } else if (state == NIGHT && !night) {
            p.setData(QUIET, NONE);
            ExileMusic.pop(p, MusicLayer.EVENT, KEY);
        }
    }

    private static void hold(ServerPlayer p) {
        ExileMusic.push(p, MusicLayer.EVENT, KEY, ExileMusic.SILENCE);
    }
}
