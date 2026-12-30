package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.shop.ShopPrice;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import com.cybersicilian.exile_core.character.Characters;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/** Tokens show a party bearing only while held. A keepsake lends a specific learned effect, never a permanent unlock. */
public final class GiftPerks {
    public static final String TOKEN = "gift_giving.token";
    static final String TOKEN_KEY = "exile_token_from";
    private static final String LENDER = "exile_lender", WEARER = "exile_wearer", SKILL = "exile_loan";
    private GiftPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GiftPerks::tooltip);
    }

    static void register() {
        GiftHorse.init();
        GiftDelivery.init();
        PerkAction.add("gift_giving.token", "a single item",
                "Sign a token for party members to carry. Crouch with your token to erase the mark.",
                c -> eligible(c.p,c.h,c.crouched), c -> sign(c.p,c.h,c.crouched));
        PerkAction.add("gift_giving.keepsake", "a party member and a helmet, breastplate or boots",
                "Lend Jumpy by helmet, Back to the Wall by breastplate or Bushwhack by boots. Give them the signed piece to wear.",
                c -> c.ally() && canLend(c.p,(ServerPlayer)c.target,c.h), c -> lend(c.p,(ServerPlayer)c.target,c.h));
    }

    private static boolean eligible(ServerPlayer p, ItemStack stack, boolean erase) {
        return stack.getCount() == 1 && (erase ? Characters.is(p,giver(stack)) :
                giver(stack)==null && !ShopPrice.marked(stack) && !FieldObjects.gift(stack));
    }

    static boolean sign(ServerPlayer p, ItemStack stack, boolean erase) {
        if (!eligible(p,stack,erase)) return false;
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t -> {
            if (erase) t.remove(TOKEN_KEY);
            else t.putUUID(TOKEN_KEY,Characters.id(p));
        });
        Cue.done(p.serverLevel(),p.blockPosition());
        return true;
    }

    static Optional<BlockPos> bearing(ServerPlayer carrier) {
        for (var s : carrier.getInventory().offhand) {
            var at = bearing(carrier,s);
            if (at.isPresent()) return at;
        }
        for (var s : carrier.getInventory().items) {
            var at = bearing(carrier,s);
            if (at.isPresent()) return at;
        }
        return Optional.empty();
    }

    static Optional<BlockPos> bearing(ServerPlayer carrier, ItemStack s) {
        UUID from = giver(s);
        if (from == null || Characters.is(carrier,from)) return Optional.empty();
        ServerPlayer p = Characters.awake(carrier.server,from);
        return together(p,carrier) && ExileSkills.has(p,TOKEN) ? Optional.of(p.blockPosition()) : Optional.empty();
    }

    private static boolean together(ServerPlayer p, ServerPlayer q) {
        return p != null && p != q && p.isAlive() && q.isAlive() && !p.isSpectator() && !q.isSpectator()
                && p.level() == q.level() && Fellows.sameParty(p,q);
    }

    private static String skill(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> MishapPerks.JUMPY;
            case CHEST -> MishapPerks.BACK_TO_THE_WALL;
            case FEET -> OddJobsWaveSevenPerks.BUSHWHACK;
            default -> "";
        };
    }

    private static boolean canLend(ServerPlayer p, ServerPlayer q, ItemStack stack) {
        return canLend(p,stack) && !ExileSkills.progress(q).has(skill(((ArmorItem)stack.getItem()).getEquipmentSlot()));
    }

    private static boolean canLend(ServerPlayer p, ItemStack stack) {
        return stack.getCount()==1 && stack.getItem() instanceof ArmorItem a && !ShopPrice.marked(stack)
                && !PerkAction.tag(stack).hasUUID(LENDER) && !skill(a.getEquipmentSlot()).isEmpty()
                && ExileSkills.progress(p).has(skill(a.getEquipmentSlot()));
    }

    static boolean lend(ServerPlayer p, ServerPlayer q, ItemStack stack) {
        if (!together(p,q) || !canLend(p,q,stack) || !ExileSkills.has(p,OddJobsWaveSevenPerks.KEEPSAKE)) return false;
        String skill = skill(((ArmorItem)stack.getItem()).getEquipmentSlot());
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t -> {
            t.putUUID(LENDER,Characters.id(p));
            t.putUUID(WEARER,Characters.id(q));
            t.putString(SKILL,skill);
            t.putString("exile_loan_name",Characters.name(q));
        });
        Cue.done(p.serverLevel(),q.blockPosition());
        return true;
    }

    /** Only these three passive consumers accept borrowed knowledge. Never feed a loan into progression or relending. */
    static boolean has(ServerPlayer p, String key) {
        if (ExileSkills.has(p,key)) return true;
        EquipmentSlot slot = switch(key) {
            case MishapPerks.JUMPY -> EquipmentSlot.HEAD;
            case MishapPerks.BACK_TO_THE_WALL -> EquipmentSlot.CHEST;
            case OddJobsWaveSevenPerks.BUSHWHACK -> EquipmentSlot.FEET;
            default -> null;
        };
        if (slot == null) return false;
        var worn = p.getItemBySlot(slot);
        if (!(worn.getItem() instanceof ArmorItem a) || a.getEquipmentSlot()!=slot || ShopPrice.marked(worn)) return false;
        var d = PerkAction.tag(worn);
        if (!key.equals(d.getString(SKILL)) || !d.hasUUID(LENDER) || !d.hasUUID(WEARER) || !Characters.is(p,d.getUUID(WEARER))) return false;
        var lender = Characters.awake(p.server,d.getUUID(LENDER));
        return together(lender,p) && ExileSkills.has(lender,OddJobsWaveSevenPerks.KEEPSAKE) && ExileSkills.progress(lender).has(key);
    }

    private static void tooltip(ItemTooltipEvent e) {
        var stack = e.getItemStack();
        if (!(stack.getItem() instanceof ArmorItem a)) return;
        var d = PerkAction.tag(stack);
        if (d.hasUUID(LENDER) && d.getString(SKILL).equals(skill(a.getEquipmentSlot()))) {
            e.getToolTip().add(Component.translatable("tooltip.exile_core.loan",
                    PerkAction.displayName(d.getString(SKILL)),d.getString("exile_loan_name")));
        }
    }

    static @Nullable UUID giver(ItemStack s) {
        if (s.isEmpty()) return null;
        CustomData data = s.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(TOKEN_KEY)) return null;
        CompoundTag tag = data.copyTag();
        return tag.hasUUID(TOKEN_KEY) ? tag.getUUID(TOKEN_KEY) : null;
    }
}
