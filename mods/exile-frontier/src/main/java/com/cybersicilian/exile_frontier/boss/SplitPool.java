package com.cybersicilian.exile_frontier.boss;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;

/**
 * A boss's health shared with fragments of it (docs/bosses/03-splinter-matriarch.md § Build plan): while the pool is
 * open, every fragment lost takes {@link #share} of the boss's max health from it, and all of them together never more
 * than {@link #cap}. The take goes straight to the boss's health, so it lands while the boss itself is shielded (a
 * boss scattered into pieces can't be hit), and it never takes the boss's last point: fragments wear a boss down, they
 * don't kill it.
 *
 * <p>The Splinter Matriarch's shatter opens one at 0.5% a splinter, 12% at most; the Ooze Regent's shed slimes want
 * the same. Shares are of max health, so they scale with the boss's party and level scaling.
 */
public final class SplitPool {
    private final float share, cap;
    /** What this opening has taken so far, as a share of max health. */
    private float taken;
    private boolean open;

    /**
     * @param share what one fragment lost takes, as a share of the boss's max health
     * @param cap the most every fragment of one opening takes together, as a share of max health
     */
    public SplitPool(float share, float cap) {
        this.share = share;
        this.cap = cap;
    }

    /** Opens the pool afresh: nothing taken yet. */
    public void open() {
        open = true;
        taken = 0.0F;
    }

    /** Closes it: fragments lost from now on take nothing. */
    public void close() {
        open = false;
    }

    public boolean isOpen() {
        return open;
    }

    /** What this opening has taken, as a share of max health. */
    public float taken() {
        return taken;
    }

    /**
     * One fragment lost: takes its share from {@code boss}, short of the cap and of the boss's last point. Returns the
     * health taken (0 with the pool closed, the cap reached or the boss dead).
     */
    public float lose(LivingEntity boss) {
        if (!open || !boss.isAlive() || boss.level().isClientSide) return 0.0F;
        float max = boss.getMaxHealth();
        float take = Math.min(share, cap - taken) * max;
        take = Math.min(take, boss.getHealth() - 1.0F);
        if (take <= 0.0F) return 0.0F;
        taken += take / max;
        boss.setHealth(boss.getHealth() - take);
        return take;
    }

    public void save(CompoundTag tag, String key) {
        CompoundTag pool = new CompoundTag();
        pool.putBoolean("Open", open);
        pool.putFloat("Taken", taken);
        tag.put(key, pool);
    }

    public void load(CompoundTag tag, String key) {
        CompoundTag pool = tag.getCompound(key);
        open = pool.getBoolean("Open");
        taken = pool.getFloat("Taken");
    }
}
