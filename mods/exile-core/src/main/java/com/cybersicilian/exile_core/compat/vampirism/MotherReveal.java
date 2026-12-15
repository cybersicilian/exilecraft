package com.cybersicilian.exile_core.compat.vampirism;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.scene.Scenes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * The Mother's reveal (#3061, docs/bosses/31-mother.md): Vampirism's Mother wakes when a player enters her chamber,
 * and each remains that stirs puts a dummy creature ({@code vampirism:vulnerable_remains_dummy}) on itself to be
 * struck. The first fresh dummy in a chamber plays her intro scene ({@code exile_core:mother_reveal}, thick bars, her
 * name and epithet) to the players near it, once a chamber every five minutes; the scene's own short form covers a
 * player who has seen it. Read by entity id: Exile Core does not compile against Vampirism.
 */
public final class MotherReveal {
    static final ResourceLocation DUMMY = ResourceLocation.fromNamespaceAndPath("vampirism", "vulnerable_remains_dummy");
    static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "mother_reveal");
    /** Who watches: everyone this close to the first remains to stir. */
    /** One chamber: remains this close to a recent reveal belong to it. */
    private static final double CHAMBER = 48;
    /** How long a chamber's reveal holds before a woken fight shows it again (a reset, a second try). */
    private static final long AGAIN = 6000;
    private static final List<Shown> SHOWN = new ArrayList<>();

    private record Shown(ResourceKey<Level> dim, Vec3 at, long time) {}

    private MotherReveal() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(MotherReveal::joined);
    }

    private static void joined(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel level)) return;
        if (!DUMMY.equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType()))) return;
        Vec3 at = e.getEntity().position();
        long now = level.getGameTime();
        SHOWN.removeIf(s -> now - s.time() >= AGAIN || now < s.time());
        for (Shown s : SHOWN) {
            if (s.dim().equals(level.dimension()) && s.at().distanceToSqr(at) < CHAMBER * CHAMBER) return;
        }
        SHOWN.add(new Shown(level.dimension(), at, now));
        level.getServer().execute(() -> reveal(level, at)); // not from inside the join: the entity is still being added
    }

    private static void reveal(ServerLevel level, Vec3 at) {
        if (!Scenes.exists(SCENE)) return;
        // Who watches is in the scene's file ("audience": everyone within 40 blocks of the remains).
        List<ServerPlayer> near = Scenes.audience(SCENE, level, Scenes.Anchor.at(at, 0), null, null);
        if (near.isEmpty()) return;
        Vec3 c = Vec3.ZERO;
        for (ServerPlayer p : near) c = c.add(p.position());
        c = c.scale(1.0 / near.size());
        float yaw = (float) (Mth.atan2(c.z - at.z, c.x - at.x) * Mth.RAD_TO_DEG) - 90.0F; // the scene's z faces the players
        Scenes.play(SCENE, Scenes.Anchor.at(at, yaw), near, null);
    }
}
