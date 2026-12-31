package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.compat.create.Freight;
import com.cybersicilian.exile_core.compat.create.RailFreight;
import com.cybersicilian.exile_core.compat.create.StationStock;
import com.cybersicilian.exile_core.cue.Words;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;

import static com.cybersicilian.exile_core.skills.PerkAction.add;

/** Keep Create optional even when the skills and their guides are registered without it. */
final class FreightPerks {
    private FreightPerks() {}

    static void actions() {
        add("logistics.manifest", "a parcel, gift or filled container",
                "Read the address and full tally without opening it. Only the recipient can read sealed mail.",
                c -> !contents(c).isEmpty(), FreightPerks::manifest);
        add("logistics.fragile", "one Create package",
                "Protect it against crushing, water and rough handling. Other parcels cannot rest on it.",
                c -> create() && Freight.canPad(c.h), c -> Freight.pad(c.h));
        add("logistics.sealed", "one plain Create package and its recipient in sight",
                "Seal this delivery for the character you face. Only they can open it.",
                c -> create() && c.target instanceof ServerPlayer other && other != c.p && other.isAlive()
                        && !other.isSpectator() && !(other instanceof FakePlayer) && Freight.canSeal(c.h),
                c -> Freight.seal(c.h, Characters.id((ServerPlayer) c.target)));
        add("logistics.consolidate", "two plain Create packages with the same address, one in each hand",
                "Pack them together if all stacks fit. Sealed mail and linked orders stay separate.",
                c -> create() && !Freight.merge(c.h, c.o).isEmpty(), FreightPerks::combine);
        add("logistics.milk_run", "a Create schedule you wrote",
                "Toggle skipping empty mail stops. Save edits first. Editing resets this choice.",
                c -> create() && RailFreight.schedule(c.p, c.h, false),
                c -> RailFreight.schedule(c.p, c.h, true));
        add("logistics.cross_dock", "a train station, a sample and off-hand paper named for the destination",
                "Forward plain parcels addressed to this station that contain only this item. Crouch to clear.",
                c -> dock(c, false), c -> dock(c, true));
        add("logistics.just_in_time", "a train station on a barrel with one Create depot beside the barrel",
                "Hold the desired stock and mark the station. The depot tops up the barrel to that count. Crouch to stop.",
                c -> stock(c, false), c -> stock(c, true));
    }

    private static boolean create() { return ModList.get().isLoaded("create"); }

    private static boolean dock(PerkAction c, boolean apply) {
        return create() && c.edit() && RailFreight.dock(c.p, c.b, c.h, c.o, c.crouched, apply);
    }

    private static boolean stock(PerkAction c, boolean apply) {
        return create() && c.edit() && StationStock.mark(c.p, c.b, c.h, c.crouched, apply);
    }

    private static List<ItemStack> contents(PerkAction c) {
        if (create() && Freight.parcel(c.h))
            return Freight.mayOpen(c.h, c.p) ? Freight.contents(c.h) : List.of();
        return FieldObjects.heldCargo(c);
    }

    private static boolean manifest(PerkAction c) {
        var lots = FreightMath.totals(contents(c), ItemStack::isSameItemSameComponents, ItemStack::getCount);
        if (lots.isEmpty()) return false;
        var lines = new ArrayList<Component>();
        String address = create() && Freight.parcel(c.h) ? Freight.address(c.h) : "";
        lines.add(address.isBlank() ? c.h.getHoverName() : Component.literal("→ " + address));
        // Words carries 64 lines. Coalesce long vanilla inventories without cutting off the tail.
        int width = (lots.size() + 62) / 63;
        for (int i = 0; i < lots.size(); i += width) {
            var line = Component.empty();
            for (int j = i; j < Math.min(i + width, lots.size()); j++) {
                var lot = lots.get(j);
                if (j > i) line.append(" · ");
                line.append(lot.count() + " × ").append(lot.sample().getHoverName());
            }
            lines.add(line);
        }
        Words.read(c.p, lines);
        return true;
    }

    private static boolean combine(PerkAction c) {
        ItemStack joined = Freight.merge(c.h, c.o);
        if (joined.isEmpty()) return false;
        c.p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, joined);
        c.p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
        return true;
    }
}
