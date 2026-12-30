package com.cybersicilian.exile_commons.law.talk;

import com.cybersicilian.exile_commons.law.LawPerks;
import com.cybersicilian.exile_commons.law.fence.Fences;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.skills.NavigationPerks;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Fencing's talk buttons (#2629; the rest of Fencing's perks are in {@code law/LawPerks}):
 * <ul>
 *   <li><b>Know a Guy</b> (5): in a town with no fence, whoever keeps the tavern names the nearest town that has one,
 *       and it shows on your compass card for a day ({@link NavigationPerks#lead}).</li>
 *   <li><b>Back Room</b> (65): the town's fence hides you; the watch looks away while you stay near, two minutes at most.</li>
 * </ul>
 */
public final class Underworld {
    static final String GUY = LawTalk.PREFIX + "know_a_guy", HIDE = LawTalk.PREFIX + "back_room";
    /** How near the tavern someone stands to keep it, and how long the pointed-to town shows on the card: a day. */
    static final double TAVERN_REACH = 12;
    static final long LEAD_TICKS = 24_000;

    private Underworld() {}

    /** The buttons this person offers the player, if any. */
    static void options(Ask a, List<Talk.Option> out) {
        if (keepsTavern(a) && a.perk(LawPerks.KNOW_A_GUY) && Fences.fenceIn(a.level(), a.townId()).isEmpty()) {
            out.add(new Talk.Option(GUY, Ask.line(TalkLines.KNOW_A_GUY), List.of(new ItemStack(Items.COMPASS))));
        }
        if (isFence(a) && a.perk(LawPerks.BACK_ROOM)) out.add(new Talk.Option(HIDE, Ask.line(TalkLines.BACK_ROOM)));
    }

    /** The answer to one of this class's buttons; empty for any other. */
    static Optional<Component> answer(Ask a, String option) {
        return switch (option) {
            case GUY -> Optional.of(knowAGuy(a));
            case HIDE -> Optional.of(backRoom(a));
            default -> Optional.empty();
        };
    }

    private static Component knowAGuy(Ask a) {
        if (!keepsTavern(a) || !a.perk(LawPerks.KNOW_A_GUY)) return Ask.line(TalkLines.ANYTHING);
        Optional<SettlementData.Town> town = LawPerks.nearestFenced(a.level(), a.entity().blockPosition(), a.townId());
        if (town.isEmpty()) return Ask.line(TalkLines.GUY_NONE);
        BlockPos square = town.get().square();
        NavigationPerks.lead(a.player(), square, LEAD_TICKS);
        return Ask.line(TalkLines.GUY_DONE, town.get().settlement.name);
    }

    private static Component backRoom(Ask a) {
        if (!isFence(a) || !a.perk(LawPerks.BACK_ROOM)) return Ask.line(TalkLines.ANYTHING);
        LawPerks.hide(a.player(), a.townId(), a.entity().blockPosition());
        return Ask.line(TalkLines.BACK_ROOM_DONE);
    }

    /** Whoever stands at the town's tavern and isn't on the watch keeps it. */
    static boolean keepsTavern(Ask a) {
        return keepsTavern(a.town(),a.entity());
    }

    public static boolean keepsTavern(SettlementData.Town town,com.cybersicilian.exile_commons.world.TownspersonEntity resident) {
        BlockPos tavern = town.tavern;
        return tavern != null && !resident.isGuard()
                && resident.blockPosition().distSqr(tavern) <= TAVERN_REACH * TAVERN_REACH;
    }

    static boolean isFence(Ask a) {
        return Fences.fenceIn(a.level(), a.townId()).filter(f -> f.equals(a.entity().getUUID())).isPresent();
    }
}
