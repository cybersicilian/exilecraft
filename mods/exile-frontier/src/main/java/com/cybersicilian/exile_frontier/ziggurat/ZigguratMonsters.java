package com.cybersicilian.exile_frontier.ziggurat;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile.rules.ziggurat.ZigguratPlan;
import com.cybersicilian.exile_core.combat.PartyScaling;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.event.MobLevels;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.MobSplitEvent;

/**
 * The monsters a floor wakes with (docs/ziggurat.md): its theme's roster, more each floor and for a bigger party,
 * stronger each floor, with no gear to drop; a champion with a boss bar on floors 9, 18 and 27. Each carries the
 * ziggurat's id and its floor in its persistent data, so a floor is clear when none of its own are left anywhere in
 * the ziggurat.
 */
public final class ZigguratMonsters {
    static final String ID_KEY = "exile_frontier:ziggurat", FLOOR_KEY = "exile_frontier:ziggurat_floor";
    private static final String CHAMPION_KEY = "exile_frontier:ziggurat_champion";
    static final String TAG = "exile_frontier.ziggurat";
    private static final ResourceLocation FLOOR_MOD = ExileFrontier.id("ziggurat_floor");
    private static final ResourceLocation CHAMPION_MOD = ExileFrontier.id("ziggurat_champion");
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

    private ZigguratMonsters() {
    }

    /** Wakes a floor's monsters (and champion) for a party of this size. */
    static void wake(ServerLevel level, Ziggurat zg, int floor, int party) {
        ZigguratThemes.Theme theme = ZigguratThemes.INSTANCE.forFloor(zg.seed, floor);
        zg.theme = theme.langKey();
        BlockPos landing = landing(zg, floor);
        int n = ZigguratPlan.monsters(floor, party);
        for (int i = 0; i < n; i++) {
            BlockPos spot = spot(level, zg, floor, landing, 6);
            if (spot != null) {
                spawn(level, zg, floor, theme.pick(level.random, floor), spot);
            }
        }
        EntityType<?> crowned = ZigguratPlan.championFloor(floor) ? theme.champion(floor) : null;
        if (crowned != null) {
            BlockPos spot = spot(level, zg, floor, landing, 8);
            Mob champ = spot == null ? null : spawn(level, zg, floor, crowned, spot);
            if (champ != null) {
                crown(champ, zg, party);
            }
        }
    }

    /** One more of the floor's theme near a point (a grave ward's raising). */
    static void raise(ServerLevel level, Ziggurat zg, int floor, BlockPos near) {
        ZigguratThemes.Theme theme = ZigguratThemes.INSTANCE.forFloor(zg.seed, floor);
        for (int tries = 0; tries < 12; tries++) {
            BlockPos p = near.offset(level.random.nextInt(7) - 3, 0, level.random.nextInt(7) - 3);
            if (zg.roomFloor(p) == floor && standable(level, p)) {
                spawn(level, zg, floor, theme.pick(level.random, floor), p);
                return;
            }
        }
    }

    /** Where the party arrives on a floor: the gate on floor 1, else the top of the stair from below. */
    static BlockPos landing(Ziggurat zg, int floor) {
        if (floor == 1) {
            return zg.at(0, 1, ZigguratPlan.interiorHalf(1));
        }
        List<ZigguratPlan.Step> steps = ZigguratPlan.stair(floor - 1);
        ZigguratPlan.Step top = steps.get(steps.size() - 1);
        return zg.at(top.dx(), ZigguratPlan.floorY(floor) + 1, top.dz());
    }

    /** A random standable spot in the floor's room at least {@code away} blocks from the landing. */
    static BlockPos spot(ServerLevel level, Ziggurat zg, int floor, BlockPos landing, int away) {
        int h = ZigguratPlan.interiorHalf(floor);
        int y = ZigguratPlan.floorY(floor) + 1;
        for (int tries = 0; tries < 40; tries++) {
            BlockPos p = zg.at(level.random.nextInt(2 * h + 1) - h, y, level.random.nextInt(2 * h + 1) - h);
            if (p.distManhattan(landing) >= away && standable(level, p)) {
                return p;
            }
        }
        return null;
    }

    /** Air at feet and head, solid ground that doesn't burn underneath. */
    static boolean standable(ServerLevel level, BlockPos p) {
        BlockState below = level.getBlockState(p.below());
        return level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()
                && below.isSolid() && level.getFluidState(p).isEmpty()
                && !below.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK);
    }

    private static Mob spawn(ServerLevel level, Ziggurat zg, int floor, EntityType<?> type, BlockPos p) {
        Entity e = type.spawn(level, p, MobSpawnType.STRUCTURE);
        if (!(e instanceof Mob mob)) {
            if (e != null) {
                e.discard(); // not a mob: nothing a floor can count
            }
            return null;
        }
        mob.addTag(TAG);
        mob.getPersistentData().putInt(ID_KEY, zg.id);
        mob.getPersistentData().putInt(FLOOR_KEY, floor);
        mob.getPersistentData().putInt(MobLevels.TAG, ZigguratPlan.monsterLevel(floor));
        mob.setPersistenceRequired();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.setDropChance(slot, 0.0F);
        }
        scale(mob, Attributes.MAX_HEALTH, FLOOR_MOD, ZigguratPlan.healthFactor(floor) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        scale(mob, Attributes.ATTACK_DAMAGE, FLOOR_MOD, ZigguratPlan.damageFactor(floor) - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        scale(mob, Attributes.ARMOR, FLOOR_MOD, ZigguratPlan.armorBonus(floor), AttributeModifier.Operation.ADD_VALUE);
        mob.setHealth(mob.getMaxHealth());
        level.sendParticles(ZigguratRegistry.GLINT.get(), p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 12, 0.4, 0.8, 0.4, 0.02);
        return mob;
    }

    private static void scale(Mob mob, Holder<Attribute> attr, ResourceLocation id, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = mob.getAttribute(attr);
        if (inst != null && amount > 0) {
            inst.addOrReplacePermanentModifier(new AttributeModifier(id, amount, op));
        }
    }

    /** A champion: twice a floor monster's health again, scaled for the party, named for its theme, with a bar. */
    private static void crown(Mob champ, Ziggurat zg, int party) {
        scale(champ, Attributes.MAX_HEALTH, CHAMPION_MOD, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (party > 1) {
            PartyScaling.scale(champ, Scaling.partyHealthFactor(party, PlayerData.CFG));
        }
        champ.setHealth(champ.getMaxHealth());
        champ.setCustomName(Component.translatable("ziggurat.exile_frontier.champion", Component.translatable(zg.theme)));
        champ.getPersistentData().putBoolean(CHAMPION_KEY, true);
        bar(champ);
    }

    /** A champion's bar, made on crowning or again after a restart. */
    private static void bar(Mob champ) {
        BARS.computeIfAbsent(champ.getUUID(), u -> new ServerBossEvent(champ.getDisplayName(),
                BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10));
    }

    /** Drops every bar when the server stops (bars hold player references). */
    static void reset() {
        BARS.values().forEach(ServerBossEvent::removeAllPlayers);
        BARS.clear();
    }

    /** Keeps champions' bars on their health and shown to the party nearby; drops the bars of the fallen. */
    static void bars(ServerLevel level) {
        BARS.entrySet().removeIf(e -> {
            Entity champ = level.getEntity(e.getKey());
            ServerBossEvent bar = e.getValue();
            if (!(champ instanceof Mob mob) || !mob.isAlive()) {
                bar.removeAllPlayers();
                return true;
            }
            bar.setProgress(mob.getHealth() / mob.getMaxHealth());
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(mob) < 48 * 48) {
                    bar.addPlayer(p);
                } else {
                    bar.removePlayer(p);
                }
            }
            return false;
        });
    }

    /** A slime's split or a mob's conversion keeps the ziggurat's mark, so the floor still counts what came of it. */
    @SubscribeEvent
    public static void split(MobSplitEvent event) {
        event.getChildren().forEach(child -> inherit(event.getParent(), child));
    }

    @SubscribeEvent
    public static void converted(LivingConversionEvent.Post event) {
        inherit(event.getEntity(), event.getOutcome());
    }

    private static void inherit(Entity from, Entity to) {
        if (!from.getTags().contains(TAG) || !(to instanceof Mob mob)) {
            return;
        }
        mob.addTag(TAG);
        for (String key : List.of(ID_KEY, FLOOR_KEY, MobLevels.TAG)) {
            mob.getPersistentData().putInt(key, from.getPersistentData().getInt(key));
        }
        mob.setPersistenceRequired();
    }

    /** Everything a ziggurat stands in, as a box: its own monsters are counted and purged within it. */
    static AABB bounds(Ziggurat zg) {
        int h = ZigguratPlan.plinthHalf();
        return new AABB(zg.x - h, zg.baseY - Ziggurat.PLINTH_DEPTH, zg.z - h,
                zg.x + h + 1, zg.baseY + ZigguratBuilder.top() + 1, zg.z + h + 1);
    }

    static boolean belongs(Entity e, Ziggurat zg, int floor) {
        return e.getTags().contains(TAG) && e.getPersistentData().getInt(ID_KEY) == zg.id
                && (floor == 0 || e.getPersistentData().getInt(FLOOR_KEY) == floor);
    }

    /** The floor's monsters still alive anywhere in the ziggurat; a champion that lost its bar to a restart gets it back. */
    static int alive(ServerLevel level, Ziggurat zg, int floor) {
        List<Mob> left = level.getEntitiesOfClass(Mob.class, bounds(zg), m -> m.isAlive() && belongs(m, zg, floor));
        for (Mob m : left) {
            if (m.getPersistentData().getBoolean(CHAMPION_KEY)) {
                bar(m);
            }
        }
        return left.size();
    }

    /** Takes away every monster of the ziggurat, all floors (on leaving or collapse). */
    static void purge(ServerLevel level, Ziggurat zg) {
        for (Mob m : level.getEntitiesOfClass(Mob.class, bounds(zg), m -> belongs(m, zg, 0))) {
            ServerBossEvent bar = BARS.remove(m.getUUID());
            if (bar != null) {
                bar.removeAllPlayers();
            }
            level.sendParticles(ZigguratRegistry.GLINT.get(), m.getX(), m.getY() + 1, m.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
            m.discard();
        }
    }
}
