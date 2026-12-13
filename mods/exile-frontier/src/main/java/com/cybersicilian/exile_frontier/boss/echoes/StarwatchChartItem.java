package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.boss.echoes.EchoesRig.Echo;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowRift;
import com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarEntity;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A Starwatch chart (docs/bosses/21-echoes.md § Summon; #3454): the Starwatch's record of where one star was rung
 * from, one kind an Echo. Unrolled on the Landing in the Dark Realm once the Hollow Star has fallen, it carries
 * everyone on the Landing to that Echo's shard, {@value #OUT} blocks out, and the Echo rises from its well there,
 * laying the shard as it does. The chart is spent when the Echo rises. An Echo left unbeaten rests at its well, so
 * a chart unrolled while it lives is not spent: it only carries the group back to it.
 *
 * <p>From a shard, sneaking at its well for {@value #LEAVE} ticks carries a player back to the Landing.
 */
public final class StarwatchChartItem extends Item {
    static final int OUT = 200, LEAVE = 40;
    /** Who may unroll it: within this of the Landing's middle. Who goes: the same. */
    static final double ON_LANDING = 12.0, WELL_REACH = 1.5;
    private final Echo echo;

    public StarwatchChartItem(Echo echo, Properties properties) {
        super(properties);
        this.echo = echo;
    }

    /** Where an Echo's well is in the Dark Realm: west, north and east of the Landing, the Star having hung south. */
    public static Vec3 well(Echo echo) {
        Vec3 l = HollowRift.LANDING;
        return switch (echo) {
            case FALL -> l.add(-OUT, 0.0, 0.0);
            case CHORD -> l.add(0.0, 0.0, -OUT);
            case VOICE -> l.add(OUT, 0.0, 0.0);
        };
    }

    /** Where the {@code i}th of {@code n} travellers is set down: a ring of radius 8 round the well, 3 up. */
    static Vec3 place(Echo echo, int i, int n) {
        double a = Math.PI * 2.0 * i / Math.max(1, n);
        return well(echo).add(Math.cos(a) * 8.0, 3.0, Math.sin(a) * 8.0);
    }

    static boolean onLanding(Vec3 at) {
        double dx = at.x - HollowRift.LANDING.x, dz = at.z - HollowRift.LANDING.z;
        return dx * dx + dz * dz <= ON_LANDING * ON_LANDING && Math.abs(at.y - HollowRift.LANDING.y) <= 6.0;
    }

    private static EntityType<EchoEntity> type(Echo echo) {
        return switch (echo) {
            case FALL -> FrontierRegistries.REMEMBERED_FALL.get();
            case CHORD -> FrontierRegistries.BROKEN_CHORD.get();
            case VOICE -> FrontierRegistries.FIRST_VOICE.get();
        };
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
        ItemStack chart = player.getItemInHand(hand);
        if (!(world instanceof ServerLevel level) || !(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.sidedSuccess(chart, world.isClientSide);
        }
        BlockPos here = sp.blockPosition();
        if (level.dimension() != HollowRift.REALM || !onLanding(sp.position())) {
            Cue.no(sp, here, Why.PLACE);
            return InteractionResultHolder.fail(chart);
        }
        if (!FoundryData.get(level.getServer()).hasFlag(HollowStarEntity.FLAG)) {
            Cue.no(sp, here, Why.TIME); // the Star still holds them
            return InteractionResultHolder.fail(chart);
        }
        Vec3 well = well(echo);
        level.getChunk(BlockPos.containing(well));
        boolean lives = !level.getEntitiesOfClass(EchoEntity.class, new AABB(well, well).inflate(64.0),
                e -> e.isAlive() && e.echo() == echo).isEmpty();
        if (!lives) {
            EchoEntity risen = type(echo).create(level);
            if (risen == null) return InteractionResultHolder.fail(chart);
            risen.moveTo(well.x, well.y, well.z, 0.0F, 0.0F);
            level.addFreshEntity(risen); // it lays its shard where it rises
            if (!sp.getAbilities().instabuild) chart.shrink(1);
        }
        List<ServerPlayer> group = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && onLanding(p.position()));
        level.playSound(null, here, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.5F, 0.7F);
        for (int i = 0; i < group.size(); i++) {
            ServerPlayer p = group.get(i);
            Vec3 to = place(echo, i, group.size());
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0, p.getZ(), 20, 0.3, 0.8, 0.3, 0.05);
            p.stopRiding();
            p.fallDistance = 0.0F;
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false)); // set down, not dropped
            p.teleportTo(level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
        }
        return InteractionResultHolder.consume(chart);
    }

    /** The way back from a shard: each tick, whoever has sneaked at a well long enough goes to the Landing. */
    static void tickWells(ServerLevel realm, java.util.Map<java.util.UUID, Integer> leaving) {
        java.util.Set<java.util.UUID> here = new java.util.HashSet<>();
        for (Echo echo : Echo.values()) {
            Vec3 well = well(echo);
            for (ServerPlayer p : realm.getPlayers(q -> q.isAlive() && q.isShiftKeyDown()
                    && Math.abs(q.getX() - well.x) <= WELL_REACH && Math.abs(q.getZ() - well.z) <= WELL_REACH
                    && Math.abs(q.getY() - well.y) <= 8.0)) {
                here.add(p.getUUID());
                if (leaving.merge(p.getUUID(), 1, Integer::sum) < LEAVE) continue;
                leaving.remove(p.getUUID());
                p.fallDistance = 0.0F;
                p.teleportTo(realm, HollowRift.LANDING.x, HollowRift.LANDING.y + 1.0, HollowRift.LANDING.z, p.getYRot(), 0.0F);
            }
        }
        leaving.keySet().retainAll(here);
    }
}
