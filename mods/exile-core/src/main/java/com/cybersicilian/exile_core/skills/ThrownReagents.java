package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.chemistry.ChemistryFieldPerks;
import com.cybersicilian.exile_core.chemistry.FlameColour;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.workshop.ApplianceBlockEntity;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Watch only a permitted toss, until impact or two seconds. Hopper outputs cannot trigger a character's perk. */
final class ThrownReagents {
    private static final Map<ItemEntity, UUID> FLYING = new WeakHashMap<>();

    static void init() {
        NeoForge.EVENT_BUS.addListener(ThrownReagents::track);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (!FLYING.isEmpty()) FLYING.entrySet().removeIf(toss -> landed(toss.getKey(), toss.getValue()));
        });
    }

    private static void track(ItemTossEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p)) return;
        var item = event.getEntity().getItem();
        if (item.is(Items.AMETHYST_SHARD) && PerkAction.has(p, "chemistry.seed_crystal")
                || item.is(ItemTags.SAND) && PerkAction.has(p, "chemistry.sand_bucket")
                || PerkAction.has(p, "chemistry.coloured_flame") && FlameColour.colour(item) != 0)
            FLYING.put(event.getEntity(), Characters.idOf(p));
    }

    private static boolean landed(ItemEntity entity, UUID owner) {
        if (!entity.isAlive() || entity.tickCount > 40 || !(entity.level() instanceof ServerLevel level)) return true;
        ServerPlayer p = Characters.awake(level.getServer(), owner);
        if (p == null || p.level() != level || p.distanceToSqr(entity) > 256) return true;
        var item = entity.getItem().copy();
        var here = entity.blockPosition();
        for (BlockPos pos : new BlockPos[]{here, here.below()}) {
            if (!level.isLoaded(pos)) continue;
            var state = level.getBlockState(pos);
            boolean flame = FlameColour.lit(state);
            boolean seed = item.is(Items.AMETHYST_SHARD) && PerkAction.name(state).equals("leaching_tub");
            boolean sand = item.is(ItemTags.SAND) && (flame || entity.onGround() && here.equals(pos));
            if (!seed && !sand && !flame) continue;
            if (!PerkAction.allowed(p, pos) || Locks.keepsOut(level, pos, p)) return true;
            if (sand && PerkAction.has(p, "chemistry.sand_bucket")) {
                if (!ChemistryFieldPerks.sand(p, level, pos, null, item)) continue;
            } else if (seed && PerkAction.has(p, "chemistry.seed_crystal")
                    && level.getBlockEntity(pos) instanceof ApplianceBlockEntity be && be.seedCrystal()) {
                item.shrink(1);
            } else if (flame && PerkAction.has(p, "chemistry.coloured_flame") && FlameColour.apply(level, pos, item)) {
                item.shrink(1);
            } else continue;
            if (item.isEmpty()) entity.discard();
            else entity.setItem(item);
            return true;
        }
        return entity.onGround();
    }
}
