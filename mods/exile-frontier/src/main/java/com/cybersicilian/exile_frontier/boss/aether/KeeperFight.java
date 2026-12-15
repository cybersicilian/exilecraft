package com.cybersicilian.exile_frontier.boss.aether;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.layer.LayerFight;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What the four Meridian Keepers' fights share (docs/bosses/aether-side-bosses.md § The frame: the Stopped Clock;
 * #734). Integrated Aether's Keepers are tagged mobs from trial spawners (a breeze, a bogged, a blaze, an Aether
 * valkyrie); each fight is laid over the tagged mob ({@link LayerFight}), so the spawner's eject, the mod's
 * no-friendly-fire rule and its advancements keep working. The summit hall is the arena, centred where the Keeper
 * came out of its cell: dragged out, it comes home; empty for 400 ticks, the fight is put back; placed blocks crack
 * after 40 ticks; what a fight builds in the dome goes when it ends.
 *
 * <p><b>The waking is split here, in code</b> (the jar opens all four cells at once, and its structure file cannot be
 * edited on this machine): a Keeper stays <b>dormant</b> in its cell, still and unhurt, until its act is open (Winds
 * and Tides at Act 6, Suns and the Meridian at Act 7, once the Warden has fallen) and no other Keeper is awake in the
 * hall. They wake one at a time, in that order.
 */
public abstract class KeeperFight extends LayerFight {
    /** The hall's half-width, the leash, and how near another Keeper's hall counts as the same one. */
    static final double HALL = 13.5, LEASH = 18.0, SAME_HALL = 48.0;
    static final String TAG = "integrated_aether.keeper_of_";
    private static final ResourceLocation REWARD = ExileFrontier.id("entities/keeper_reward");

    protected boolean dormant = true;
    protected int stateTicks;
    /** Blocks players set down in the hall: each cracks and goes. */
    protected final FightBlocks.Laid placed = new FightBlocks.Laid((level, pos, early) -> level.destroyBlock(pos, false));

    protected KeeperFight(UUID boss, BossEvent.BossBarColor colour) {
        super(boss, colour, BossEvent.BossBarOverlay.NOTCHED_6, HALL + 4.0);
    }

    /** Lays {@code fight} over a Keeper as it leaves its spawner: the hall is centred where it stands. */
    static <T extends KeeperFight> T begin(ServerLevel level, Mob mob, T fight) {
        fight.centre = mob.blockPosition();
        AttributeInstance scale = mob.getAttribute(Attributes.SCALE);
        if (scale != null) scale.setBaseValue(fight.scale());
        mob.setPersistenceRequired();
        mob.setNoAi(true);
        // Ian, 2026-12-13 (#734): the four are the Hands ("Hand of Winds"); the jar's tag and our kinds still say keeper.
        mob.setCustomName(Component.translatable("entity.exile_frontier.hand." + fight.kind()));
        LayerFights.of(level).begin(fight);
        return fight;
    }

    /** A block of another mod by its id, or {@code fallback} when that mod is not here. */
    static Block block(String id, Block fallback) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElse(fallback);
    }

    /** Its place in the waking order: Winds, Tides, Suns, the Meridian. */
    abstract int order();

    /** The act its Hour belongs to. */
    abstract int act();

    /** The size it is drawn and struck at (the jar's 1.4 to 1.6 is small for a boss). */
    abstract float scale();

    /** Whether vanilla's own brain runs under this fight once it is awake. */
    abstract boolean ownBrain();

    /** One tick of the fight, awake. */
    abstract void fight(ServerLevel level, Mob mob, long now, List<ServerPlayer> in);

    /** Takes the fight's own blocks out of the dome and clears its timers ({@code mob} is null once it is gone). */
    abstract void reset(ServerLevel level, @Nullable Mob mob);

    /** Awake, for the first time or again after a reset: the dome is reshaped for the fight. */
    void woke(ServerLevel level, Mob mob, long now) {
    }

    @Override
    protected double reach() {
        return HALL + 5.5; // the hall is square: its corners are 19 blocks from the middle
    }

    @Override
    protected int resetAfter() {
        return 400;
    }

    @Override
    protected boolean ownBar() {
        return !dormant; // a Keeper asleep in its cell shows no bar
    }

    public boolean dormant() {
        return dormant;
    }

    double floor() {
        return centre.getY();
    }

    Vec3 home() {
        return centreVec();
    }

    boolean inHall(Vec3 at) {
        return Math.abs(at.x - (centre.getX() + 0.5)) <= HALL && Math.abs(at.z - (centre.getZ() + 0.5)) <= HALL;
    }

    /** Sets it {@code speed} blocks nearer {@code to}; true once it is there. */
    static boolean glide(Mob mob, Vec3 to, double speed) {
        Vec3 d = to.subtract(mob.position());
        mob.setDeltaMovement(Vec3.ZERO);
        if (d.lengthSqr() <= speed * speed) {
            mob.setPos(to);
            return true;
        }
        mob.setPos(mob.position().add(d.normalize().scale(speed)));
        return false;
    }

    static void face(Mob mob, Vec3 toward) {
        Vec3 d = toward.subtract(mob.position());
        if (d.x * d.x + d.z * d.z < 1.0E-4) return;
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.yBodyRot = yaw;
    }

    void shove(ServerPlayer player, Vec3 from, double strength, long now) {
        if (director.inGrace(player.getUUID(), now)) return;
        player.knockback(strength, from.x - player.getX(), from.z - player.getZ());
        player.hurtMarked = true;
        director.grace(player.getUUID(), now);
    }

    private boolean mayWake(ServerLevel level) {
        if (act() >= 7 && !FoundryData.get(level.getServer()).hasFlag("boss/warden")) return false;
        for (LayerFight other : LayerFights.of(level).all()) {
            if (other == this || !(other instanceof KeeperFight keeper)) continue;
            if (keeper.centre.distSqr(centre) > SAME_HALL * SAME_HALL) continue;
            if (!keeper.dormant || keeper.order() < order() && keeper.mayWakeAlone(level)) return false;
        }
        return true;
    }

    private boolean mayWakeAlone(ServerLevel level) {
        return act() < 7 || FoundryData.get(level.getServer()).hasFlag("boss/warden");
    }

    @Override
    protected final void run(ServerLevel level, Mob mob, long now) {
        stateTicks++;
        placed.tick(level);
        if (dormant) {
            mob.setNoAi(true);
            if (age % 20 == 0 && !fighters(level).isEmpty() && mayWake(level)) {
                dormant = false;
                stateTicks = 0;
                mob.setNoAi(!ownBrain());
                BossSound.play(level, mob.position(), "boss.keeper.wake", 3.0F, 1.0F);
                woke(level, mob, now);
            }
            return;
        }
        if (!inHall(mob.position()) && flat(mob.position()) > LEASH * LEASH) { // dragged out: it comes home
            mob.teleportTo(home().x, home().y, home().z);
            mob.heal(mob.getMaxHealth() * 0.02F);
        }
        fight(level, mob, now, fighters(level));
    }

    @Override
    protected void emptied(ServerLevel level, Mob mob) {
        if (dormant) return;
        dropBlows();
        placed.undoAll(level);
        reset(level, mob);
        phase = 1;
        stateTicks = 0;
        mob.setHealth(mob.getMaxHealth());
        mob.teleportTo(home().x, home().y, home().z);
        mob.setNoAi(!ownBrain());
        woke(level, mob, level.getGameTime());
    }

    @Override
    public float bossHurt(ServerLevel level, Mob mob, DamageSource source, float amount) {
        if (!dormant) return amount;
        if (source.getEntity() instanceof ServerPlayer player) Cue.no(player, mob, Why.TIME);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, mob.getX(), mob.getY() + 1.0, mob.getZ(), 4, 0.3, 0.5, 0.3, 0.0);
        return 0.0F;
    }

    @Override
    public void bossDied(ServerLevel level, Mob mob, DamageSource source) {
        // The spawner ejects the medals or the key; the fight adds a gem a player and the coins, and then the
        // Keeper's own table (entities/<kind>): its Dissonant-only modifier crystal (#3455).
        Vec3 at = new Vec3(mob.getX(), Math.max(mob.getY(), floor()), mob.getZ());
        drop(level, mob, source, REWARD, at);
        drop(level, mob, source, ExileFrontier.id("entities/" + kind()), at);
    }

    @Override
    public void ended(ServerLevel level) {
        super.ended(level);
        placed.undoAll(level);
        Entity mob = level.getEntity(boss);
        reset(level, mob instanceof Mob m ? m : null);
    }

    @Override
    public void placed(ServerLevel level, BlockPos pos, @Nullable Entity by) {
        if (dormant || !(by instanceof Player) || !inHall(Vec3.atCenterOf(pos)) || Math.abs(pos.getY() - centre.getY()) > 40) return;
        if (keepsPlaced(level, pos)) return;
        placed.lay(pos, level.getGameTime() + 40);
        level.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.0);
    }

    /** Whether a block a player placed at {@code pos} is left alone (the Meridian's torches). */
    boolean keepsPlaced(ServerLevel level, BlockPos pos) {
        return false;
    }

    /** Sets {@code state} at {@code pos} for the fight, only where the hall is open there. */
    static boolean build(ServerLevel level, FightBlocks.Laid into, BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (!level.isLoaded(pos) || !level.getBlockState(pos).canBeReplaced()) return false;
        into.place(level, pos, state, Long.MAX_VALUE);
        return true;
    }

    /** What undoing a fight-built block does: it goes, if it is still the block the fight put there. */
    static FightBlocks.Laid built(Block... kinds) {
        return new FightBlocks.Laid((level, pos, early) -> {
            for (Block kind : kinds) {
                if (level.getBlockState(pos).is(kind)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    return;
                }
            }
        });
    }

    @Override
    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = super.save(registries);
        tag.putBoolean("Dormant", dormant);
        placed.save(tag, "Placed");
        return tag;
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        dormant = tag.getBoolean("Dormant");
        placed.load(tag, "Placed");
    }
}
