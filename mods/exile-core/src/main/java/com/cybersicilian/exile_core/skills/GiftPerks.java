package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Gift Giving's Token (#1821): sneak and drop a single item and it becomes your token (the giver's character id rides
 * on it, {@link #TOKEN_KEY}). Whoever else carries it, in their bag or a hand, knows which way you are: your place in
 * their world shows on their compass card as a lead ({@link NavigationPerks#lead}), kept fresh while you are awake,
 * in the same world, and still hold the perk.
 */
public final class GiftPerks {
    public static final String TOKEN = "gift_giving.token";
    static final String TOKEN_KEY = "exile_token_from";
    static final int EVERY = 40;

    private GiftPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GiftPerks::onToss);
        NeoForge.EVENT_BUS.addListener(GiftPerks::onTick);
    }

    private static void onToss(ItemTossEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !NicheActs.real(p)) return;
        ItemEntity dropped = e.getEntity();
        ItemStack stack = dropped.getItem();
        if (stack.getCount() != 1 || !ExileSkills.has(p, TOKEN)) return;
        ItemStack token = stack.copy();
        UUID from = Characters.id(p);
        CustomData.update(DataComponents.CUSTOM_DATA, token, tag -> tag.putUUID(TOKEN_KEY, from));
        dropped.setItem(token);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0 || !NicheActs.real(p)) return;
        UUID self = Characters.id(p);
        for (ItemStack s : p.getInventory().items) if (lead(p, s, self)) return;
        for (ItemStack s : p.getInventory().offhand) if (lead(p, s, self)) return;
    }

    /** A token from someone else, awake in this world with the perk: point the carrier to them. */
    private static boolean lead(ServerPlayer carrier, ItemStack s, UUID self) {
        UUID from = giver(s);
        if (from == null || from.equals(self)) return false;
        ServerPlayer giver = Characters.awake(carrier.server, from);
        if (giver == null || giver.level() != carrier.level() || !ExileSkills.has(giver, TOKEN)) return false;
        NavigationPerks.lead(carrier, giver.blockPosition(), EVERY + 20);
        return true;
    }

    static @Nullable UUID giver(ItemStack s) {
        if (s.isEmpty()) return null;
        CustomData data = s.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(TOKEN_KEY)) return null;
        CompoundTag tag = data.copyTag();
        return tag.hasUUID(TOKEN_KEY) ? tag.getUUID(TOKEN_KEY) : null;
    }
}
