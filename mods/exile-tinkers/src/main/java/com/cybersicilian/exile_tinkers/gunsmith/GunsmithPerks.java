package com.cybersicilian.exile_tinkers.gunsmith;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_tinkers.vise.ItemFitter;
import com.cybersicilian.exile_tinkers.vise.Vise;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;

/**
 * Gunsmithing's Field Strip (#2421): a gun's fittings come and go in the inventory, without the vise. Right-click a
 * fitting onto a gun to seat it; right-click a gun with an empty hand (cursor) to take its last fitting out, as a
 * bundle gives up its last item. Only the gun fitters ({@link ItemFitter#skill} Gunsmithing) work this way; gems still
 * want the vise.
 */
public final class GunsmithPerks {
    public static final String FIELD_STRIP = "gunsmithing.field_strip";
    /** Gunsmithing XP for a fitting seated in the field, as at the vise; the first of each fitting counts five times. */
    static final double XP_PER_SEAT = 6.0;

    private GunsmithPerks() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(GunsmithPerks::onStacked);
    }

    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !e.getSlot().allowModification(p)) {
            return;
        }
        ItemStack gun = e.getStackedOnItem(), carried = e.getCarriedItem();
        if (gun.isEmpty() || !ExileSkills.has(p, FIELD_STRIP)) {
            return;
        }
        if (carried.isEmpty()) {
            for (ItemFitter f : Vise.fitters(gun)) {
                if (f.skill() != Skill.GUNSMITHING) {
                    continue;
                }
                ItemStack out = f.unseat(gun, p);
                if (!out.isEmpty()) {
                    e.getCarriedSlotAccess().set(out);
                    e.getSlot().setChanged();
                    click(p, 1.0F);
                    e.setCanceled(true);
                    return;
                }
            }
            return;
        }
        Optional<ItemFitter> fitter = Vise.fitter(gun, carried).filter(f -> f.skill() == Skill.GUNSMITHING);
        if (fitter.isEmpty()) {
            return;
        }
        ItemStack one = carried.copyWithCount(1);
        if (fitter.get().seat(gun, one, p)) {
            ExileXp.awardFirst(p, Skill.GUNSMITHING, XP_PER_SEAT, "seat:" + BuiltInRegistries.ITEM.getKey(one.getItem()));
            carried.shrink(1);
            e.getSlot().setChanged();
            click(p, 1.4F);
        }
        e.setCanceled(true);
    }

    private static void click(ServerPlayer p, float pitch) {
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.6F, pitch);
    }
}
