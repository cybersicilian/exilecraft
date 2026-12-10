package com.cybersicilian.exile_core.compat.guns;

import com.cybersicilian.exile_core.defense.GunLauncher;
import io.redspace.irons_artifice.config.GunConfig;
import io.redspace.irons_artifice.data.ShotComponentMap;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.gun.Guns;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.MagazineContents;
import io.redspace.irons_artifice.registry.IronsArtificeEntities;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.irons_artifice.registry.IronsArtificeSounds;
import net.minecraft.world.item.ItemStack;

/**
 * The musket turret's shot (#478): Iron's Arms' own {@link Bullet}, with a musket's shot profile (its damage, speed,
 * gravity and drag, after the server's gun overrides for the musket), so a turret's round hits as a musket's does and
 * draws the mod's trail and impact. Iron's Arms puts a bullet's damage in the gun, not the round (it has one loose
 * bullet), so the turret is the gun: the musket it is built from. Ownerless, as the arrow turret's arrows are. Loaded
 * only when {@code irons_artifice} is ({@code ExileCore}); Iron's Arms is compile-only.
 */
public final class IronsArmsTurret {
    private IronsArmsTurret() {}

    public static void init() {
        GunLauncher.install((level, muzzle, round) -> {
            ShotComponentMap components = Guns.MUSKET.baseProfile();
            GunConfig.handleConfigModifications(IronsArtificeItems.MUSKET.get(), components);
            Bullet bullet = new Bullet(IronsArtificeEntities.BULLET.get(), level);
            bullet.applyProfile(new ShotProfile(ItemStack.EMPTY, Guns.MUSKET, MagazineContents.EMPTY, components));
            bullet.setPos(muzzle);
            return bullet;
        }, IronsArtificeSounds.MUSKET_SHOOT);
    }
}
