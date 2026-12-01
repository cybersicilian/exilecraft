package com.cybersicilian.exile_core.technique;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * The first technique consumer (#1457): a hand-thrown weapon leaves the hand on its technique's {@code release} mark.
 * Whatever mod throws it (Tinkers' javelin, later the throwing knife, #542), the projectile it spawns is held back: a
 * projectile of a type in {@code exile_core:projectiles/technique_throw} that a player is about to add to the world
 * waits while technique {@code exile_core:throw} plays, then joins the world at the player's hand, flying where they
 * look then at the speed it was thrown with. Cut short (died, swapped slot, logged out), the weapon drops at their feet
 * so it is never lost. Without the technique file the throw is instant, as before.
 */
final class ThrowRelease {
    private ThrowRelease() {}

    static final TagKey<EntityType<?>> THROWN = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "projectiles/technique_throw"));
    static final ResourceLocation TECHNIQUE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "throw");
    static final String RELEASE = "release";

    /** Projectiles being added by this class, which the join hook lets through. */
    private static final Set<Projectile> RELEASING = Collections.newSetFromMap(new IdentityHashMap<>());

    static void init() {
        NeoForge.EVENT_BUS.addListener(ThrowRelease::onJoin);
    }

    private static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || e.loadedFromDisk()) return;
        if (!(e.getEntity() instanceof Projectile shot) || RELEASING.contains(shot)) return;
        if (!shot.getType().is(THROWN) || !(shot.getOwner() instanceof ServerPlayer thrower)) return;
        if (TechniqueTable.get(TECHNIQUE).isEmpty()) return;
        double speed = shot.getDeltaMovement().length();
        e.setCanceled(true);
        Techniques.play(thrower, TECHNIQUE, new TechniqueListener() {
            private boolean out;

            @Override
            public void onMark(ServerPlayer player, String mark) {
                if (!out && RELEASE.equals(mark)) {
                    out = true;
                    release(shot, player, speed);
                }
            }

            @Override
            public void onEnd(ServerPlayer player) {
                if (!out) release(shot, player, speed);   // a technique file with no release mark: let go at the end
            }

            @Override
            public void onCancel(ServerPlayer player, Cancel why) {
                if (!out) drop(shot, player);
            }
        });
    }

    /** The projectile leaves the hand now, where the thrower looks. */
    private static void release(Projectile shot, ServerPlayer player, double speed) {
        shot.setPos(player.getX(), player.getEyeY() - 0.1, player.getZ());
        shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, (float) speed, 0f);
        add(shot, player);
    }

    /** The throw never happened: the weapon falls where the thrower stands, to be picked up. */
    private static void drop(Projectile shot, ServerPlayer player) {
        shot.setPos(player.getX(), player.getY() + 0.5, player.getZ());
        shot.setDeltaMovement(Vec3.ZERO);
        add(shot, player);
    }

    private static void add(Projectile shot, ServerPlayer player) {
        RELEASING.add(shot);
        try {
            player.serverLevel().addFreshEntity(shot);
        } finally {
            RELEASING.remove(shot);
        }
    }
}
