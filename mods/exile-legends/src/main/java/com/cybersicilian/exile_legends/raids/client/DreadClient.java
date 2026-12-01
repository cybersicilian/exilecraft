package com.cybersicilian.exile_legends.raids.client;

import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.raids.Dread;
import com.cybersicilian.exile_legends.raids.DreadHunt;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Biters played for horror, on the client ({@link Dread}). A pack of biters near ({@code #exile_legends:dread}, the
 * tag synced from the server) closes the fog round the player and darkens it, easing in over a couple of seconds; a
 * pack heard but not yet seen chitters from its direction. In MineTorio's biter dimension the fog is always close and
 * the colour of old blood, and the hive is heard all round. Only the entities the client already tracks are read,
 * every half second; nothing is sent from the server.
 */
@EventBusSubscriber(modid = ExileLegends.MOD_ID, value = Dist.CLIENT)
public final class DreadClient {
    static final TagKey<EntityType<?>> DREAD = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("exile_legends", "dread"));
    private static final ResourceLocation BITER = ResourceLocation.fromNamespaceAndPath("minetorio", "entity.biter.ambient");
    private static final ResourceLocation WORM = ResourceLocation.fromNamespaceAndPath("minetorio", "entity.worm.ambient");
    /** The hive's fog in the biter dimension: solid at this many blocks. */
    static final float HIVE_FAR = 40F;
    /** The fog's colour at its thickest, and the hive's: a dark, dried red-brown. */
    static final float[] DREAD_COLOUR = {0.11F, 0.06F, 0.05F};

    private static double strength, target;
    private static int scanIn, chitterIn, hiveIn;
    private static Vec3 heardFrom;

    private DreadClient() {
    }

    static boolean inHive(ClientLevel level) {
        return level.dimension().equals(DreadHunt.BITER_DIMENSION);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (mc.level == null || player == null || mc.isPaused()) return;
        RandomSource rng = player.getRandom();
        if (--scanIn <= 0) {
            scanIn = 10;
            scan(mc.level, player);
        }
        strength = Dread.ease(strength, target);
        if (heardFrom != null && --chitterIn <= 0) {
            chitterIn = 60 + rng.nextInt(100);
            // Played between the player and the pack, so it is heard from that way though the pack is far off.
            Vec3 toward = heardFrom.subtract(player.position()).normalize().scale(10);
            Vec3 at = player.position().add(toward);
            mc.level.playLocalSound(at.x, at.y + 1, at.z, sound(BITER), SoundSource.HOSTILE, 0.7F, 0.5F + rng.nextFloat() * 0.2F, false);
        }
        if (inHive(mc.level) && --hiveIn <= 0) {
            hiveIn = 120 + rng.nextInt(200);
            double a = rng.nextDouble() * Math.PI * 2;
            Vec3 at = player.position().add(Math.cos(a) * 12, rng.nextInt(7) - 3, Math.sin(a) * 12);
            SoundEvent s = rng.nextInt(3) == 0 ? sound(WORM) : rng.nextBoolean() ? sound(BITER) : SoundEvents.AMBIENT_CAVE.value();
            mc.level.playLocalSound(at.x, at.y, at.z, s, SoundSource.AMBIENT, 0.6F, 0.4F + rng.nextFloat() * 0.3F, false);
        }
    }

    /** Counts the biters near and finds the nearest one heard but not yet seen. */
    private static void scan(ClientLevel level, LocalPlayer player) {
        List<Mob> pack = level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(Dread.HEARD),
                m -> m.isAlive() && m.getType().is(DREAD));
        int near = 0;
        double nearest = Double.MAX_VALUE;
        Mob closest = null;
        for (Mob m : pack) {
            double d = m.distanceTo(player);
            if (d <= Dread.FOG_REACH) near++;
            if (d < nearest) {
                nearest = d;
                closest = m;
            }
        }
        target = Dread.fog(near);
        heardFrom = closest != null && Dread.chitters(nearest) && !player.hasLineOfSight(closest) ? closest.position() : null;
    }

    private static SoundEvent sound(ResourceLocation id) {
        return BuiltInRegistries.SOUND_EVENT.getOptional(id).orElse(SoundEvents.SILVERFISH_AMBIENT);
    }

    /** Only ever nearer than the fog already is, so water, lava, blindness and other thicker fogs win. */
    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || event.getType() != FogType.NONE) return;
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN && event.getMode() != FogRenderer.FogMode.FOG_SKY) return;
        float far = Dread.farPlane(event.getFarPlaneDistance(), strength);
        if (inHive(mc.level)) far = Math.min(far, HIVE_FAR);
        if (far >= event.getFarPlaneDistance()) return;
        event.setFarPlaneDistance(far);
        event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), far * 0.1F));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void colour(ViewportEvent.ComputeFogColor event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float t = inHive(mc.level) ? 1F : (float) strength;
        if (t <= 0) return;
        event.setRed(event.getRed() + (DREAD_COLOUR[0] - event.getRed()) * t);
        event.setGreen(event.getGreen() + (DREAD_COLOUR[1] - event.getGreen()) * t);
        event.setBlue(event.getBlue() + (DREAD_COLOUR[2] - event.getBlue()) * t);
    }
}
