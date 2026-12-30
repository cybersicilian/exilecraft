package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile_commons.economy.trade.MarketDepth;
import com.cybersicilian.exile_commons.town.ExportPlan;
import com.cybersicilian.exile_commons.world.SettlementData.Town;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;

/** Both desks respect the same charter, current house rank and previous reserve. */
public final class StockOrders {
    private StockOrders() {}

    /** Foreign prices at the desk have the same discovery and Trade range as an item in the pack. */
    public static Predicate<Town> knownMarkets(ServerPlayer player) {
        int radius = MarketDepth.radius(ExileSkills.level(player, Skill.TRADE));
        var known = TownBook.markets(player);
        return t -> MarketNews.inRange(player, t, radius) && known.test(t);
    }

    public static boolean maySign(ServerPlayer player, Town town) {
        if (!player.isAlive() || player.isSpectator()) return false;
        var who = Characters.id(player);
        return town.member(player) && (who.equals(town.charteredBy) || Fellows.house(player)
                .flatMap(c -> c.member(who)).map(m -> m.rank().above(Company.Rank.MEMBER)).orElse(false));
    }

    /** Generated towns and pre-charter saves remain governable only at the physical Command Post. */
    public static boolean maySignLocally(ServerPlayer player, Town town) {
        return town.charteredBy == null ? player.isAlive() && !player.isSpectator() : maySign(player, town);
    }

    public static boolean set(ServerPlayer player, Town town, ExportPlan.Revision revision, boolean atPost) {
        if (!(atPost ? maySignLocally(player, town) : maySign(player, town))) return false;
        var good = DailyTick.goods.get(revision.good());
        if (good.isEmpty() || !revision.apply(town.settlement, good.get())) return false;
        SettlementData.get(player.server).setDirty();
        return true;
    }
}
