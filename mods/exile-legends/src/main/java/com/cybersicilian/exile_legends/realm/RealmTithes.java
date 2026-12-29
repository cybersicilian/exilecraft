package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.TaxRules;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.event.RealmEvent;
import com.cybersicilian.exile.rules.realm.event.RealmEvent.TitheMoved;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.Seat;
import com.cybersicilian.exile.rules.realm.world.TownView;
import com.cybersicilian.exile.rules.sim.SimService;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * A tithe that fell short (#1501, docs/progression/skills-niche-6.md § Tax Evasion: "your city's tithe falling short
 * of its stock (the world turn's tithe, once a season)"). The world turn sends each vassal's tithe as far as its
 * seat's purse goes ({@code step/Tithe}); when a seat a player's character holds sent less than its income owed at
 * the tithe's rate, the holder has dodged the rest. It trains Tax Evasion by the shortfall, and the liege's steward
 * counts it: fraud against the town at the liege's seat, unless the holder has Cooked Books ("the steward's books
 * never show your shortfall"). Read once a season from the season's events; only a holder who is awake hears of it.
 * A tributary realm's tribute is no vassal's tithe, and is left alone.
 */
final class RealmTithes {
    static final ResourceLocation SHORT_TITHE = ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "short_tithe");
    static final String COOKED_BOOKS = "tax_evasion.cooked_books";

    private RealmTithes() {}

    static void onSeason(MinecraftServer server, SimService.Season s) {
        Optional<Index> ix = RealmTrade.index(server);
        if (ix.isEmpty()) return;
        for (RealmEvent e : s.events()) {
            if (!(e instanceof TitheMoved t)) continue;
            Holding vassal = ix.get().holding(t.from()), liege = ix.get().holding(t.to());
            if (vassal == null || liege == null || vassal.holder().isEmpty()) continue;
            if (vassal.liege().isEmpty() || !vassal.liege().get().equals(liege.id())) continue;   // tribute, not a tithe
            Optional<TownView> seat = ix.get().seatTown(vassal), court = ix.get().seatTown(liege);
            if (seat.isEmpty()) continue;
            long shortBy = TaxRules.shortfall(seat.get().incomeCopper(), vassal.titheRatePermille(), t.copper());
            if (shortBy <= 0) continue;
            for (Seat seated : s.after().seats()) {
                if (!seated.person().equals(vassal.holder().get())) continue;
                ServerPlayer p = player(server, seated.character());
                if (p == null || !NicheActs.real(p)) continue;
                fellShort(server.overworld(), p, shortBy, court.flatMap(c ->
                        RealmBorders.townIn(server, c.land(), p.blockPosition()).map(town -> town.settlement.id)));
            }
        }
    }

    /**
     * {@code p}'s seat sent {@code shortBy} copper less than it owed: it trains Tax Evasion, and is fraud against
     * {@code court}, the town at the liege's seat, unless Cooked Books keeps it off the steward's books. True when
     * the steward counted it.
     */
    static boolean fellShort(ServerLevel level, ServerPlayer p, long shortBy, Optional<UUID> court) {
        if (shortBy <= 0) return false;
        NicheActs.credit(p, SHORT_TITHE, null, TaxRules.level(shortBy));
        if (ExileSkills.has(p, COOKED_BOOKS) || court.isEmpty()) return false;   // the books never show it
        UUID at = court.get(), who = Characters.id(p);
        var root=p.getPersistentData();
        String saved=net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG;
        if(!root.contains(saved)) root.put(saved,new net.minecraft.nbt.CompoundTag());
        var data=root.getCompound(saved);
        String key="exile_collector_"+who;
        if(ExileSkills.has(p,"tax_evasion.not_in") && !data.contains(key)){
            var due=new net.minecraft.nbt.CompoundTag();
            due.putLong("amount",shortBy);
            due.putUUID("court",at);
            if(CollectorVisit.begin(p,due,false)){
                data.put(key,due);
                return false;
            }
        }
        recordDebt(level,who,at,shortBy);
        return true;
    }

    static void collect(ServerPlayer p) {
        var data=p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        UUID who=Characters.id(p);
        String key="exile_collector_"+who;
        if(!data.contains(key)) return;
        var due=data.getCompound(key);
        var level=p.getServer().overworld();
        if(due.hasUUID("visitor")){
            switch(CollectorVisit.check(p,due)){
                case WAITING -> {return;}
                case DEFER -> {
                    due.remove("visitor");
                    due.remove("again");
                    due.putLong("day",com.cybersicilian.exile_core.sky.LocalSky.localDayAt(level,BlockPos.of(due.getLong("door"))));
                    return;
                }
                case REPORT -> {}
            }
        } else {
            var at=due.contains("door") ? BlockPos.of(due.getLong("door")) : p.blockPosition();
            if(com.cybersicilian.exile_core.sky.LocalSky.localDayAt(level,at)<=due.getLong("day"))return;
            if(CollectorVisit.begin(p,due,true))return;
        }
        data.remove(key);
        long amount=due.getLong("amount");
        recordDebt(level,who,due.getUUID("court"),amount);
    }

    private static void recordDebt(ServerLevel level,UUID who,UUID at,long shortBy) {
        Crime crime = Crime.of(CrimeKind.FRAUD, who, at, shortBy);
        Law.addHeat(level, at, who, Heat.of(crime, Law.charter(level, at)), Optional.of(crime));
    }

    private static ServerPlayer player(MinecraftServer server, String character) {
        try {
            return Characters.awake(server, UUID.fromString(character));
        } catch (IllegalArgumentException e) {
            return null;   // a seat from before characters had ids
        }
    }
}
