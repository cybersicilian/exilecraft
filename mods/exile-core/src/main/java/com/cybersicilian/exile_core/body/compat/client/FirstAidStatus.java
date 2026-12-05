package com.cybersicilian.exile_core.body.compat.client;

import com.cybersicilian.exile_core.body.client.BodyClient;
import ichttt.mods.firstaid.api.medicine.MedicineStatusDisplay;
import ichttt.mods.firstaid.client.MedicineStatusClientHelper;
import ichttt.mods.firstaid.client.gui.KnockdownNoticeScreen;
import ichttt.mods.firstaid.common.damagesystem.PlayerDamageModel;
import ichttt.mods.firstaid.common.util.CommonUtils;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * First Aid New's downed countdown and medicine states, read on the client from the damage model First Aid syncs
 * (#283), for the HUD plate's figure: the torso drains while you're downed, and each medicine in effect (by the
 * medicine's own status colour) or a withdrawal episode is a drop beside the figure, like a sickness. First Aid's
 * knockdown rules popup never opens (Ian, 2 Dec 2026; #1259). Only loaded with First Aid: nothing outside
 * {@code body/compat} names its classes.
 */
public final class FirstAidStatus {
    /** Withdrawal's drop: a bruised violet. */
    static final int WITHDRAWAL = 0x6A3A8A;
    /** Medicine states are gathered from every medicine item, so they are re-read every half second, not every frame. */
    static final int REFRESH_TICKS = 10;

    private static int[] drops = new int[0];
    private static int readAt = Integer.MIN_VALUE;

    private FirstAidStatus() {}

    /** Called from the client init when First Aid is loaded. */
    public static void init() {
        BodyClient.status = FirstAidStatus::read;
        // Cancelled as it opens, not closed: First Aid queues a notice that closes unconfirmed to open again.
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
            if (e.getNewScreen() instanceof KnockdownNoticeScreen) e.setCanceled(true);
        });
    }

    static BodyClient.Status read(Player p) {
        if (!(CommonUtils.getDamageModel(p) instanceof PlayerDamageModel m)) return BodyClient.Status.NONE;
        float downed = m.canGiveUp() ? 1f - m.getDeathCountdownDangerProgress() : -1f;   // only a downed state can kill
        if (p.tickCount < readAt || p.tickCount >= readAt + REFRESH_TICKS) {
            readAt = p.tickCount;
            List<MedicineStatusDisplay> medicines = MedicineStatusClientHelper.collect(p);
            boolean withdrawal = m.getWithdrawalEpisodeTicksLeft() > 0;
            int[] d = new int[medicines.size() + (withdrawal ? 1 : 0)];
            for (int i = 0; i < medicines.size(); i++) d[i] = medicines.get(i).getColor() & 0xFFFFFF;
            if (withdrawal) d[d.length - 1] = WITHDRAWAL;
            drops = d;
        }
        return new BodyClient.Status(downed, drops);
    }
}
