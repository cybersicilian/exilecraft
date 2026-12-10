package com.cybersicilian.exile_core.compat.guns;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.cybersicilian.exile_core.gear.ChargeCells;
import io.redspace.irons_artifice.item.BulletContainerItem;
import io.redspace.irons_artifice.utils.IronsArtificeTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Iron's Arms 'n Artifice reloads from the bullet slots before the bag. Its reload counts bullets with
 * {@code GunplayManager.countBullets} and takes them with {@code consumeBullets}, both scanning only the inventory;
 * {@code mixin/guns/IronsArmsBulletSlotMixin} adds the slots to the count and spends from them first. A bullet slot may
 * hold loose bullets ({@code #irons_artifice:ammo}) or a bullet box, which counts and drains its contents. A gun that
 * {@linkplain ChargeCells#firesCells fires cells} (a Coil barrel, #1173) counts and spends only the charge of the cells
 * carried, never bullets. Loaded only from that mixin, which applies only with Iron's Arms present.
 */
public final class IronsArmsAmmo {
    private IronsArmsAmmo() {}

    private static boolean isBox(ItemStack s) { return s.getItem() instanceof BulletContainerItem; }

    private static boolean isRound(ItemStack s) { return s.is(IronsArtificeTags.AMMO) || isBox(s); }

    /** What a reload of the gun in hand can draw on: the cells' shots for a cell-fed gun, else {@code inBag} bullets
     * plus those in the bullet slots. */
    public static int rounds(Player player, int inBag) {
        return ChargeCells.firesCells(player.getMainHandItem()) ? ChargeCells.rounds(player) : inBag + count(player);
    }

    /** Spends {@code wanted} rounds for the gun in hand before the bag is asked; returns how many it gave. */
    public static int take(Player player, int wanted) {
        return ChargeCells.firesCells(player.getMainHandItem()) ? ChargeCells.spend(player, wanted) : spend(player, wanted);
    }

    /** Bullets in the bullet slots. */
    public static int count(Player player) {
        int n = 0;
        for (ItemStack s : AmmoSlots.stacks(player, Ammo.Kind.BULLETS)) {
            if (!s.isEmpty() && isRound(s)) n += isBox(s) ? BulletContainerItem.count(s) : s.getCount();
        }
        return n;
    }

    /** Spends up to {@code wanted} bullets from the slots; returns how many, the bag gives the rest. */
    public static int spend(Player player, int wanted) {
        return AmmoSlots.spend(player, Ammo.Kind.BULLETS, wanted, (s, n) -> {
            if (!isRound(s)) return 0;
            if (isBox(s)) return BulletContainerItem.drain(s, n);
            int k = Ammo.fromSlots(s.getCount(), n);
            s.shrink(k);
            return k;
        });
    }
}
