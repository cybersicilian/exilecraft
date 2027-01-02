package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.rockhound.GemFinds;
import com.cybersicilian.exile_core.rockhound.SpecimenTable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

final class StreamStones {
    private StreamStones() {}
    private static final int PAN = 12;

    private static boolean running(PerkAction c) {
        if (!c.block) return false;
        for (var side : Direction.values()) {
            var next = c.b.relative(side);
            if (!c.l.hasChunkAt(next)) continue;
            var fluid = c.l.getFluidState(next);
            if (fluid.is(FluidTags.WATER) && !fluid.isSource()) return true;
        }
        return false;
    }

    static boolean canPan(PerkAction c) {
        return c.h.is(Items.GRAVEL) && c.h.getCount() >= PAN && c.o.is(Items.BOWL) && running(c);
    }

    static boolean pan(PerkAction c) {
        if (!canPan(c)) return false;
        c.h.consume(has(c.p, "gemcutting.pan_for_chips") ? PAN - 3 : PAN, c.p);
        give(c.p,new ItemStack(Items.AMETHYST_SHARD));
        return true;
    }

    static boolean canTumble(PerkAction c) {
        return c.data.contains("tumble") || (c.h.is(Items.STONE) || c.h.is(ItemTags.STONE_TOOL_MATERIALS))
                && c.edit() && running(c);
    }

    static boolean pebble(ItemStack stone) {
        return stone.is(Items.FLINT) && marked(stone,"pebble");
    }

    static boolean tumble(PerkAction c) {
        var data = c.data;
        if (!data.contains("tumble")) {
            if (!canTumble(c)) return false;
            data.putString("tumbleWorld",c.l.dimension().location().toString());
            data.putLong("tumble",c.b.asLong());
            c.h.consume(1,c.p);
            return c.buff("smooth", has(c.p, "gemcutting.tumble") ? 6000 : 12000);
        }
        // The bank can dry up or wash away. Collect within reach of the original site in its own dimension.
        var site = BlockPos.of(data.getLong("tumble"));
        if (!data.getString("tumbleWorld").equals(c.l.dimension().location().toString())
                || !c.p.blockPosition().closerThan(site,6)) {
            return c.say(data.getString("tumbleWorld")+" · "+site.toShortString());
        }
        if (active(c.p,"smooth")) return c.say("Still tumbling · "+((data.getLong("smooth")-c.now+19)/20)+" s");
        var stone = named(Items.FLINT,"Tumbled pebble");
        mark(stone,"pebble","1");
        data.remove("tumble");
        data.remove("tumbleWorld");
        data.remove("smooth");
        give(c.p,stone);
        return true;
    }

    static @Nullable SpecimenTable.Row sample(PerkAction c) {
        var biome = c.l.getBiome(c.b);
        SpecimenTable.Row possible = null;
        for (var row : SpecimenTable.rows()) {
            if (row.itself() || !row.fits(c.s,c.b,biome) || !row.inRing(c.l,c.b)) continue;
            if (row.heart() > 0) return row;
            if (possible == null && row.gem() != null) possible = row;
        }
        return possible;
    }

    static boolean streak(PerkAction c) {
        var row = sample(c);
        if (row == null) return false;
        var find = row.plainFind();
        if (find.isEmpty()) return false;
        c.show(find);
        if (row.heart() <= 0) return c.say("Possible find · "+label(find));
        int count = GemFinds.touching(c.l,c.b,row);
        String info = count < row.heart() ? "Outer ore" :
                ExileSkills.has(c.p,GemFinds.HEARTSTONE) ? "Mine this first" : "Requires Heartstone";
        return c.say(label(find)+" · "+count+"/"+row.heart()+" faces · "+info);
    }
}
