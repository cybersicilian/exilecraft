package com.cybersicilian.exile_legends.haunt;

import com.cybersicilian.exile_commons.look.Wearer;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Magpie ({@code exile_legends:magpie}, #3242): a hooded grave-robber inside Haunts carrying the hoard key who flees
 * toward the threshold — slipping through walls if cornered. Caught before escape, it drops act-band gear from the
 * delve goods tables; escaped at the threshold, the run's hoard is gone. Uses the existing humanoid {@link Wearer} rig.
 */
public class MagpieEntity extends PathfinderMob implements Wearer {
    private static final double ESCAPE_RADIUS_SQR = 9.0;
    private static final int PHASE_INTERVAL = 20;

    private int hauntPlot = -1;
    private int actBand = 2;
    private boolean carriesKey = true;
    @Nullable private BlockPos escapeTarget;
    private int phaseTicks;

    public MagpieEntity(EntityType<? extends MagpieEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 28.0)
                .add(Attributes.MOVEMENT_SPEED, 0.42)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.ARMOR, 2.0);
    }

    public void configure(int plot, int band, boolean key, BlockPos threshold) {
        this.hauntPlot = plot;
        this.actBand = Math.max(0, band);
        this.carriesKey = key;
        this.escapeTarget = threshold.immutable();
        setPersistenceRequired();
    }

    public boolean carriesKey() {
        return carriesKey;
    }

    public int actBand() {
        return actBand;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 12.0F, 1.15, 1.45));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (escapeTarget == null || !(level() instanceof ServerLevel serverLevel)) return;
        Vec3 goal = Vec3.atBottomCenterOf(escapeTarget);
        if (distanceToSqr(goal) <= ESCAPE_RADIUS_SQR) {
            if (carriesKey && hauntPlot >= 0) {
                HauntData.get(serverLevel.getServer()).markHoardStolen(hauntPlot);
            }
            serverLevel.playSound(null, blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 0.9F, 1.3F);
            serverLevel.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.8, getZ(), 18, 0.35, 0.5, 0.35, 0.02);
            discard();
            return;
        }
        // Only run once a player is nearby or after taking a hit
        Player near = serverLevel.getNearestPlayer(this, 24.0);
        if (near == null && getLastHurtByMob() == null) return;

        if (!getNavigation().isInProgress()) {
            getNavigation().moveTo(goal.x, goal.y, goal.z, 1.3);
        }
        // Slip through walls toward the threshold when blocked
        if (horizontalCollision || ++phaseTicks >= PHASE_INTERVAL) {
            phaseTicks = 0;
            Vec3 delta = goal.subtract(position());
            double horiz = Math.hypot(delta.x, delta.z);
            if (horiz > 0.5 && horizontalCollision) {
                double nx = getX() + (delta.x / horiz) * 1.4;
                double nz = getZ() + (delta.z / horiz) * 1.4;
                double ny = getY() + Math.signum(delta.y) * Math.min(1.0, Math.abs(delta.y));
                BlockPos dest = BlockPos.containing(nx, ny, nz);
                if (serverLevel.isEmptyBlock(dest) && serverLevel.isEmptyBlock(dest.above())) {
                    teleportTo(nx, ny, nz);
                    serverLevel.playSound(null, dest, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.45F, 1.5F);
                    serverLevel.sendParticles(ParticleTypes.PORTAL, nx, ny + 0.8, nz, 8, 0.25, 0.4, 0.25, 0.02);
                }
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        MinecraftServer server = level.getServer();
        Optional<ResourceKey<LootTable>> key = Haunts.delveGoodsTable(server, actBand);
        if (key.isEmpty()) return;
        LootTable table = server.reloadableRegistries().getLootTable(key.get());
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, position())
                .create(LootContextParamSets.CHEST);
        int rolls = carriesKey ? 2 : 1;
        for (int i = 0; i < rolls; i++) {
            for (ItemStack stack : table.getRandomItems(params)) {
                if (!stack.isEmpty()) spawnAtLocation(stack);
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public UUID lookSeed() {
        return getUUID();
    }

    @Override
    public String outfit() {
        return "magpie";
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("HauntPlot", hauntPlot);
        tag.putInt("ActBand", actBand);
        tag.putBoolean("CarriesKey", carriesKey);
        if (escapeTarget != null) {
            tag.putInt("EscX", escapeTarget.getX());
            tag.putInt("EscY", escapeTarget.getY());
            tag.putInt("EscZ", escapeTarget.getZ());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        hauntPlot = tag.contains("HauntPlot") ? tag.getInt("HauntPlot") : -1;
        actBand = tag.contains("ActBand") ? tag.getInt("ActBand") : 2;
        carriesKey = !tag.contains("CarriesKey") || tag.getBoolean("CarriesKey");
        if (tag.contains("EscX")) {
            escapeTarget = new BlockPos(tag.getInt("EscX"), tag.getInt("EscY"), tag.getInt("EscZ"));
        }
    }
}
