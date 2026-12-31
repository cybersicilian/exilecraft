package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/**
 * Small perks on everyday things (#2421):
 * <ul>
 *   <li><b>Salvage's Jury Rig</b>: brace a broken tool for a single use between repairs.</li>
 *   <li><b>Gardening's Cutting</b>: use shears on a flower to take a cutting (the flower itself) and leave the plant
 *       standing.</li>
 *   <li><b>Shivering's Brain Freeze</b>: a cold drink (iced, chilled, frozen) clears nausea and drunkenness.</li>
 *   <li><b>Insomnia's Coffee Run</b>: a coffee wipes out a night's tiredness at once (the sleepless count phantoms and
 *       the night's perks read).</li>
 * </ul>
 */
public final class OddmentPerks {
    public static final String JURY_RIG = "salvage.jury_rig", CUTTING = "gardening.cutting", BRAIN_FREEZE = "shivering.brain_freeze",
            COFFEE_RUN = "insomnia.coffee_run";
    private static final String RIGGED = "exile_jury_rigged";
    private static java.util.function.BiPredicate<ItemStack,Boolean> modTool = (stack,apply) -> false;

    public static void registerRig(java.util.function.BiPredicate<ItemStack,Boolean> rig) { modTool=rig; }

    private OddmentPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(OddmentPerks::onDrink);
    }

    static boolean canRig(ItemStack stack) {
        if (stack.getCount()!=1) return false;
        if (!com.cybersicilian.exile_core.gear.BrokenGear.managed(stack)) return modTool.test(stack,false);
        return stack.has(DataComponents.TOOL) && stack.isDamageableItem()
                && com.cybersicilian.exile_core.gear.BrokenGear.isBroken(stack)
                && !stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(RIGGED);
    }

    static boolean rig(ServerPlayer player,ItemStack stack) {
        if (!canRig(stack)) return false;
        if (com.cybersicilian.exile_core.gear.BrokenGear.managed(stack)) {
            stack.remove(com.cybersicilian.exile_core.gear.BrokenGear.BROKEN);
            stack.setDamageValue(stack.getMaxDamage()-1);
            CustomData.update(DataComponents.CUSTOM_DATA,stack,t -> t.putBoolean(RIGGED,true));
        } else if (!modTool.test(stack,true)) return false;
        player.level().playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, .6F, 1.3F);
        return true;
    }

    public static void repaired(ItemStack stack) {
        if (stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(RIGGED))
            CustomData.update(DataComponents.CUSTOM_DATA,stack,t -> t.remove(RIGGED));
    }

    /** A brace is spent on the first wear event, even when Unbreaking or a passive would save wear. */
    public static boolean spend(ItemStack stack,int amount) {
        if (amount<=0 || !stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(RIGGED)
                || com.cybersicilian.exile_core.gear.BrokenGear.isBroken(stack)) return false;
        if (stack.getDamageValue()<stack.getMaxDamage()-1) { repaired(stack); return false; }
        com.cybersicilian.exile_core.gear.BrokenGear.breakItem(stack);
        return true;
    }

    private static String path(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath(); }

    /** Brain Freeze and Coffee Run. */
    private static void onDrink(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getItem().getUseAnimation() != UseAnim.DRINK || !NicheActs.real(p)) return;
        String path = path(e.getItem());
        if (path.contains("coffee") || path.contains("espresso") || path.contains("latte")) {
            if (ExileSkills.has(p, COFFEE_RUN)) {
                com.cybersicilian.exile_core.house.Sleep.slept(p);
                p.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
            }
        }
        if ((path.contains("iced") || path.contains("chilled") || path.contains("frozen") || path.contains("cold")) && ExileSkills.has(p, BRAIN_FREEZE)) {
            List<Holder<MobEffect>> clear = new ArrayList<>();
            for (MobEffectInstance fx : p.getActiveEffects()) {
                String id = fx.getEffect().unwrapKey().map(k -> k.location().getPath()).orElse("");
                if (fx.getEffect().is(MobEffects.CONFUSION) || id.contains("drunk") || id.contains("tipsy")) clear.add(fx.getEffect());
            }
            for (Holder<MobEffect> fx : clear) p.removeEffect(fx);
        }
    }
}
