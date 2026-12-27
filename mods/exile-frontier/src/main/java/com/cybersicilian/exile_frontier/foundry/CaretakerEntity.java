package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.Homes;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Dialogues;
import com.cybersicilian.exile_core.cue.Talker;
import com.cybersicilian.exile_core.progress.Progress;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * The Caretaker (Ian, 2026-12-02): the Wake Hall's old steam automaton, one arm gone and its boiler cold, still
 * shuffling from pod to pod. Talk to it and it answers from a short dialogue tree
 * ({@code data/exile_frontier/exile/dialogue/caretaker.json}, Ian 2026-12-03): what it is, where you are, where the
 * others went, and, once you have died, that it kept your pod warm. It remembers what each character asked, across
 * Iterations. When a sleeper wakes for the first time it limps to their pod ({@link #attend}) and greets them as the
 * Wake's scene hands over. Part of the hall, like the pods: nothing hurts it, leads it off or shoves it about.
 * {@link WakeDevices} seats it.
 */
public class CaretakerEntity extends PathfinderMob implements Talker, Dialogues.Host {
    static final ResourceLocation TALK = ResourceLocation.fromNamespaceAndPath("exile_frontier", "caretaker");
    private static final String KEYS = "exile_frontier.caretaker.talk.";
    /** An Iteration from which it stops pretending this is unusual. */
    private static final int MANY = 5;
    private static final double SHUFFLE = 0.55;
    /** How far it hears a pod open, and how near the sleeper must stand for it to greet them. */
    private static final double ATTEND_RANGE = 64, GREET_RANGE = 6;
    /** Ticks after a first wake before it greets: the Wake's scene (W1) is 22 s and holds the view until then. */
    private static final int GREET_AFTER = 460, GREET_GIVE_UP = 2400;
    /** Ticks it stands at a pod before moving on to another: one to three minutes. */
    private static final int STAND_MIN = 1200, STAND_MAX = 3600;
    /** Ticks before it answers again. */
    private static final int SLOW = 60;
    /** Where its chimney ends, in its own frame (blocks; +x its left, +z forward). */
    private static final Vec3 CHIMNEY = new Vec3(-0.28, 1.98, -0.05);

    /** Client-side, read by the model. */
    public final AnimationState idleAnimation = new AnimationState();
    private int answersAt;
    private final WakeSpares spares = new WakeSpares();
    /** Made in {@link #registerGoals}, which Mob's constructor calls before this class's fields are set. */
    private Rounds rounds;
    /** The sleeper it was sent to greet, and the game time it was sent; not saved (a greeting is for that wake only). */
    private UUID greet;
    private long sentAt;

    public CaretakerEntity(EntityType<? extends CaretakerEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 32.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    /** Stands it on this spot. */
    static void seat(ServerLevel level, BlockPos at) {
        FrontierRegistries.CARETAKER.get().spawn(level, at, MobSpawnType.STRUCTURE);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        rounds = new Rounds();
        goalSelector.addGoal(1, rounds);
    }

    /**
     * A sleeper is waking for the first time at {@code pod}: the nearest Caretaker leaves what it was doing and limps
     * there to stand three out from the door, and greets them once the Wake's scene is over.
     */
    static void attend(ServerLevel level, BlockPos pod, Direction out, ServerPlayer sleeper) {
        List<CaretakerEntity> near = level.getEntitiesOfClass(CaretakerEntity.class,
                new net.minecraft.world.phys.AABB(pod).inflate(ATTEND_RANGE), CaretakerEntity::isAlive);
        near.stream().min(java.util.Comparator.comparingDouble(c -> c.distanceToSqr(Vec3.atCenterOf(pod))))
                .ifPresent(c -> {
                    c.rounds.goTo(pod, out);
                    c.greet = sleeper.getUUID();
                    c.sentAt = level.getGameTime();
                });
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp && tickCount >= answersAt) {
            answersAt = tickCount + SLOW;
            getLookControl().setLookAt(player);
            boolean shouldMarkResonium = !hasSeenResonium(sp) && holdingResonium(sp);
            if (!Dialogues.open(sp, this, TALK, this)) {
                puff();
                playAmbientSound(); // no tree loaded: it only creaks
            } else if (shouldMarkResonium) {
                markSeenResonium(sp);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // ---- Its side of the talk (Dialogues.Host) ---------------------------------------------------------------------

    @Override
    public void choose(ServerPlayer player, String option) {
        if (!spares.choose(player, this, option)) Dialogues.choose(player, this, TALK, this, option);
    }

    @Override
    public List<com.cybersicilian.exile_core.cue.Talk.Option> offers(ServerPlayer player, String node) {
        return "spares".equals(node) ? spares.buttons(player, this) : List.of();
    }

    @Override
    public List<net.minecraft.world.item.ItemStack> answerIcons(ServerPlayer player, String destination) {
        return "spares".equals(destination) ? spares.icons() : List.of();
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        spares.save(tag, registryAccess());
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        spares.load(tag, registryAccess());
    }

    /**
     * {@code returned}: this character has died and woken again; {@code many}: it has, often; {@code flag:<name>}: the
     * world flag is set (a boss's fall, {@code flag:boss/tolling_ring}; wake/BossLadder), so its "what is left" line
     * points at the next rung still standing. {@code earned:} reads the listener's own route, even when the
     * world has gone on ahead. {@code home} and {@code local_home} read only their own recorded birthplace.
     * {@code resonium}: holding Resonium for the first time.
     */
    @Override
    public boolean fact(ServerPlayer player, String name) {
        if (name.startsWith("earned:")) {
            ResourceLocation id = ResourceLocation.tryParse(name.substring("earned:".length()));
            return id != null && Progress.has(player, id);
        }
        if ("home".equals(name) || "local_home".equals(name)) {
            var home = Homes.of(player.server, Characters.id(player));
            return home.isPresent() && ("home".equals(name)
                    || home.get().dimension().equals(player.level().dimension().location().toString()));
        }
        if (name.startsWith("flag:")) return FoundryData.get(player.getServer()).hasFlag(name.substring("flag:".length()));
        if ("resonium".equals(name)) return !hasSeenResonium(player) && holdingResonium(player);
        int iteration = iteration(player);
        return switch (name) {
            case "returned" -> iteration > 1;
            case "many" -> iteration >= MANY;
            default -> false;
        };
    }

    private static boolean holdingResonium(ServerPlayer player) {
        if (isResonium(player.getMainHandItem()) || isResonium(player.getOffhandItem())) return true;
        for (net.minecraft.world.item.ItemStack s : player.getInventory().items) {
            if (isResonium(s)) return true;
        }
        return false;
    }

    private static boolean isResonium(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty()) return false;
        net.minecraft.tags.TagKey<net.minecraft.world.item.Item> dust = net.minecraft.tags.TagKey.create(
                net.minecraft.core.registries.Registries.ITEM,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "dusts/resonium"));
        if (stack.is(dust)) return true;
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return "exile_core:resonium_dust".equals(id);
    }

    private static boolean hasSeenResonium(ServerPlayer player) {
        net.minecraft.nbt.CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return kept.getCompound("exile_frontier:caretaker_resonium")
                .getBoolean(com.cybersicilian.exile_core.character.Characters.id(player).toString());
    }

    private static void markSeenResonium(ServerPlayer player) {
        net.minecraft.nbt.CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        net.minecraft.nbt.CompoundTag seen = kept.getCompound("exile_frontier:caretaker_resonium");
        seen.putBoolean(com.cybersicilian.exile_core.character.Characters.id(player).toString(), true);
        kept.put("exile_frontier:caretaker_resonium", seen);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }

    @Override
    public Object arg(ServerPlayer player, String name) {
        if ("iteration".equals(name)) return iteration(player);
        var home = Homes.of(player.server, Characters.id(player));
        if (home.isEmpty()) return name;
        return switch (name) {
            case "home" -> home.get().name();
            case "home_x" -> home.get().x();
            case "home_z" -> home.get().z();
            default -> name;
        };
    }

    @Override
    public void act(ServerPlayer player, String action) {
        getLookControl().setLookAt(player);
        switch (action) {
            case "steam" -> puff();
            case "creak" -> playAmbientSound();
            case "pods" -> rounds.lookAtPod();
            default -> { }
        }
    }

    @Override
    public SoundEvent voice() {
        return FrontierRegistries.CARETAKER_CREAK.get();
    }

    private int iteration(ServerPlayer player) {
        return Math.max(1, CryoData.get(player.getServer()).iteration(Characters.id(player)));
    }

    private void puff() {
        if (!(level() instanceof ServerLevel level)) return;
        Vec3 top = chimney();
        level.sendParticles(ParticleTypes.WHITE_SMOKE, top.x, top.y, top.z, 4, 0.05, 0.05, 0.05, 0.01);
        playSound(FrontierRegistries.CARETAKER_STEAM.get(), 0.6F, 1.0F);
    }

    /** Greets the sleeper it was sent to, once they have stepped out and the Wake's scene has let go of the view. */
    private void greetIfDue(ServerLevel level) {
        if (greet == null) return;
        long since = level.getGameTime() - sentAt;
        if (since > GREET_GIVE_UP) {
            greet = null;
            return;
        }
        if (since < GREET_AFTER) return;
        Player sleeper = level.getPlayerByUUID(greet);
        if (sleeper == null || sleeper.distanceToSqr(this) > GREET_RANGE * GREET_RANGE) return;
        greet = null;
        getLookControl().setLookAt(sleeper);
        puff();
        Cue.say(this, Component.translatable(KEYS + (spares.icons().isEmpty() ? "greet" : "greet.spare")),
                FrontierRegistries.CARETAKER_CREAK.get());
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            greetIfDue(level);
            return;
        }
        idleAnimation.startIfStopped(tickCount);
        if (random.nextInt(60) == 0) {
            Vec3 top = chimney();
            level().addParticle(ParticleTypes.WHITE_SMOKE, top.x, top.y, top.z, 0.0, 0.03, 0.0);
        }
    }

    private Vec3 chimney() {
        return position().add(CHIMNEY.yRot(-yBodyRot * Mth.DEG_TO_RAD));
    }

    // ---- Part of the hall -------------------------------------------------------------------------------------

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    // ---- Sounds --------------------------------------------------------------------------------------------------

    @Override
    protected SoundEvent getAmbientSound() {
        return FrontierRegistries.CARETAKER_CREAK.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 500;
    }

    @Override
    protected float getSoundVolume() {
        return 0.5F;
    }

    @Override
    public float getVoicePitch() {
        return 0.55F + random.nextFloat() * 0.15F;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.COPPER_STEP, 0.3F, 0.6F);
    }

    /**
     * Its one habit: shuffles to a pod, stands looking at it (or at whoever is near), then goes on to another. A first
     * wake sends it to that pod at once ({@link #goTo}).
     */
    private final class Rounds extends Goal {
        private long standUntil;
        private BlockPos pod;
        private Direction out;
        private boolean sent;

        Rounds() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** Drops what it is doing and goes to stand at {@code at}'s door. */
        void goTo(BlockPos at, Direction door) {
            pod = at;
            out = door;
            sent = true;
            standUntil = 0;
            stop();
        }

        void lookAtPod() {
            if (pod != null) getLookControl().setLookAt(Vec3.atCenterOf(pod).add(0, 0.6, 0));
        }

        @Override
        public boolean canUse() {
            if (!(level() instanceof ServerLevel level) || level != level.getServer().overworld()
                    || level.getGameTime() < standUntil) {
                return false;
            }
            standUntil = level.getGameTime() + STAND_MIN + random.nextInt(STAND_MAX - STAND_MIN);
            if (!sent) {
                List<CryoData.Pod> pods = CryoData.get(level.getServer()).pods();
                if (pods.isEmpty()) {
                    return false;
                }
                CryoData.Pod next = pods.get(random.nextInt(pods.size()));
                pod = next.at();
                out = next.out();
            }
            sent = false;
            // Three out from the door, so a sleeper can step out past it.
            Path path = getNavigation().createPath(pod.relative(out, 3), 1);
            return path != null && path.canReach() && getNavigation().moveTo(path, SHUFFLE);
        }

        @Override
        public boolean canContinueToUse() {
            return level().getGameTime() < standUntil;
        }

        @Override
        public void tick() {
            if (!getNavigation().isDone()) {
                return;
            }
            Player near = level().getNearestPlayer(CaretakerEntity.this, 5.0);
            if (near != null) {
                getLookControl().setLookAt(near);
            } else {
                lookAtPod();
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}
