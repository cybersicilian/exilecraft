package com.cybersicilian.exile_commons.world;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;

/** Projects outstanding town service refusals into the Ledger's existing Leads spread. */
public final class RefusalLeads {
    private static final int PER_CHAPTER = 8;

    private RefusalLeads() {}

    public static void append(ServerPlayer player, ListTag chapters) {
        SettlementData data = SettlementData.get(player.server);
        List<SettlementData.Refusal> entries = data.refusals(player.getUUID());
        for (int start = 0; start < entries.size(); start += PER_CHAPTER) {
            CompoundTag chapter = new CompoundTag();
            chapter.putString("id", "external/commons/refusals/" + start);
            chapter.putString("title", "Town requests" + (entries.size() > PER_CHAPTER ? " " + (start / PER_CHAPTER + 1) : ""));
            ListTag leads = new ListTag();
            for (int i = start; i < Math.min(start + PER_CHAPTER, entries.size()); i++) {
                SettlementData.Refusal refusal = entries.get(i);
                String town = data.town(refusal.town()).map(t -> t.settlement.name).orElse("Town");
                CompoundTag lead = new CompoundTag();
                lead.putString("id", "external/commons/" + refusal.town() + "/" + refusal.person());
                lead.putString("title", town + " — service");
                lead.putString("body", objective(refusal));
                lead.put("steps", new ListTag());
                leads.add(lead);
            }
            chapter.put("leads", leads);
            chapters.add(chapter);
        }
    }

    private static String objective(SettlementData.Refusal refusal) {
        return switch (refusal.reason()) {
            case "relationship" -> "Improve your relationship with this resident to " + refusal.detail() + ", then return.";
            case "town_need" -> "Supply the town with " + refusal.detail().replace(':', ' ') + " days of stock, then return.";
            case "objective" -> "Complete " + refusal.detail() + ", then return.";
            default -> "Resolve the town's request: " + refusal.detail() + ", then return.";
        };
    }
}
