package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.combat.KnifeBandolier;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.FoodStamp;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Preserving's Cut Away (#1821): sneak-use a stale or spoiling stack of food with a knife in the other hand, and the
 * turned part is trimmed off: half the stack (rounded down) is cut away, and what is left is Good again (its batch
 * day set to the first day of Good, {@link FoodStamp}). Rotten food is past saving; the knife takes a little wear.
 */
public final class PreservePerks {
    public static final String CUT_AWAY = "preserving.cut_away";
    /** The common knife tag (Farmer's Delight and friends), besides the pack's own throwing knives. */
    static final TagKey<Item> KNIVES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/knife"));

    private PreservePerks() {}

    public static void init() {
        OffhandUse.register("exile_core.ledger.offhand.knife",
                PreservePerks::knife);
        NeoForge.EVENT_BUS.addListener(PreservePerks::onUse);
    }

    static boolean knife(ItemStack s) {
        return !s.isEmpty() && (s.is(KNIVES) || s.is(KnifeBandolier.KNIVES)
                || BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().endsWith("knife"));
    }

    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || !NicheActs.real(p)) return;
        ItemStack food = e.getItemStack();
        FoodStamp s = food.get(ExileFood.STAMP.get());
        ItemStack blade = p.getOffhandItem();
        if (s == null || !knife(blade) || !ExileSkills.has(p, CUT_AWAY)) return;
        long today = FoodStacks.today(p.level());
        Spoilage.Stage stage = s.stage(today);
        if (stage != Spoilage.Stage.STALE && stage != Spoilage.Stage.SPOILING) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        long goodFrom = (long) Math.ceil(s.freshDays());
        food.setCount(Math.max(1, (food.getCount() + 1) / 2));
        food.set(ExileFood.STAMP.get(), new FoodStamp(today - goodFrom, s.grade(), s.cookLevel(), s.freshDays(), s.rotDays(), s.rots()));
        Beats.beat(p, WorkBeat.CUT, "kitchen");
        blade.hurtAndBreak(1, p, EquipmentSlot.OFFHAND);
        p.level().playSound(null, p.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.6f, 1.3f);
    }
}
