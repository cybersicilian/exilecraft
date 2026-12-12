package com.cybersicilian.exile_core.strike;

import com.cybersicilian.exile.rules.company.Companies;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile.rules.realm.model.CompanyHouse;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.RealmState;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.CompanyRegister;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * The rules for a strike on claimed ground (#3401; docs/plans/hbm-port.md § 2.2 "Claims and multiplayer"), kept free of
 * any one weapon so another wholesale breaker can use them too. The nuclear port asks through
 * {@code compat.hbm.HbmStrikeGuard}.
 *
 * <ul>
 *   <li>Ground the striker may build on (their own home, their house's, the wilderness) falls in full.</li>
 *   <li>Other claimed ground stands, unless {@code nukes.claims} is {@code war} and the striker's party and the
 *       holder's are at war in the realm simulation, or it is {@code off}. Ground no one holds (an arena) always stands
 *       unless {@code off}.</li>
 *   <li>Fallout settles on standing ground at a tenth.</li>
 *   <li>A strike centred on town ground is the worst crime grade, reported to the law with everyone in sight of it as
 *       witnesses; every strike goes in the war damage record ({@link StrikeRecord}).</li>
 * </ul>
 */
public final class Strikes {
    /** The fallout share on standing ground. */
    public static final double SHIELDED_FALLOUT = 0.1;

    private Strikes() {}

    /** The striker's character: an online player's account maps to the character they play; anything else stands. */
    public static @Nullable UUID character(ServerLevel level, @Nullable UUID who) {
        if (who == null) return null;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(who);
        return p != null ? Characters.id(p) : who;
    }

    /** Whether {@code pos} stands against a strike set off by {@code who} (an account or character id, or null). */
    public static boolean shields(ServerLevel level, BlockPos pos, @Nullable UUID who) {
        StrikeConfig.Claims mode = StrikeConfig.claims();
        if (mode == StrikeConfig.Claims.OFF) return false;
        Optional<StrikeGround.Hit> hit = StrikeGround.at(level, pos);
        if (hit.isEmpty()) return false;
        UUID holder = hit.get().holder();
        if (holder.equals(StrikeGround.NOBODY)) return true;
        UUID striker = character(level, who);
        if (striker == null) return true;
        Companies all = CompanyRegister.get(level.getServer()).all();
        if (holder.equals(striker) || all.sameHouse(holder, striker)) return false;
        return !(mode == StrikeConfig.Claims.WAR && atWar(all, striker, holder));
    }

    public static double falloutShare(ServerLevel level, BlockPos pos, @Nullable UUID who) {
        return shields(level, pos, who) ? SHIELDED_FALLOUT : 1;
    }

    /** A strike went off: the record, and the crime when it centres on town ground. */
    public static void struck(ServerLevel level, BlockPos centre, @Nullable UUID who, String device, int radius) {
        UUID striker = character(level, who);
        Optional<StrikeGround.Hit> hit = townAround(level, centre);
        String town = hit.map(h -> h.claim().town()).orElse(null);
        StrikeRecord.get(level).add(new StrikeRecord.Strike(striker, centre.immutable(), device, level.getGameTime(), town));
        if (hit.isEmpty() || striker == null) return;
        UUID victim = hit.get().holder().equals(StrikeGround.NOBODY) ? null : hit.get().holder();
        double seen = (double) radius * radius * 9;
        List<UUID> witnesses = level.players().stream().filter(p -> p.distanceToSqr(centre.getCenter()) < seen)
                .map(p -> Characters.id(p)).filter(id -> !id.equals(striker)).toList();
        ExileServices.crimes().report(level, centre, Crime.of(CrimeKind.MURDER, striker, victim, 0), witnesses);
    }

    /** The town whose ground holds the strike's centre or the surface above it. */
    private static Optional<StrikeGround.Hit> townAround(ServerLevel level, BlockPos centre) {
        for (BlockPos p : List.of(centre, level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, centre))) {
            Optional<StrikeGround.Hit> hit = StrikeGround.at(level, p);
            if (hit.isPresent() && hit.get().claim().kind() == StrikeGround.Kind.TOWN) return hit;
        }
        return Optional.empty();
    }

    /** Whether the parties of characters {@code a} and {@code b} stand on opposite sides of a war in the realm. */
    static boolean atWar(Companies all, UUID a, UUID b) {
        Optional<RealmState> realm = ExileServices.sim().records();
        if (realm.isEmpty()) return false;
        Optional<HouseId> ha = house(realm.get(), all, a), hb = house(realm.get(), all, b);
        if (ha.isEmpty() || hb.isEmpty()) return false;
        for (War w : realm.get().wars()) {
            boolean aA = w.attacker().equals(ha.get()) || w.alliesA().contains(ha.get());
            boolean aD = w.defender().equals(ha.get()) || w.alliesD().contains(ha.get());
            boolean bA = w.attacker().equals(hb.get()) || w.alliesA().contains(hb.get());
            boolean bD = w.defender().equals(hb.get()) || w.alliesD().contains(hb.get());
            if ((aA && bD) || (aD && bA)) return true;
        }
        return false;
    }

    /** A character's realm house: their company's ({@code company id}) or their own ({@code c:<character>}). */
    private static Optional<HouseId> house(RealmState realm, Companies all, UUID character) {
        String key = all.houseOf(character).map(c -> c.id().toString()).orElse("c:" + character);
        for (CompanyHouse ch : realm.companies()) if (ch.company().equals(key)) return Optional.of(ch.house());
        return Optional.empty();
    }
}
