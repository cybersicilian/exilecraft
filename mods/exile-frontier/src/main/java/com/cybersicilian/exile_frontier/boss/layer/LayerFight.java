package com.cybersicilian.exile_frontier.boss.layer;

import com.cybersicilian.exile_frontier.boss.ArenaSeal;
import com.cybersicilian.exile_frontier.boss.AttackDirector;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A Frontier fight laid over a mob that is not ours (DESIGN-CALLS, "The vanilla reworks are layers", 2026-12-13): the
 * Warden, the Wither and the Ender Dragon stay vanilla's entities, and the four Meridian Keepers stay the tagged mobs
 * Integrated Aether's trial spawners make, so gateways, the egg, advancements, Wither: Reincarnated and the Aether's own
 * code keep working. The fight is this object: its phases, tells, arena, fight blocks and drops, kept in the level's
 * {@link LayerFights} under the mob's id and driven from NeoForge's events. It gives a layered mob what
 * {@code FrontierBoss} gives ours: the {@link AttackDirector}'s spacing, wind-ups with ground tells, the boss bar with
 * the Resonance mode in it, Hollow's {@link ArenaSeal}, and a reset when the arena stands empty.
 *
 * <p>A layer has no attack attribute scaled to its act, so a blow's weight is a share of the struck player's own health
 * ({@link #strike}), as the Valkyrie Queen's layer does it; group health is Exile Core's party scaling, which already
 * scales these mobs on a hit.
 */
public abstract class LayerFight {
    /** The mob this fight is laid over. */
    public final UUID boss;
    protected BlockPos centre = BlockPos.ZERO;
    protected int phase = 1;
    /** Ticks this fight has run with its mob loaded. */
    protected int age;
    public final AttackDirector director = new AttackDirector();
    public final ArenaSeal seal;
    private final List<Windup> windups = new ArrayList<>();
    private final ServerBossEvent bar;
    private int empty;
    /** Ticks its mob has been missing from the level ({@link LayerFights} ends a fight whose mob is gone). */
    int absent;

    private static final class Windup {
        final int total;
        int left;
        final @Nullable GroundTell mark;
        final Runnable land;

        Windup(int ticks, @Nullable GroundTell mark, Runnable land) {
            this.total = Math.max(1, ticks);
            this.left = this.total;
            this.mark = mark;
            this.land = land;
        }
    }

    protected LayerFight(UUID boss, BossEvent.BossBarColor colour, BossEvent.BossBarOverlay overlay, double sealRadius) {
        this.boss = boss;
        this.bar = new ServerBossEvent(net.minecraft.network.chat.Component.empty(), colour, overlay);
        this.seal = new ArenaSeal(sealRadius);
    }

    /** The name its factory is registered under ({@link LayerFights#kind}) and saved with. */
    public abstract String kind();

    /** Players this near the centre, seen from above, are in the fight. */
    protected abstract double reach();

    /** One tick of the fight, after the wind-ups. */
    protected abstract void run(ServerLevel level, Mob mob, long now);

    /** Whether the layer shows its own boss bar (false for a mob that already has one, as the Ender Dragon does). */
    protected boolean ownBar() {
        return true;
    }

    /** Ticks the arena may stand empty before {@link #emptied}. */
    protected int resetAfter() {
        return 200;
    }

    /** Nobody has stood in the arena for {@link #resetAfter} ticks: put the fight back. */
    protected void emptied(ServerLevel level, Mob mob) {
    }

    /** What a hit on the mob comes to (0 refuses it). */
    public float bossHurt(ServerLevel level, Mob mob, DamageSource source, float amount) {
        return amount;
    }

    /** What a hit on a player in this fight comes to (0 refuses it). */
    public float playerHurt(ServerLevel level, ServerPlayer player, DamageSource source, float amount) {
        return amount;
    }

    /** The mob died: drops and flags. {@link #ended} follows. */
    public void bossDied(ServerLevel level, Mob mob, DamageSource source) {
    }

    /** The fight is over, won, reset or lost with its mob: give the arena back. */
    public void ended(ServerLevel level) {
        bar.removeAllPlayers();
        seal.open();
        windups.clear();
        director.clear();
    }

    /** A block was placed in the level while this fight runs; the fight says whether it was in its ground. */
    public void placed(ServerLevel level, BlockPos pos, @Nullable Entity by) {
    }

    /** Whether {@code by} may break the block at {@code pos} while this fight runs. */
    public boolean mayBreak(ServerLevel level, BlockPos pos, Player by) {
        return true;
    }

    public BlockPos centre() {
        return centre;
    }

    public int phase() {
        return phase;
    }

    /** Whether {@code at} is in the fight's ground, seen from above. */
    public boolean holds(Vec3 at) {
        return flat(at) <= reach() * reach();
    }

    /** Squared distance from the centre, seen from above. */
    public double flat(Vec3 at) {
        double dx = at.x - (centre.getX() + 0.5), dz = at.z - (centre.getZ() + 0.5);
        return dx * dx + dz * dz;
    }

    public Vec3 centreVec() {
        return Vec3.atBottomCenterOf(centre);
    }

    /** The living, non-spectating players in the fight's ground. */
    public List<ServerPlayer> fighters(ServerLevel level) {
        return level.getPlayers(p -> p.isAlive() && !p.isSpectator() && holds(p.position()));
    }

    public boolean dissonant(ServerLevel level) {
        return Resonance.dissonant(level.getServer());
    }

    public boolean hollow(ServerLevel level) {
        return Resonance.hollow(level.getServer());
    }

    /** Shows {@code mark} for {@code ticks}, then lands the blow. */
    public void windup(int ticks, @Nullable GroundTell mark, Runnable land) {
        windups.add(new Windup(ticks, mark, land));
    }

    /** Drops every blow still winding up (a reset, a set piece that clears the floor). */
    public void dropBlows() {
        windups.clear();
        director.clear();
    }

    public boolean windingUp() {
        return !windups.isEmpty();
    }

    /**
     * One of the fight's blows on a player: {@code share} of their health, of the named Frontier damage type
     * ({@code data/exile_frontier/damage_type/<name>.json}). A raised shield halves it when {@code blockable}.
     */
    public boolean strike(Mob mob, Player player, String name, float share, boolean blockable) {
        float damage = player.getMaxHealth() * share;
        if (blockable && player.isBlocking()) damage *= 0.5F;
        boolean hit = player.hurt(com.cybersicilian.exile_frontier.boss.BossDamage.blow(mob, name), damage);
        if (hit) director.hitTaken(player, damage, player.level().getGameTime());
        return hit;
    }

    /** Rolls {@code table} for the mob's fall and drops what it gives at {@code at}. */
    public void drop(ServerLevel level, Mob mob, DamageSource source, ResourceLocation table, Vec3 at) {
        LootTable loot = level.getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, table));
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, mob)
                .withParameter(LootContextParams.ORIGIN, at)
                .withParameter(LootContextParams.DAMAGE_SOURCE, source)
                .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, source.getEntity())
                .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, source.getDirectEntity())
                .create(LootContextParamSets.ENTITY);
        loot.getRandomItems(params, mob.getLootTableSeed(), stack -> {
            ItemEntity item = new ItemEntity(level, at.x, at.y + 0.5, at.z, stack);
            item.setDefaultPickUpDelay();
            item.setGlowingTag(true);
            level.addFreshEntity(item);
        });
    }

    final void tick(ServerLevel level, Mob mob) {
        absent = 0;
        age++;
        long now = level.getGameTime();
        List<ServerPlayer> in = fighters(level);
        if (ownBar()) showBar(level, mob);
        boolean hollow = hollow(level);
        if (hollow && !in.isEmpty() && !(mob.getTarget() instanceof Player)) mob.setTarget(in.get(0));
        seal.anchorAt(centreVec());
        seal.tick(mob, hollow);
        if (in.isEmpty()) {
            if (++empty >= resetAfter()) {
                empty = 0;
                emptied(level, mob);
            }
        } else {
            empty = 0;
        }
        Iterator<Windup> it = new ArrayList<>(windups).iterator();
        while (it.hasNext()) {
            Windup w = it.next();
            if (!windups.contains(w)) continue; // dropped by a blow that landed this tick
            w.left--;
            if (w.mark != null) w.mark.draw(level, 1.0 - w.left / (double) w.total);
            if (w.left <= 0) {
                windups.remove(w);
                w.land.run();
            }
        }
        run(level, mob, now);
    }

    private void showBar(ServerLevel level, Mob mob) {
        bar.setName(Resonance.barName(mob));
        bar.setProgress(Math.max(0.0F, Math.min(1.0F, mob.getHealth() / mob.getMaxHealth())));
        double far = (reach() + 16.0) * (reach() + 16.0);
        for (ServerPlayer p : level.players()) {
            if (flat(p.position()) <= far) bar.addPlayer(p);
            else bar.removePlayer(p);
        }
    }

    /** Whether {@code at} stands in {@code lane}, seen from above: the drawn lane is the hitbox. */
    public static boolean inLane(com.cybersicilian.exile_frontier.boss.GroundLane lane, Vec3 at) {
        Vec3 along = lane.to().subtract(lane.from());
        double len = Math.sqrt(along.x * along.x + along.z * along.z);
        if (len < 1.0E-3) return false;
        double dx = along.x / len, dz = along.z / len;
        double rx = at.x - lane.from().x, rz = at.z - lane.from().z;
        double t = rx * dx + rz * dz;
        return t >= 0 && t <= len && Math.abs(rx * dz - rz * dx) <= lane.halfWidth();
    }

    /** The mob's share of health left, 0 to 1. */
    public static float health(Mob mob) {
        return mob.getHealth() / mob.getMaxHealth();
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Centre", centre.asLong());
        tag.putInt("Phase", phase);
        tag.putInt("Age", age);
        return tag;
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        centre = BlockPos.of(tag.getLong("Centre"));
        phase = Math.max(1, tag.getInt("Phase"));
        age = tag.getInt("Age");
    }
}
