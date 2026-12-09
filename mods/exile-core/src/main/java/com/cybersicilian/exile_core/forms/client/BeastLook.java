package com.cybersicilian.exile_core.forms.client;

import com.cybersicilian.exile_core.forms.BeastSync;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The werewolf's beast shape as others see it (#1110): while a player is heard to be in beast shape
 * ({@link BeastSync}), the player model is drawn as a great snarling wolf instead, its body, head and gait following the
 * player's. Each beast has a client-only stand-in wolf, moved to the player every tick so its legs walk with them; it is
 * never added to the level. First-person hands are untouched (the event only draws bodies).
 *
 * <p>The model is vanilla's wolf at {@link #SCALE}, angry: a first look until the beast gets its own drawn model
 * (docs/creature-remodels, a GeckoLib remodel).
 */
public final class BeastLook {
    /** How much bigger than a wolf the beast stands. */
    static final float SCALE = 1.6f;
    private static final Map<UUID, Wolf> STAND_INS = new ConcurrentHashMap<>();

    private BeastLook() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(BeastLook::onRender);
        NeoForge.EVENT_BUS.addListener(BeastLook::onTick);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            STAND_INS.clear();
            BeastSync.forget();
        });
    }

    private static void onTick(ClientTickEvent.Post e) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            STAND_INS.clear();
            return;
        }
        STAND_INS.keySet().removeIf(id -> { Player p = level.getPlayerByUUID(id); return p == null || !BeastSync.heard(p.getId()); });
        for (Player p : level.players()) {
            if (!BeastSync.heard(p.getId())) continue;
            Wolf w = STAND_INS.computeIfAbsent(p.getUUID(), id -> standIn(level));
            if (w == null || w.level() != level) {
                STAND_INS.remove(p.getUUID());
                continue;
            }
            w.setOldPosAndRot();
            w.setPos(p.getX(), p.getY(), p.getZ());
            w.calculateEntityAnimation(false);
            w.tickCount = p.tickCount;
        }
    }

    private static Wolf standIn(ClientLevel level) {
        Wolf w = EntityType.WOLF.create(level);
        if (w != null) w.setRemainingPersistentAngerTime(Integer.MAX_VALUE);   // bared teeth, red eyes
        return w;
    }

    private static void onRender(RenderPlayerEvent.Pre e) {
        Player p = e.getEntity();
        if (!BeastSync.heard(p.getId())) return;
        Wolf w = STAND_INS.get(p.getUUID());
        if (w == null) return;   // the first tick after the turn
        e.setCanceled(true);
        if (p.isInvisible()) return;
        w.yBodyRot = p.yBodyRot;
        w.yBodyRotO = p.yBodyRotO;
        w.yHeadRot = p.yHeadRot;
        w.yHeadRotO = p.yHeadRotO;
        w.setXRot(p.getXRot());
        w.xRotO = p.xRotO;
        w.setYRot(p.getYRot());
        w.yRotO = p.yRotO;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.scale(SCALE, SCALE, SCALE);
        Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(w)
                .render(w, p.getYRot(), e.getPartialTick(), pose, e.getMultiBufferSource(), e.getPackedLight());
        pose.popPose();
    }
}
