package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.fx.FxSwap;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animation.keyframe.event.KeyFrameEvent;
import software.bernie.geckolib.animation.keyframe.event.ParticleKeyframeEvent;
import software.bernie.geckolib.animation.keyframe.event.SoundKeyframeEvent;
import software.bernie.geckolib.animation.keyframe.event.data.ParticleKeyframeData;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/**
 * The client half of {@link BossFx}. A particle keyframe names a {@code /particle} argument and a bone, with its
 * settings in the keyframe's script ({@code v.count = 28; v.ring = 1.4; ...}, see {@code tools/textures/anim_fx.py});
 * it is spawned at that bone as the model last drew it (GeckoLib's tracked bone matrices, which every bone of a model
 * keeps from its first effect on; that first one is skipped), so it follows the clip's swing. A bone that is hidden
 * (a broken part) throws nothing. A sound keyframe is GeckoLib's {@code id|volume|pitch}, played at the boss. A
 * keyframe reached late, because the boss came into view partway through the clip, is skipped, not played in a burst.
 */
public final class BossFxClient {
    /** Ticks behind its time past which a keyframe is not played. */
    private static final double LATE = 3.0;
    private static final Pattern VAR = Pattern.compile("(?:v|variable)\\.(\\w+)\\s*=\\s*(-?[0-9.]+)");
    private static final Matrix4f UNDRAWN = new Matrix4f();
    private static final Map<String, Optional<ParticleOptions>> PARTICLES = new HashMap<>();
    private static final Map<String, Spec> SPECS = new HashMap<>();

    private BossFxClient() {
    }

    /**
     * A particle keyframe's settings: blocks and blocks a tick; {@code at} model pixels from the bone's pivot and
     * {@code dir} a throw direction, both in the bone's own frame as the geo's axes ({@code dir} zero: every way).
     */
    private record Spec(int count, double spread, double speed, double up, double ring, boolean ground, Vector3f at,
            Vector3f dir) {
        static Spec parse(String script) {
            Map<String, Double> v = new HashMap<>();
            Matcher m = VAR.matcher(script);
            while (m.find()) {
                v.put(m.group(1), Double.parseDouble(m.group(2)));
            }
            return new Spec(v.getOrDefault("count", 6.0).intValue(), v.getOrDefault("spread", 0.25),
                    v.getOrDefault("speed", 0.02), v.getOrDefault("up", 0.0), v.getOrDefault("ring", 0.0),
                    v.getOrDefault("ground", 0.0) > 0.5, vector(v, "ox", "oy", "oz"), vector(v, "dx", "dy", "dz"));
        }

        /** GeckoLib mirrors the geo's x, so a point or direction in its axes is (-x, y, z) in the bone's frame. */
        private static Vector3f vector(Map<String, Double> v, String x, String y, String z) {
            return new Vector3f(-v.getOrDefault(x, 0.0).floatValue(), v.getOrDefault(y, 0.0).floatValue(),
                    v.getOrDefault(z, 0.0).floatValue());
        }
    }

    public static <T extends GeoAnimatable> void particle(ParticleKeyframeEvent<T> event) {
        ParticleKeyframeData data = event.getKeyframeData();
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !(event.getAnimatable() instanceof Entity entity) || late(event)) return;
        String effect = entity instanceof FxSwap swap ? swap.fxSwap(data.getEffect()) : data.getEffect();
        if (effect == null) return;
        ParticleOptions particle = PARTICLES.computeIfAbsent(effect, e -> read(e, level)).orElse(null);
        Spec spec = SPECS.computeIfAbsent(data.script(), Spec::parse);
        Matrix4f bone = particle == null ? null : drawn(entity, data.getLocator());
        if (bone == null) return;
        Vector3f local = bone.transformPosition(new Vector3f(spec.at()).div(16.0F));
        Vec3 at = entity.position().add(local.x, local.y, local.z);
        Vector3f dir = spec.dir().lengthSquared() > 0.0F
                ? bone.transformDirection(new Vector3f(spec.dir())).normalize() : null;
        RandomSource random = level.random;
        double y = spec.ground() ? entity.getY() + 0.1 : at.y;
        for (int i = 0; i < spec.count(); i++) {
            double x = at.x + (random.nextDouble() * 2.0 - 1.0) * spec.spread();
            double z = at.z + (random.nextDouble() * 2.0 - 1.0) * spec.spread();
            double py = y + (spec.ground() ? 0.0 : (random.nextDouble() * 2.0 - 1.0) * spec.spread());
            double vx;
            double vz;
            double vy = spec.up();
            if (spec.ring() > 0.0) { // round the spot on the ground, thrown out (or drawn in) along the radius
                double a = (i + random.nextDouble() * 0.5) * Math.PI * 2.0 / spec.count();
                x += Math.cos(a) * spec.ring();
                z += Math.sin(a) * spec.ring();
                vx = Math.cos(a) * spec.speed();
                vz = Math.sin(a) * spec.speed();
            } else if (dir != null) { // a jet: thrown along dir, a little spread
                vx = (dir.x + random.nextGaussian() * 0.2) * spec.speed();
                vz = (dir.z + random.nextGaussian() * 0.2) * spec.speed();
                vy += (dir.y + random.nextGaussian() * 0.2) * spec.speed();
            } else {
                vx = random.nextGaussian() * spec.speed();
                vz = random.nextGaussian() * spec.speed();
                vy += random.nextGaussian() * spec.speed();
            }
            level.addParticle(particle, x, py, z, vx, vy, vz);
        }
    }

    public static <T extends GeoAnimatable> void sound(SoundKeyframeEvent<T> event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !(event.getAnimatable() instanceof Entity entity) || late(event)) return;
        String[] parts = event.getKeyframeData().getSound().split("\\|");
        ResourceLocation id = ResourceLocation.tryParse(parts[0]);
        if (id == null) return;
        try {
            float volume = parts.length > 1 ? Float.parseFloat(parts[1]) : 1.0F;
            float pitch = parts.length > 2 ? Float.parseFloat(parts[2]) : 1.0F;
            level.playLocalSound(entity.getX(), entity.getY(), entity.getZ(), SoundEvent.createVariableRangeEvent(id),
                    entity.getSoundSource(), volume, pitch, false);
        } catch (NumberFormatException e) {
            ExileFrontier.LOG.warn("Bad sound keyframe {}", event.getKeyframeData().getSound());
        }
    }

    private static boolean late(KeyFrameEvent<?, ?> event) {
        return event.getAnimationTick() - event.getKeyframeData().getStartTick() > LATE;
    }

    private static Optional<ParticleOptions> read(String effect, ClientLevel level) {
        try {
            return Optional.of(ParticleArgument.readParticle(new StringReader(effect), level.registryAccess()));
        } catch (CommandSyntaxException e) {
            ExileFrontier.LOG.warn("Bad particle keyframe {}: {}", effect, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Bone {@code name} as the model last drew it on this boss: its pivot turned and placed, in blocks from the
     * entity's feet; null without such a bone, when it is hidden, or before it has been drawn.
     */
    private static @Nullable Matrix4f drawn(Entity entity, String name) {
        var entityRenderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        if (!(entityRenderer instanceof GeoRenderer<?> renderer)) return null;
        GeoModel<?> model = renderer.getGeoModel();
        GeoBone bone = model.getBone(name).orElse(null);
        if (bone == null) return null;
        if (!bone.isTrackingMatrices()) { // the model's first effect (or first since a reload): keep every bone's
            for (GeoBone b : model.getAnimationProcessor().getRegisteredBones()) b.setTrackingMatrices(true);
            return null;
        }
        for (GeoBone b = bone; b != null; b = b.getParent()) {
            if (b.isHidden()) return null;
        }
        Matrix4f local = bone.getLocalSpaceMatrix();
        return local.equals(UNDRAWN) ? null : local;
    }
}
