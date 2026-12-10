package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.raids.DeathCause;
import com.cybersicilian.exile_legends.raids.Trick;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** An invasion's aftermath (#1909) in a real server: the standard-bearer's war banner and a bigger, wiser repeat. */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class InvasionAftermathGameTest {
    private static final String HOLLOWED = "exile_legends:hollowed_muster";

    private InvasionAftermathGameTest() {
    }

    private static InvasionData.Active run(GameTestHelper helper, String name) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(1, 2, 1));
        int radius = InvasionSpawner.MUSTER + 16;
        for (int dx = -radius; dx <= radius; dx += 16) {
            for (int dz = -radius; dz <= radius; dz += 16) level.setChunkForced((center.getX() + dx) >> 4, (center.getZ() + dz) >> 4, true);
        }
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, center, name);
        InvasionData data = InvasionData.get(level.getServer());
        data.herald = null;
        data.active = new InvasionData.Active(UUID.randomUUID(), HOLLOWED, town.settlement.id, level.dimension().location().toString(),
                center.getX(), center.getY(), center.getZ(), 0, 0);
        return data.active;
    }

    /** Killed, the standard-bearer drops its invasion's war banner, marked with the invasion's id. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void theStandardBearerDropsTheWarBanner(GameTestHelper helper) {
        InvasionData.Active a = run(helper, "Bannerford");
        Mob m = helper.spawnWithNoFreeWill(EntityType.PILLAGER, new BlockPos(1, 2, 1));
        m.getPersistentData().putUUID(InvasionSpawner.TAG, a.runId);
        a.alive.put(m.getUUID(), new InvasionData.Member(1, 0, false, m.blockPosition().asLong()));
        InvasionAftermath.bear(a, m);
        if (!m.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Items.BLACK_BANNER)) helper.fail("the bearer wears the banner");
        m.kill();
        helper.succeedWhen(() -> {
            AABB box = new AABB(m.blockPosition()).inflate(4);
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, box,
                    i -> i.getItem().is(Items.BLACK_BANNER));
            if (drops.isEmpty()) throw new GameTestAssertException("no war banner dropped");
            String inv = WarBanners.invasion(drops.get(0).getItem().get(DataComponents.CUSTOM_DATA)).orElse("");
            if (!HOLLOWED.equals(inv)) throw new GameTestAssertException("the banner names " + inv);
            if (a.losses.isEmpty()) throw new GameTestAssertException("its death should be counted");
            InvasionData.get(helper.getLevel().getServer()).active = null;
        });
    }

    /** After a win where most of it burnt, it comes a step bigger and fire-warded. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aRepeatAfterAWinComesBiggerAndFireWarded(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        InvasionDefinition def = InvasionDefinitions.INSTANCE.get(HOLLOWED)
                .orElseThrow(() -> new GameTestAssertException("the Hollowed Muster should load from data"));
        InvasionData data = InvasionData.get(level.getServer());
        InvasionData.Active a = run(helper, "Twiceburnt");
        InvasionRecord r = data.record(HOLLOWED, a.town);
        r.steps = 0;
        r.beaten(Map.of(DeathCause.FIRE, 5));
        InvasionAftermath.begun(data, a);
        if (a.steps != 1 || a.trick != Trick.FIRE_WARD) helper.fail("the record should make it a step bigger and fire-warded");
        InvasionManager.sendWave(level, a, def, new BlockPos(a.centerX, a.centerY, a.centerZ), level.getGameTime());
        int pillagers = 0;
        for (UUID u : a.alive.keySet()) {
            Entity e = level.getEntity(u);
            if (e instanceof Mob m && e.getType() == EntityType.PILLAGER) {
                pillagers++;
                if (!m.hasEffect(MobEffects.FIRE_RESISTANCE)) helper.fail("a fire-warded repeat walks through fire");
            }
        }
        int base = def.wave(0).groups().stream().filter(g -> g.entity().equals("minecraft:pillager"))
                .mapToInt(InvasionDefinition.Group::count).sum();
        if (pillagers != InvasionRecord.grown(base, 1)) helper.fail("wave one should bring " + InvasionRecord.grown(base, 1) + " pillagers, not " + pillagers);
        for (UUID u : List.copyOf(a.alive.keySet())) {
            Entity e = level.getEntity(u);
            if (e != null) e.discard();
        }
        data.records.remove(InvasionRecord.key(HOLLOWED, a.town));
        data.active = null;
        helper.succeed();
    }
}
