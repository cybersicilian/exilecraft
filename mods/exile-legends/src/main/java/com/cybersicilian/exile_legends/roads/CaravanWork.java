package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.CaravanPerks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_legends.raids.RaidData;
import com.cybersicilian.exile_legends.raids.RaidLeader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Read and steer a real haul. Only completed legs, actual sales and the merchant's purse can settle a share. */
final class CaravanWork implements CaravanPerks.Road {
    private record Guide(UUID who, Vec3 start, long until) {}
    private static final Map<TravelerEntity, Guide> GUIDES = new WeakHashMap<>();

    private static Optional<Traveler> trip(Mob m) {
        if (!(m instanceof TravelerEntity e) || !e.isAlive() || e.getServer() == null) return Optional.empty();
        return RoadsManager.find(e.getServer(), e).filter(t -> t.role == Traveler.Role.PEDDLER && t.to != null
                && !t.isStay() && t.status == Traveler.Status.ON_ROAD);
    }

    public boolean moving(Mob m) { return trip(m).isPresent(); }

    private static String good(String id) {
        return RoadGoods.INSTANCE.item(id).map(i -> i.getDescription().getString()).orElse(id.replace('_', ' '));
    }

    public boolean inspect(ServerPlayer p, Mob walker, boolean cargo) {
        var t = trip(walker).orElse(null);
        if (t == null) return false;
        var towns = SettlementData.get(p.server);
        var from = towns.town(t.from).orElse(null);
        var to = towns.town(t.to).orElse(null);
        if (from == null || to == null) return false;
        if (cargo) {
            var load = new ArrayList<String>();
            t.cargo.forEach((id, count) -> { if (count > 0) load.add(count + " × " + good(id)); });
            var wanted = MerchantRules.wants(RoadsManager.view(to), 4).stream().map(CaravanWork::good).toList();
            p.sendSystemMessage(Component.literal("Aboard · " + (load.isEmpty() ? "Empty" : String.join(", ", load))));
            p.sendSystemMessage(Component.literal(t.toName + " needs · " + (wanted.isEmpty() ? "No shortages" : String.join(", ", wanted))));
        } else {
            var way = MerchantCircuits.law(towns).way(t.from, t.to);
            String price = way.open() ? "Open · " + way.tollPermille() + "‰ toll" : "Closed";
            p.sendSystemMessage(Component.literal(t.fromName + " · " + Math.round(from.settlement.safety)
                    + "% safe → " + t.toName + " · " + Math.round(to.settlement.safety) + "% safe · " + price));
        }
        return true;
    }

    public boolean guide(ServerPlayer p, Mob mob) {
        if (!(mob instanceof TravelerEntity e) || trip(e).isEmpty() || e.halted() || e.isTrading() || e.isPassenger()
                || GUIDES.containsKey(e) || !p.getMainHandItem().is(Items.LEAD)) return false;
        GUIDES.put(e, new Guide(Characters.id(p), e.position(), e.level().getGameTime() + 300));
        e.getNavigation().stop();
        return true;
    }

    static boolean detour(TravelerEntity e) {
        Guide g = GUIDES.get(e);
        if (g == null) return false;
        var p = Characters.awake(e.getServer(), g.who());
        if (!(p instanceof ServerPlayer guide) || guide.level() != e.level() || !guide.isAlive() || guide.isSpectator()
                || e.halted() || e.isTrading() || e.isPassenger() || e.level().getGameTime() >= g.until()
                || !guide.getMainHandItem().is(Items.LEAD) || !guide.hasLineOfSight(e)
                || guide.distanceToSqr(e) > 144 || guide.position().distanceToSqr(g.start()) > 256
                || !ExileSkills.has(guide, "caravaneering.spare_wheel")) {
            GUIDES.remove(e);
            e.getNavigation().stop();
            return false;
        }
        if (e.tickCount % 5 == 0) {
            if (guide.distanceToSqr(e) > 4) e.getNavigation().moveTo(guide, 1);
            else e.getNavigation().stop();
        }
        return true;
    }

    static void lookout(ServerPlayer p, TravelerEntity e, Traveler t) {
        if (t.role != Traveler.Role.PEDDLER || t.isStay() || !ExileSkills.has(p, "caravaneering.ambush_sense")) return;
        var level = p.serverLevel();
        var towns = SettlementData.get(p.server);
        double here = t.fractionAt(e.getX(), e.getZ());
        for (RaidLeader l : RaidData.get(p.server).leaders.values()) {
            if (!l.hasLair || l.status != RaidLeader.Status.ESCAPED) continue;
            double ahead = t.fractionAt(l.lairX, l.lairZ);
            double remaining = (ahead - here) * t.length();
            if (remaining <= 0 || remaining > 128) continue;
            double[] spot = Traveler.at(t.route, t.fromX, t.fromZ, t.toX, t.toZ, ahead);
            if (Math.hypot(spot[0] - l.lairX, spot[1] - l.lairZ) > 24) continue;
            var home = towns.town(l.town);
            if (home.isEmpty() || !home.get().dimension.equals(level.dimension().location().toString())) continue;
            if (NicheActs.rationed(p, "roadAmbush:" + Characters.id(p), 400))
                p.displayClientMessage(Component.literal("Raider camp ahead · " + Math.round(remaining) + " blocks toward " + t.toName), true);
            break;
        }
    }

    static void delivery(MinecraftServer server, Traveler t, Collection<UUID> escorts, Collection<String> goods) {
        if (goods.isEmpty() || t.isStay() || t.to == null) return;
        for (UUID id : escorts) {
            if (Characters.awake(server, id) instanceof ServerPlayer p && NicheActs.real(p)
                    && ExileSkills.has(p, "caravaneering.fair_share")) {
                CaravanPerks.delivered(p, t.to, goods);
                p.sendSystemMessage(Component.literal("Fair Share · " + t.toName + " offers its best price for a day on "
                        + String.join(", ", goods.stream().map(CaravanWork::good).toList())));
            }
        }
    }

    static long share(long proceeds, int partners) {
        return partners > 0 && proceeds > 0 ? proceeds / 10 / partners : 0;
    }

    static void settle(MinecraftServer server, Traveler t, Merchant m, List<UUID> escorts, long proceeds) {
        if (t.isStay() || t.merchant == null || !m.id.equals(t.merchant)) return;
        var date = WorldCalendar.date(server);
        long season = date.year() * 4L + date.month() / WorldCalendar.reckoning().monthsPerSeason();
        var eligible = new ArrayList<ServerPlayer>();
        for (var p : server.getPlayerList().getPlayers()) {
            if (!NicheActs.real(p) || p.isSpectator() || Purse.free(p) || !ExileSkills.has(p, "caravaneering.partner")) continue;
            var contract = CaravanPerks.partnership(p, m.id);
            if (escorts.contains(Characters.id(p)) && !(contract.hasUUID("leg") && t.id.equals(contract.getUUID("leg")))) {
                contract.putUUID("leg", t.id);
                int count = Math.min(3, 1 + contract.getInt("legs"));
                contract.putInt("legs", count);
                p.sendSystemMessage(Component.literal(m.name + " · " + count + "/3 escorts"));
            }
            if (contract.getInt("legs") == 3 && (!contract.contains("season") || contract.getLong("season") < season))
                eligible.add(p);
        }
        long each = share(Math.min(proceeds, m.purse), eligible.size());
        if (each == 0) return;
        for (ServerPlayer p : eligible) {
            if (Purse.balance(p) > Long.MAX_VALUE - each) continue;
            m.purse -= each;
            CaravanPerks.partnership(p, m.id).putLong("season", season);
            Purse.add(p, each);
            p.sendSystemMessage(Component.literal(m.name + " · Partner share · " + Purse.format(each)));
        }
    }
}
