package com.cybersicilian.exile_core.house;

import com.cybersicilian.exile.rules.Rest;
import com.cybersicilian.exile_core.alchemy.AlchemyEffects;
import com.cybersicilian.exile_core.body.BodyTemperature;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.character.BoonVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.ledger.Ledger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Sleep feeds the home bonus (#854; rule in {@link Rest}): a night slept through in your own bed stamps the morning,
 * and the home half of the multiplier counts only while that stamp is under two nights old. Sleeping elsewhere rests
 * nothing here (it still skips the night). A Vigil draught holds off one missed night. A player seen for the first
 * time is stamped rested, so old saves and new players don't start without their bonus.
 */
public final class Sleep {
    public static final String VIGIL = "vigil_draught";

    private Sleep() {}

    public static void init() {
        BodyTemperature.layerSource(Sleep::beddingLayers);
        NeoForge.EVENT_BUS.addListener(Sleep::onWake);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                PlayerData d = ExileXp.of(p);
                if (d.lastRestDay() == Rest.UNKNOWN) d.restOn(today(p));
                else d.refreshRest(today(p));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer) && p.tickCount % 20 == 15) tick(p);
        });
    }

    /** Today on the overworld's clock, the one every player shares. */
    public static long today(ServerPlayer player) { return Rest.day(player.server.overworld().getDayTime()); }

    private static final double TENT_SCORE = com.cybersicilian.exile.rules.RoomScore.shelter(9,1,10);

    private static void tick(ServerPlayer player) {
        PlayerData d = ExileXp.of(player);
        boolean changed = AlchemyEffects.level(player, VIGIL) > 0 ? d.restOn(today(player)) : d.refreshRest(today(player));
        // A three-by-three shelter scores like one ordinary bed in a small room with one light.
        boolean tent = com.cybersicilian.exile_core.skills.TailoringPerks.tentRoomBonus(player, player.serverLevel(),
                player.getSleepingPos().orElse(player.blockPosition()));
        if (d.shelter(tent ? TENT_SCORE : 0) || changed) Ledger.syncHud(player, false);
    }

    /** The night ended with everyone asleep (not a player leaving the bed early): rest them if the bed is home. */
    private static void onWake(PlayerWakeUpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (e.wakeImmediately() || e.updateLevel() || !player.isSleepingLongEnough()) return;
        BlockPos at = player.getSleepingPos().orElse(null);
        if (Characters.has(player, BoonVerbs.HARDY) || at != null && sleptAtHome(player, at)) slept(player);
    }

    /** Stamps a night at home on today's morning. */
    public static void slept(ServerPlayer player) {
        if (ExileXp.of(player).restOn(today(player))) Ledger.syncHud(player, false);
    }

    static int beddingLayers(ServerPlayer player) {
        if (player.getSleepingPos().filter(pos -> player.level().getBlockState(pos).is(NicheActs.BEDROLLS)).isEmpty()) return 0;
        return com.cybersicilian.exile_core.skills.ExileSkills.has(player, "tailoring.bedroll") ? 2 : 1;
    }

    /** Housemates share an ordinary bed. A bedroll beside a claimed bed is still field bedding. */
    public static boolean sleptAtHome(ServerPlayer player, BlockPos at) {
        if (player.level().getBlockState(at).is(NicheActs.BEDROLLS)) return false;
        HouseData data = HouseData.get(player.server);
        String dim = player.level().dimension().location().toString();
        HouseData.House h = data.of(Characters.id(player));
        if (h != null && h.bed != null && h.bed.distManhattan(at) <= 1 && dim.equals(h.dimension)) return true;
        // A night in a housemate's home is a night at home (docs/companies.md § The house).
        return data.ownerAt(dim, at).filter(o -> com.cybersicilian.exile_core.company.Fellows.housemate(player, o)).isPresent();
    }
}
