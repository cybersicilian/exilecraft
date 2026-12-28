package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.scene.FirstSight;
import com.cybersicilian.exile_core.scene.Scenes;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The first time a player sees the Archivist in his cell, his scene plays (S7 in {@code docs/score-and-scenes.md};
 * {@code data/exile_frontier/exile/scenes/archivist.json}): from over his shoulder out through the bars at the
 * sleeper, then in through the hatch onto him at his ledgers, his name in the letterbox. He turns to face them as
 * it starts and, when it ends, tells them what he is for. Once per player ({@link FirstSight}).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class ArchivistSighting {
    public static final ResourceLocation SCENE =
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "archivist");
    /** How far off a player can be and still count as seeing him: the Archive's nave from the stair. */
    private static final double RANGE = 14.0;
    /** The scene faces out of his cell: the Archive is axis-aligned, his door to the south (+z, yaw 0). */
    private static final float OUT_OF_CELL = 0.0F;

    private ArchivistSighting() {
    }

    @SubscribeEvent
    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof TownspersonEntity person) || person.tickCount % 20 != 0
                || !person.isBound() || !(person.level() instanceof ServerLevel level)
                || !person.residentId().map(id -> id.toString().equals(BoundCaptives.ARCHIVIST)).orElse(false)
                || FoundryData.get(level.getServer()).hasFlag(FoundryKeeperEntity.FLAG)) {
            return;
        }
        FirstSight.look(person, SCENE, RANGE, p -> new Scenes.Anchor(person.getX(), person.getY(), person.getZ(),
                OUT_OF_CELL, -1), (p, played) -> {
                    if (played) face(person, p);
                }, ArchivistSighting::speak);
    }

    /** Turns him (he has no AI to do it) to look at the player through the hatch. */
    private static void face(Entity him, ServerPlayer p) {
        float yaw = (float) (Mth.atan2(p.getZ() - him.getZ(), p.getX() - him.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        him.setYRot(yaw);
        him.setYHeadRot(yaw);
        him.setYBodyRot(yaw);
    }

    private static void speak(ServerPlayer p, Entity him) {
        if (him.isAlive()) {
            Cue.say(him, Component.translatable("exile_frontier.captive.archivist.first", BoundCaptives.keeperAct()));
        }
    }
}
