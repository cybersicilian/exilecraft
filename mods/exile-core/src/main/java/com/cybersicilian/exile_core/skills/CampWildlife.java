package com.cybersicilian.exile_core.skills;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** Short visits. Navigation, collisions, calls and deliveries are simulated on the server. */
final class CampWildlife extends PathfinderMob {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, "exile_core");
    private static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, "exile_core");
    private static final Supplier<net.minecraft.sounds.SoundEvent> HOOT =
            SOUNDS.register("camp_owl", id -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id));
    enum Kind {
        CROW("crow_friend", .45f, .5f, true),
        OWL("owl_friend", .52f, .6f, true),
        TOAD("toad_friend", .34f, .24f, false),
        RAT("rat_friend", .35f, .25f, false),
        ANT("ant_track", .12f, .1f, false),
        FIREFLY("firefly", .16f, .16f, true),
        OMEN("omen_bird", .4f, .36f, true),
        SPIRIT("ghost_sight", .3f, 1.4f, true);
        final Supplier<EntityType<CampWildlife>> type;
        final boolean flies;
        final String feat;
        Kind(String feat, float width, float height, boolean flies) {
            this.feat = feat;
            this.flies = flies;
            String key = "camp_" + name().toLowerCase(java.util.Locale.ROOT);
            type = TYPES.register(key,
                    ()
                            -> EntityType.Builder
                                    .<CampWildlife>of((t, l) -> new CampWildlife(t, l, this), MobCategory.AMBIENT)
                                    .sized(width, height)
                                    .noSave()
                                    .clientTrackingRange(4)
                                    .build("exile_core:" + key));
        }
    }
    static void init(IEventBus bus) {
        Kind[] kinds = Kind.values();
        TYPES.register(bus);
        SOUNDS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> {
            for (var k : kinds)
                e.put(k.type.get(),
                        Mob.createMobAttributes()
                                .add(Attributes.MAX_HEALTH, 4)
                                .add(Attributes.MOVEMENT_SPEED, k == Kind.ANT ? .16 : .24)
                                .build());
        });
    }

    final Kind kind;
    private UUID owner;
    private Vec3 goal;
    private int lifetime;
    private int wait;
    private boolean delivered;
    private CampWildlife(EntityType<CampWildlife> type, Level l, Kind kind) {
        super(type, l);
        this.kind = kind;
        setNoGravity(kind.flies);
        if (kind == Kind.SPIRIT) {
            noPhysics = true;
            setInvulnerable(true);
        }
    }
    @Override
    protected net.minecraft.network.chat.Component getTypeName() {
        String name = kind.name().toLowerCase(java.util.Locale.ROOT);
        return net.minecraft.network.chat.Component.translatableWithFallback(
                getType().getDescriptionId(), Character.toUpperCase(name.charAt(0)) + name.substring(1));
    }
    @Override
    public boolean broadcastToPlayer(ServerPlayer p) {
        return (kind != Kind.SPIRIT || p.getUUID().equals(owner)) && super.broadcastToPlayer(p);
    }
    @Override
    public boolean isPickable() {
        return kind != Kind.SPIRIT && super.isPickable();
    }
    @Override
    protected void customServerAiStep() {
        if (kind.flies)
            getNavigation().stop();
    }
    @Override
    public boolean isPushable() {
        return false;
    }
    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
    @Override
    public boolean canBeLeashed() {
        return false;
    }
    @Override
    public boolean causeFallDamage(float height, float mult, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }
    static CampWildlife visitor(ServerPlayer p, Kind k, Vec3 from, Vec3 dest, int life) {
        var level = p.serverLevel();
        if (!level.hasChunkAt(BlockPos.containing(from)) || !level.hasChunkAt(BlockPos.containing(dest)))
            return null;
        var m = k.type.get().create(level);
        if (m == null)
            return null;
        m.owner = p.getUUID();
        m.goal = dest;
        m.lifetime = life;
        m.setPos(from);
        if (!level.noCollision(m, m.getBoundingBox()) || !level.getWorldBorder().isWithinBounds(m.getBoundingBox()))
            return null;
        return m;
    }
    private boolean arrive() {
        return level().addFreshEntity(this);
    }
    private static boolean present(ServerPlayer p, Kind k) {
        for (var m : near(p, CampWildlife.class, 32))
            if (m.kind == k && p.getUUID().equals(m.owner))
                return true;
        return false;
    }
    static void camp(ServerPlayer p, boolean danger) {
        if (feat(p, "owl_friend") && night(p) && danger && !present(p, Kind.OWL) && ready(p, "owlCall", 240)) {
            var perch = p.position().add(3, 3, 2);
            var owl = visitor(p, Kind.OWL, perch.add(2, 1, 0), perch, 200);
            if (owl != null)
                owl.arrive();
        }
        if (p.tickCount % 100 != 0 || !any(p, "crow_friend", "toad_friend"))
            return;
        BlockPos door = find(p, 8, s -> s.is(net.minecraft.tags.BlockTags.DOORS));
        if (door == null)
            return;
        if (p.level().getBlockState(door.below()).is(net.minecraft.tags.BlockTags.DOORS))
            door = door.below();
        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var b = door.relative(side);
            if (!p.level().isEmptyBlock(b) || !p.level().getBlockState(b.below()).isSolid() || !allowed(p, b))
                continue;
            Vec3 at = b.getBottomCenter();
            if (feat(p, "toad_friend") && !present(p, Kind.TOAD)) {
                var toad = visitor(p, Kind.TOAD, at, at, 600);
                if (toad != null)
                    toad.arrive();
            }
            var days = state(p);
            if (feat(p, "crow_friend")
                    && (!days.contains("day:crow_friend") || days.getLong("day:crow_friend") < day(p))
                    && p.level().canSeeSky(b) && !present(p, Kind.CROW)) {
                var crow = visitor(p, Kind.CROW, at.add(0, 6, 0), at.add(0, .35, 0), 200);
                if (crow != null)
                    crow.arrive();
            }
        }
    }
    static void spirit(ServerPlayer p, BlockPos b) {
        if (present(p, Kind.SPIRIT))
            return;
        var at = b.getBottomCenter();
        var spirit = visitor(p, Kind.SPIRIT, at, at, 180);
        if (spirit != null)
            spirit.arrive();
    }
    static void omen(ServerPlayer p) {
        Vec3 v = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 side = new Vec3(v.z, 0, -v.x).scale(6);
        Vec3 centre = p.getEyePosition().add(v.scale(6)).add(0, 2, 0);
        var bird = visitor(p, Kind.OMEN, centre.add(side), centre.subtract(side), 100);
        if (bird != null)
            bird.arrive();
    }
    static void swarm(ServerPlayer p) {
        if (p.tickCount % 40 != 0 || present(p, Kind.FIREFLY))
            return;
        for (int i = 0; i < 3; i++) {
            Vec3 at = p.getEyePosition().add(Math.cos(i * 2), 0, Math.sin(i * 2));
            var fly = visitor(p, Kind.FIREFLY, at, at, 400);
            if (fly != null)
                fly.arrive();
        }
    }
    static boolean trail(ServerPlayer p, BlockPos end, boolean ants) {
        Kind k = ants ? Kind.ANT : Kind.RAT;
        if (active(p, "trail:" + k) || present(p, k))
            return false;
        boolean added = false;
        for (int i = 0; i < (ants ? 6 : 1); i++) {
            var m = visitor(p, k, p.position(), end.getBottomCenter(), 360);
            if (m == null)
                break;
            var path = m.getNavigation().createPath(end, ants ? 1 : 0);
            if (path == null || !path.canReach())
                break;
            m.wait = i * 7;
            if (!m.arrive())
                break;
            if (i == 0)
                m.getNavigation().moveTo(path, 1);
            start(p, "trail:" + k, 40);
            added = true;
        }
        return added;
    }
    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive())
            return;
        if (owner == null || tickCount >= lifetime || !(level().getPlayerByUUID(owner) instanceof ServerPlayer p)
                || !p.isAlive() || distanceToSqr(p) > 1024 || tickCount % 10 == 1 && !feat(p, kind.feat)) {
            discard();
            return;
        }
        if (wait > 0 && --wait == 0)
            getNavigation().moveTo(getNavigation().createPath(BlockPos.containing(goal), 1), 1);
        switch (kind) {
            case SPIRIT -> {
                var gaze = p.getEyePosition().subtract(position());
                setYRot((float) Math.toDegrees(Math.atan2(-gaze.x, gaze.z)));
                setDeltaMovement(0, goal.y + .12 * Math.sin(tickCount * .08) - getY(), 0);
                return;
            }
            case OWL -> {
                if (tickCount == 6 || tickCount == 22)
                    playSound(HOOT.get(), .85f, tickCount == 6 ? 1f : .92f);
            }
            case TOAD -> {
                if (tickCount % 100 != 10)
                    return;
                var sky = com.cybersicilian.exile_core.world.weather.Sky.outlook(p.serverLevel(), blockPosition());
                if (!sky.raining() && sky.next().name().equals("RAIN") && sky.inTicks() < 2400)
                    playSound(SoundEvents.FROG_AMBIENT, .8f, .7f);
            }
            case CROW -> {
                if (!delivered && position().distanceToSqr(goal) < .35) {
                    if (allowed(p, blockPosition()) && once(p, "crow_friend", 1))
                        spawnAtLocation(Items.IRON_NUGGET);
                    delivered = true;
                    goal = position().add(3, 6, 0);
                }
            }
            case FIREFLY -> {
                if (!night(p)) {
                    discard();
                    return;
                }
                double a = (getId() * 2.1 + tickCount * .1);
                goal = p.position().add(Math.cos(a), 1.3 + .4 * Math.sin(2 * a), Math.sin(a));
                if (tickCount % 20 == 0 && distanceToSqr(p) < 9)
                    FeatLight.glow(p, blockPosition());
            }
            case OMEN -> {
                if (position().distanceToSqr(goal) < .25) {
                    discard();
                    return;
                }
            }
            default -> {
            }
        }
        if (kind.flies) {
            Vec3 direction = goal.subtract(position());
            setYRot((float) Math.toDegrees(Math.atan2(-direction.x, direction.z)));
            setDeltaMovement(direction.normalize().scale(Math.min(kind == Kind.OMEN ? .26 : .17, direction.length())));
        }
    }
}
