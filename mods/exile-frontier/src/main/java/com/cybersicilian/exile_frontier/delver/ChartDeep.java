package com.cybersicilian.exile_frontier.delver;

import com.cybersicilian.exile_commons.resident.verbs.Verb;
import com.cybersicilian.exile_commons.resident.verbs.Verbs;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * The Delver's verb ({@code exile_frontier:chart}, #1074): Chart, with the fee's coins after it. For the fee he draws
 * a map to the nearest deep city nobody has been charted to yet ({@code #exile_frontier:delver_maps}: the Hushed
 * City, which rebuilds the Ancient City, #157, and vanilla's where it still generates), as a cartographer's explorer
 * map is drawn, so each one leads somewhere new: more cities, more echo shards (the listening shelf's, #1589). Once a day for each player ({@code per_day}).
 */
public final class ChartDeep implements Verb {
    public static final TagKey<Structure> CITIES =
            TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "delver_maps"));
    /** How far, in chunks, a chart looks for a city it hasn't drawn. */
    private static final int RADIUS = 64;

    @Override
    public List<ItemStack> icons(Context c) {
        return Purse.asCoins(fee(c));
    }

    @Override
    public Component press(Context c) {
        String key = c.tally(true);
        if (c.used(key) >= Math.max(1, c.spec().perDay())) return Component.translatable("exile_frontier.verb.chart.tomorrow");
        ServerLevel level = c.level();
        BlockPos from = c.entity() != null ? c.entity().blockPosition() : c.player().blockPosition();
        BlockPos city = level.findNearestMapStructure(CITIES, from, RADIUS, true);
        if (city == null) return Component.translatable("exile_frontier.verb.chart.none");
        long fee = fee(c);
        if (!Purse.pay(c.player(), fee)) {
            Cue.no(c.player(), c.entity(), Why.EMPTY);
            return Component.translatable("exile_frontier.verb.chart.short");
        }
        c.town().settlement.market.addTreasury(fee);
        c.use(key);
        ItemStack map = MapItem.create(level, city.getX(), city.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, city, "+", MapDecorationTypes.RED_X);
        map.set(DataComponents.ITEM_NAME, Component.translatable("exile_frontier.verb.chart.map"));
        if (!c.player().getInventory().add(map)) c.player().drop(map, false);
        com.cybersicilian.exile_core.hints.ExileHints.fire(c.player(), "exile_frontier:charted", "delver");   // the Act 6 tab's settle node (#2666)
        return Component.translatable("exile_frontier.verb.chart.done");
    }

    private static long fee(Context c) {
        return Verbs.price(c, c.spec().copper() > 0 ? c.spec().copper() : 400);
    }
}
