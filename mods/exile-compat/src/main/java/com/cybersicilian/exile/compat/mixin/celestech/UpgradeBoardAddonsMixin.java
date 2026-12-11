package com.cybersicilian.exile.compat.mixin.celestech;

import com.crist.celestech.mejoras.AlmacenMejoras;
import com.crist.celestech.mejoras.EfectosMejora;
import com.cybersicilian.exile.compat.celestech.OritechAddonChips;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * CelesTech's upgrade board counts the chips Oritech's addons stand for beside its slotted ones (#1399,
 * {@link OritechAddonChips}). Every CelesTech machine reads its speed, draw, capacity and yield through the board's
 * {@code efectos()}, so this is the one seam; the slots, the menu and the heat are CelesTech's own.
 */
@Mixin(value = AlmacenMejoras.class, remap = false)
public abstract class UpgradeBoardAddonsMixin implements OritechAddonChips.Board {
    @Shadow(remap = false)
    private boolean sucio;

    @Unique
    private List<ItemStack> exile_compat$addonChips = List.of();

    @Override
    public void exile_compat$setAddonChips(List<ItemStack> chips) {
        if (OritechAddonChips.same(exile_compat$addonChips, chips)) return;
        exile_compat$addonChips = List.copyOf(chips);
        sucio = true; // the board recomputes its effects on the next read
    }

    @Redirect(method = "efectos", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/crist/celestech/mejoras/EfectosMejora;de(Ljava/lang/Iterable;)Lcom/crist/celestech/mejoras/EfectosMejora;"))
    private EfectosMejora exile_compat$withAddons(Iterable<ItemStack> chips) {
        if (exile_compat$addonChips.isEmpty()) return EfectosMejora.de(chips);
        List<ItemStack> all = new ArrayList<>();
        chips.forEach(all::add);
        all.addAll(exile_compat$addonChips);
        return EfectosMejora.de(all);
    }
}
