package com.cybersicilian.exile.compat.celestech;

import com.crist.celestech.mejoras.AlmacenMejoras;
import com.crist.celestech.mejoras.ChipMejoraItem;
import com.crist.celestech.mejoras.Mejorable;
import com.crist.celestech.multibloque.ControladorBE;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Oritech's addons upgrade CelesTech's machines (Ian, 2026-12-01; #1399): Oritech's speed, efficiency, yield and
 * capacitor addon blocks are the one machine-upgrade system for those verbs, so an addon standing against a CelesTech
 * machine's structure counts as the matching CelesTech chip on its upgrade board. CelesTech's own four chip lines are cut
 * (ledger late-tech.csv) once this is seen in game.
 *
 * <p>Every {@link #EVERY} ticks a machine's controller ({@code ControllerAddonsMixin}) looks at the blocks touching its
 * walls and itself, and hands its board ({@code UpgradeBoardAddonsMixin}) one chip per addon, at the chip level of the
 * machine's own tier (1-3: an addon on a tier-2 machine works as a chip II); chips the board refuses by type are left
 * out. The board folds them into its effects beside its slotted chips, and recomputes only when the set changes.
 */
public final class OritechAddonChips {
    /** Ticks between looks for addons. */
    public static final int EVERY = 40;
    /** Oritech's addon block to the CelesTech chip line it stands for. */
    private static final Map<ResourceLocation, String> CHIP = Map.of(
            ResourceLocation.fromNamespaceAndPath("oritech", "machine_speed_addon"), "speed_chip_",
            ResourceLocation.fromNamespaceAndPath("oritech", "machine_efficiency_addon"), "efficiency_chip_",
            ResourceLocation.fromNamespaceAndPath("oritech", "machine_yield_addon"), "yield_chip_",
            ResourceLocation.fromNamespaceAndPath("oritech", "machine_capacitor_addon"), "capacity_chip_");

    /** The board side: what {@code UpgradeBoardAddonsMixin} adds to CelesTech's {@link AlmacenMejoras}. */
    public interface Board {
        /** Sets the chips the addons stand for; the board recomputes its effects when they differ from the last set. */
        void exile_compat$setAddonChips(List<ItemStack> chips);
    }

    private OritechAddonChips() {}

    /** A controller's server tick: every {@link #EVERY} ticks, its addons to its board. */
    public static void tick(ControladorBE controller) {
        Level level = controller.getLevel();
        if (level == null || level.isClientSide || !(controller instanceof Mejorable m)) return;
        BlockPos at = controller.getBlockPos();
        if (Math.floorMod(level.getGameTime() + at.asLong(), EVERY) != 0) return;
        AlmacenMejoras board = m.mejoras();
        if (board == null) return;
        ((Board) (Object) board).exile_compat$setAddonChips(chips(level, controller, board));
    }

    /** One chip per addon touching the machine, at its tier's level, that the board takes. */
    static List<ItemStack> chips(Level level, ControladorBE controller, AlmacenMejoras board) {
        Set<BlockPos> body = new HashSet<>(controller.paredes());
        body.add(controller.getBlockPos());
        Set<BlockPos> seen = new HashSet<>();
        int tier = Math.max(1, Math.min(3, controller.getTier()));
        List<ItemStack> out = new ArrayList<>();
        for (BlockPos p : body) {
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (body.contains(n) || !level.isLoaded(n) || !seen.add(n.immutable())) continue;
                String line = CHIP.get(BuiltInRegistries.BLOCK.getKey(level.getBlockState(n).getBlock()));
                if (line == null) continue;
                Item chip = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("celestech", line + tier));
                if (chip instanceof ChipMejoraItem c && board.aceptaTipo(c.tipo())) out.add(new ItemStack(chip));
            }
        }
        return out;
    }

    /** Whether two chip sets are the same chips in the same order. */
    public static boolean same(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (a.get(i).getItem() != b.get(i).getItem()) return false;
        return true;
    }
}
