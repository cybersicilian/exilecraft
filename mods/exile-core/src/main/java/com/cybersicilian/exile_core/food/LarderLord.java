package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Cooking's Larder Lord (#1819): a container inside a room of the holder's own home ({@link Houses#inHome}) is their
 * storehouse, and the food in it never passes Good. {@link StoredFood} calls {@link #hold} when the holder opens or
 * closes it, before it ages the food: a stack that was Good or better when the box was last settled
 * ({@link StoredFood#SETTLED_DAY}) is set back to the last day of Good. Food that had already turned when it went in
 * is left as it is, so a storehouse never mends rot. A box first opened under the perk has no settled day yet and is
 * only held from then on.
 */
public final class LarderLord {
    public static final String LARDER_LORD = "cooking.larder_lord";

    private LarderLord() {}

    /** The opener holds Larder Lord: their storehouse boxes among {@code blocks} keep their food at Good. */
    static void hold(ServerPlayer p, Set<BlockEntity> blocks) {
        if (blocks.isEmpty() || !ExileSkills.has(p, LARDER_LORD)) return;
        long today = FoodStacks.today(p.level());
        for (BlockEntity be : blocks) {
            if (!(be instanceof Container c) || be.getLevel() != p.level() || !be.hasData(StoredFood.SETTLED_DAY)
                    || !Houses.inHome(p, be.getBlockPos())) continue;
            long since = be.getData(StoredFood.SETTLED_DAY);
            if (since == Long.MIN_VALUE) continue;
            boolean changed = false;
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack stack = c.getItem(i);
                FoodStamp s = stack.get(ExileFood.STAMP.get());
                if (s == null) continue;
                long latest = lastGoodAge(s.shelf());
                if (latest < 0 || today - s.batchDay() <= latest) continue;
                if (s.stage(since).ordinal() > Spoilage.Stage.GOOD.ordinal()) continue;   // it had turned already
                stack.set(ExileFood.STAMP.get(), new FoodStamp(today - latest, s.grade(), s.cookLevel(), s.freshDays(),
                        s.rotDays(), s.rots()));
                changed = true;
            }
            if (changed) c.setChanged();
        }
    }

    /** The oldest whole age, in days, at which a food on this shelf is still Good; -1 when it never spoils. */
    static long lastGoodAge(Spoilage.Shelf shelf) {
        if (shelf.neverSpoils()) return -1;
        double third = (shelf.rotDays() - shelf.freshDays()) / 3.0;
        return Math.max(0, (long) Math.ceil(shelf.freshDays() + third) - 1);
    }
}
