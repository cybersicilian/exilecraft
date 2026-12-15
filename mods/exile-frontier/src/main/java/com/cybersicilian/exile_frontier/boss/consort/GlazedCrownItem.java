package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.registry.LoreItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Glazed Crown (docs/bosses/12-gleam-consort.md § Summon and arena; #3147, not compiled): congealed sky slime,
 * ender slime crystal and a lens, set on ender slime grass ({@link #BED}) to call the Gleam Consort. It refuses, with
 * a dull chime and the cue for "not yet" or "not here" and no words on the screen, until the stars have fallen (the
 * Ender Dragon's death) and unless {@link #ROOM} of the floor within the rim's reach is solid. The crown sinks into
 * the bed and the Consort rises out of it; a fight left unfinished leaves the crown on the bed again.
 */
public class GlazedCrownItem extends LoreItem {
    /** What it may be set on: ender slime grass, by tag ({@code exile_frontier:gleam_bed}) or by its name. */
    public static final TagKey<Block> BED = TagKey.create(Registries.BLOCK, ExileFrontier.id("gleam_bed"));
    static final double ROOM = 0.7;

    public GlazedCrownItem(Properties properties) {
        super(properties);
    }

    static boolean bed(BlockState state) {
        if (state.is(BED)) return true;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getPath().contains("ender") && id.getPath().endsWith("slime_grass");
    }

    /** The stars have fallen: the Ender Dragon has died in this world. */
    static boolean starsFallen(ServerLevel level) {
        ServerLevel end = level.getServer().getLevel(Level.END);
        EndDragonFight fight = end == null ? null : end.getDragonFight();
        return fight != null && fight.hasPreviouslyKilledDragon();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Player player = context.getPlayer();
        BlockPos on = context.getClickedPos();
        Why why = !bed(level.getBlockState(on)) ? Why.PLACE
                : !starsFallen(level) ? Why.TIME
                : !ConsortArena.room(level, on.above(), ROOM) ? Why.PLACE : null;
        if (why != null) {
            if (player instanceof ServerPlayer sp) {
                sp.playNotifySound(SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.6F, 0.8F);
                Cue.no(sp, why);
            }
            return InteractionResult.FAIL;
        }
        if (!level.getEntitiesOfClass(GleamConsortEntity.class, new AABB(on).inflate(GleamConsortEntity.PRESENT * 2.0)).isEmpty()) {
            return InteractionResult.FAIL; // one Consort an island
        }
        if (call(level, player, on.above()) == null) return InteractionResult.FAIL;
        context.getItemInHand().consume(1, player);
        return InteractionResult.CONSUME;
    }

    /** The summon's own half: the Consort rises out of the bed at {@code centre}, its rim with it. Null if none could be made. */
    public static @Nullable GleamConsortEntity call(ServerLevel level, @Nullable Player caller, BlockPos centre) {
        GleamConsortEntity consort = FrontierRegistries.GLEAM_CONSORT.get().create(level);
        if (consort == null) return null;
        Vec3 at = Vec3.atBottomCenterOf(centre);
        consort.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        consort.setCentre(centre);
        consort.setPersistenceRequired();
        if (caller != null && !caller.isCreative() && !caller.isSpectator()) consort.setTarget(caller);
        level.addFreshEntity(consort);
        consort.reveal();
        level.sendParticles(ConsortRig.fx(ConsortRig.P_DROP), at.x, at.y + 0.5, at.z, 40, 1.2, 0.3, 1.2, 0.05);
        return consort;
    }
}
