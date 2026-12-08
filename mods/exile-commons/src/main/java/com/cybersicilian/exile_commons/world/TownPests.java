package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile_core.ask.Errands;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * The pests a town's hunt errands name, and the heads counted towards them (2026-12-07). A radiant hunt's target is
 * filled from what is true where the town stands: the monsters that come up in the biome at its centre, so a desert
 * town asks after husks and a swamp town after what crawls out of the swamp. A kill counts for a promised hunt when the
 * player (or their arrow) kills that kind within {@link #RANGE} blocks of the giver's town while the hunt stands.
 */
final class TownPests {
    /** How near the giver's town, in blocks from its centre, a kill must be to count. */
    static final double RANGE = 160;

    private TownPests() {
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(TownPests::killed);
    }

    /** The monsters that come up in the biome at the town's centre, by entity type id, in the biome's own order. */
    static List<String> of(ServerLevel level, SettlementData.Town town) {
        List<String> out = new ArrayList<>();
        for (MobSpawnSettings.SpawnerData d : level.getBiome(town.center).value().getMobSettings()
                .getMobs(MobCategory.MONSTER).unwrap()) {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(d.type).toString();
            if (!out.contains(id)) out.add(id);
        }
        return out;
    }

    /** A pest's name as the game gives it, or its id when the type is gone. */
    static net.minecraft.network.chat.Component name(String pest) {
        return type(pest).<net.minecraft.network.chat.Component>map(EntityType::getDescription)
                .orElse(net.minecraft.network.chat.Component.literal(pest));
    }

    /** A pest's icon: its egg, as many as are wanted (one stack at most), or nothing when it has none. */
    static ItemStack icon(String pest, int count) {
        return type(pest).map(SpawnEggItem::byId).map(egg -> new ItemStack(egg, Math.max(1, Math.min(count, 64))))
                .orElse(ItemStack.EMPTY);
    }

    private static Optional<EntityType<?>> type(String pest) {
        ResourceLocation id = ResourceLocation.tryParse(pest);
        return id == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(id);
    }

    private static void killed(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer player)) return;
        if (!(e.getEntity().level() instanceof ServerLevel level)) return;
        String kind = BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType()).toString();
        UUID who = Characters.id(player);
        Errands book = Errands.get(player.server);
        long today = WorldCalendar.today(player.server);
        for (Map.Entry<String, Errands.Promise> p : book.promises(who).entrySet()) {
            Ask a = p.getValue().ask();
            if (a.kind() != Ask.Kind.HUNT || !a.want().equals(kind) || !a.stands(today) || a.town() == null) continue;
            boolean near = SettlementData.get(player.server).town(a.town())
                    .filter(t -> t.dimension.equals(level.dimension().location().toString()))
                    .filter(t -> t.center.distToCenterSqr(e.getEntity().position()) <= RANGE * RANGE).isPresent();
            if (near) book.count(who, p.getKey(), 1);
        }
    }
}
