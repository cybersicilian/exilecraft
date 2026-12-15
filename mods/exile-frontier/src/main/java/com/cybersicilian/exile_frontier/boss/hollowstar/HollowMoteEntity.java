package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A Hollow mote (docs/bosses/20-hollow-star.md, Adds; #3200): a dark core with a thin blue-white rim that leaves the
 * Star's top cap from phase 2 and drifts at {@link #DRIFT} blocks a tick toward the nearest carrier, a faint dark
 * thread drawn to whoever it hunts. Touching a carried star knocks it loose (it hangs where it fell) and drinks 20 of
 * the carrier's mana. With nobody carrying it hangs off the nearest player and waits. One hit kills it, and it drops
 * nothing. Drawn in its own dust until its model; never saved (the Star sends more).
 */
public class HollowMoteEntity extends Entity {
    static final double DRIFT = 0.1, TOUCH = 1.0, WAIT_AT = 5.0;
    static final float DRINK = 20.0F;
    static final int LIFE = 1200;

    private @Nullable UUID star;

    public HollowMoteEntity(EntityType<? extends HollowMoteEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    private static @Nullable HollowMoteEntity leave(ServerLevel level, HollowStarEntity owner, Vec3 at) {
        HollowMoteEntity m = HollowRegistry.HOLLOW_MOTE.get().create(level);
        if (m == null) return null;
        m.star = owner.getUUID();
        m.moveTo(at);
        level.addFreshEntity(m);
        BossSound.play(level, at, HollowStarRig.S_MOTE_DRIFT, 2.0F, 1.0F);
        return m;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        Entity owner = star == null ? null : server.getEntity(star);
        if (!(owner instanceof HollowStarEntity s) || !s.isAlive() || tickCount > LIFE) {
            discard();
            return;
        }
        if (s.inScene()) return; // it hangs through the Star's scenes, as the loose stars do
        List<Player> fighters = s.fighters(server);
        Player carrier = nearest(fighters.stream().filter(p -> s.hoard().laden(p)).toList());
        Player hunted = carrier != null ? carrier : nearest(fighters);
        if (hunted != null) {
            Vec3 goal = hunted.position().add(0.0, hunted.getBbHeight() + 0.4, 0.0);
            Vec3 to = goal.subtract(position());
            double len = to.length();
            if (carrier != null && len <= TOUCH) {
                drink(server, s, carrier);
                return;
            }
            if (len > (carrier != null ? 1.0E-3 : WAIT_AT)) setPos(position().add(to.scale(Math.min(DRIFT, len) / len)));
            if (tickCount % 4 == 0) thread(server, goal);
        }
        if (tickCount % 2 == 0) {
            server.sendParticles(HollowStarRig.DUST, getX(), getY() + 0.3, getZ(), 2, 0.12, 0.12, 0.12, 0.0);
            server.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), getX(), getY() + 0.3, getZ(), 1, 0.22, 0.22, 0.22, 0.0);
        }
    }

    private @Nullable Player nearest(List<Player> players) {
        Player best = null;
        for (Player p : players) if (best == null || p.distanceToSqr(this) < best.distanceToSqr(this)) best = p;
        return best;
    }

    /** The faint dark thread to whoever it hunts: a mote of dust every block and a half, 16 blocks at most. */
    private void thread(ServerLevel level, Vec3 goal) {
        Vec3 from = position().add(0.0, 0.3, 0.0), to = goal.subtract(from);
        int n = (int) Math.min(10, to.length() / 1.5);
        for (int i = 1; i <= n; i++) {
            Vec3 p = from.add(to.normalize().scale(i * 1.5));
            level.sendParticles(HollowStarRig.fx(HollowStarRig.P_MOTE), p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** It reached a carried star: the star is knocked loose, the carrier's mana is drunk, and the mote is spent. */
    private void drink(ServerLevel level, HollowStarEntity s, Player carrier) {
        s.hoard().dropFrom(carrier);
        drain(carrier);
        BossSound.play(level, position(), HollowStarRig.S_MOTE_DRINK, 2.0F, 1.0F);
        level.sendParticles(HollowStarRig.DUST, getX(), getY() + 0.3, getZ(), 16, 0.3, 0.3, 0.3, 0.02);
        discard();
    }

    /**
     * Drinks {@link #DRINK} of {@code p}'s mana: Iron's Spellbooks' pool, read by name (the Frontier does not compile
     * against it). Without that mod there is no mana to drink, and the dropped star is the whole cost.
     */
    private static void drain(LivingEntity p) {
        try {
            Class<?> magic = Class.forName("io.redspace.ironsspellbooks.api.magic.MagicData");
            Object data = magic.getMethod("getPlayerMagicData", LivingEntity.class).invoke(null, p);
            float mana = ((Number) magic.getMethod("getMana").invoke(data)).floatValue();
            magic.getMethod("setMana", float.class).invoke(data, Math.max(0.0F, mana - DRINK));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError absent) {
            // no Iron's Spellbooks here, or its API moved: nothing to drink
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server) || isRemoved() || !(source.getEntity() instanceof Player)) return false;
        server.sendParticles(HollowStarRig.DUST, getX(), getY() + 0.3, getZ(), 12, 0.3, 0.3, 0.3, 0.1);
        server.sendParticles(HollowStarRig.fx(HollowStarRig.P_GLINT), getX(), getY() + 0.3, getZ(), 4, 0.2, 0.2, 0.2, 0.05);
        BossSound.play(server, position(), HollowStarRig.S_NULL_CLINK, 1.5F, 1.8F);
        discard();
        return true;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    /**
     * The Star's motes: from phase 2, two leave its top cap every {@link #EVERY} ticks, never more alive than
     * {@link #cap} allows (2 for one player, 4 up to four, 6 beyond).
     */
    static final class Swarm {
        static final int EVERY = 400, PAIR = 2;

        private final HollowStarEntity star;
        private final List<HollowMoteEntity> alive = new ArrayList<>();
        private int in = EVERY;

        Swarm(HollowStarEntity star) {
            this.star = star;
        }

        static int cap(int players) {
            return players <= 1 ? 2 : players <= 4 ? 4 : 6;
        }

        int alive() {
            alive.removeIf(Entity::isRemoved);
            return alive.size();
        }

        void tick(ServerLevel level, List<Player> fighters) {
            if (star.phase() < 2 || fighters.isEmpty() || star.windingUp() || --in > 0) return;
            in = EVERY;
            // Closed, they leave the top cap; open, the lid hangs 40 over the heart and they come down from it.
            Vec3 top = star.open() >= 2 ? star.heart().add(0.0, 30.0, 0.0) : star.centre().add(0.0, 12.6, 0.0);
            for (int i = 0; i < PAIR && alive() < cap(fighters.size()); i++) {
                HollowMoteEntity m = leave(level, star, top.add(i == 0 ? -1.5 : 1.5, 0.0, 0.0));
                if (m != null) alive.add(m);
            }
        }

        void clear() {
            for (HollowMoteEntity m : alive) m.discard();
            alive.clear();
        }
    }
}
