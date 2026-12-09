package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * A warband: small fighters a player sets down from a doll (Clay Soldiers first), owned by that player
 * ({@link OwnableEntity}). Summoning sets how many one player may field at once, {@link #cap}, counted within
 * {@link #RANGE} blocks of the player. One more is refused as it joins the level, with a line over the hotbar; the
 * doll that would have placed it stays in hand (the port's doll stops at a refused join). Constructs (Modular Golems)
 * keep their own slots (skills/summoning.json): a warband is the swarm, they are the few.
 *
 * <p>Generic by tag, so any mod's swarm can join: {@code #exile_core:warband} names the entity types counted. The
 * owner must be set before the entity joins. Kills by them train Summoning through {@code SkillActs.onMinionKill}
 * ({@code #exile_core:minions}, which holds the warband and the constructs).
 */
public final class Warband {
    public static final TagKey<EntityType<?>> MEMBERS =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "warband"));
    /** Soldiers at Summoning 0, and one more every {@link #PER} levels: 4 at the start, 13 at 99. */
    static final int BASE = 4, PER = 10;
    static final double RANGE = 128;

    public static int cap(int summoningLevel) { return BASE + Math.max(0, summoningLevel) / PER; }

    /** The player's warband members within {@link #RANGE} blocks. */
    public static int fielded(ServerPlayer p) {
        UUID id = p.getUUID();
        return p.level().getEntities((Entity) null, p.getBoundingBox().inflate(RANGE),
                e -> e.isAlive() && e.getType().is(MEMBERS) && e instanceof OwnableEntity o
                        && id.equals(o.getOwnerUUID())).size();
    }

    /** A new member joining (not one loaded with its chunk): refused when its owner's warband is full. */
    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel level)) return;
        Entity entity = e.getEntity();
        if (!entity.getType().is(MEMBERS) || !(entity instanceof OwnableEntity o) || o.getOwnerUUID() == null) return;
        if (!(level.getPlayerByUUID(o.getOwnerUUID()) instanceof ServerPlayer p) || p instanceof FakePlayer
                || p.isCreative()) return;
        int cap = cap(ExileSkills.level(p, Skill.SUMMONING));
        if (fielded(p) < cap) return;
        e.setCanceled(true);
        Cue.no(p, entity, Why.FULL);   // it won't come: the knock where it would have stood
    }
}
