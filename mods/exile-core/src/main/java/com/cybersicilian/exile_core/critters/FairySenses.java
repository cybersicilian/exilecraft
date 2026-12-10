package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.BlockSense;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What a fed fairy lends its keeper (#1176; Ian, 2026-12-04: "a fed fairy gives light and one sense per colour"). The
 * fairy itself feeds, follows and lights (Terramity's {@code FairyEntity}; the pink one's sense is its brighter
 * light). Here, a kept fairy within {@link #REACH} blocks of its keeper (an {@link OwnableEntity} whose owner is the
 * player) lends the sense its entity tag names, shown to the keeper alone, every two seconds:
 * <ul>
 *   <li>{@link #ORE} (the blue fairy): ores within {@link #ORE_REACH} blocks glint, through stone, as Geode Sense's
 *       crystals do ({@link BlockSense}).</li>
 *   <li>{@link #HIDDEN} (the green fairy): invisible creatures and foes out of sight within {@link #HIDDEN_REACH}
 *       blocks shimmer where they are, as the clearsight draught shows them.</li>
 * </ul>
 * Data decides which fairy gives which sense, so a new companion joins by its tag.
 */
public final class FairySenses {
    public static final TagKey<EntityType<?>> ORE = tag("fairy_senses/ore");
    public static final TagKey<EntityType<?>> HIDDEN = tag("fairy_senses/hidden");
    static final int REACH = 16, ORE_REACH = 12, HIDDEN_REACH = 24, MOST = 16, EVERY = 40;

    private FairySenses() {}

    private static TagKey<EntityType<?>> tag(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    public static void init() { NeoForge.EVENT_BUS.addListener(FairySenses::onTick); }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0 || !p.isAlive() || p.isSpectator()) return;
        boolean ore = false, hidden = false;
        for (Mob m : kept(p)) {
            ore |= m.getType().is(ORE);
            hidden |= m.getType().is(HIDDEN);
        }
        if (ore) ores(p);
        if (hidden) hidden(p);
    }

    /** The player's kept companions near them. */
    static List<Mob> kept(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(REACH),
                m -> m.isAlive() && m instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID())
                        && (m.getType().is(ORE) || m.getType().is(HIDDEN)));
    }

    private static void ores(ServerPlayer p) {
        for (BlockPos b : BlockSense.near(p.serverLevel(), p.blockPosition(), ORE_REACH, s -> s.is(Tags.Blocks.ORES), MOST)) {
            show(p, ParticleTypes.WAX_ON, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 2);
        }
    }

    private static void hidden(ServerPlayer p) {
        for (LivingEntity l : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(HIDDEN_REACH),
                l -> l != p && l.isAlive() && (l.isInvisible() || (l instanceof Enemy && !p.hasLineOfSight(l))))) {
            show(p, ParticleTypes.ENCHANT, l.getX(), l.getY() + l.getBbHeight() / 2, l.getZ(), 6);
        }
    }

    private static void show(ServerPlayer p, ParticleOptions kind, double x, double y, double z, int n) {
        ServerLevel level = p.serverLevel();
        level.sendParticles(p, kind, true, x, y, z, n, 0.3, 0.3, 0.3, 0);
    }
}
