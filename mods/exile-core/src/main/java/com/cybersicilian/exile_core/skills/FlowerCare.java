package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.calendar.Season;
import com.cybersicilian.exile.rules.growth.BloomStage;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_core.world.bloom.Blooms;
import com.cybersicilian.exile_core.world.bloom.GardenView;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.state.BlockState;

/** Deadhead trades seed dispersal for a second flush. Evergreen keeps a tended bed open through local winter. */
public final class FlowerCare {
    static final String CLIPPED = "clipped_bloom", BED = "winter_bed";
    static final long OPEN = 1200;

    private FlowerCare() {}

    static boolean planted(CompoundTag t) {
        String kind = t.getString("kind");
        return CLIPPED.equals(kind) || BED.equals(kind);
    }

    static boolean spent(ServerLevel l, BlockPos b, BlockState s) {
        var window = Blooms.window(s.getBlock());
        return window != null && Blooms.stage(l,b,window) == BloomStage.SEED
                && !FieldMarks.get(l).sites.containsKey(b.asLong());
    }

    static boolean clip(PerkAction c) {
        if (!spent(c.l,c.b,c.s) || !FieldMarks.place(c,CLIPPED,0,OPEN + GardenBeds.DAY)) return false;
        Beats.beat(c.p, WorkBeat.SHEAR, "farm");
        c.h.hurtAndBreak(1,c.p,EquipmentSlot.MAINHAND);
        GardenView.show(c.l,c.b,BloomStage.BUD);
        return true;
    }

    static boolean winter(ServerLevel l, BlockPos b, BlockState s) {
        return Blooms.window(s.getBlock()) != null && LocalSeasons.at(l,b).season() == Season.WINTER;
    }

    static boolean tend(PerkAction c) {
        if (!winter(c.l,c.b,c.s)) return false;
        var data = FieldMarks.get(c.l);
        int count = 0;
        for (var b : BlockPos.betweenClosed(c.b.offset(-2,0,-2),c.b.offset(2,0,2))) {
            if (data.sites.size() >= 4096) break;
            if (data.sites.containsKey(b.asLong()) || !GardenBeds.canTend(c.p,b)) continue;
            var s = c.l.getBlockState(b);
            if (!winter(c.l,b,s)) continue;
            var site = new CompoundTag();
            site.putLong("pos",b.asLong());
            site.putUUID("owner",Characters.id(c.p));
            site.putString("block",PerkAction.name(s));
            site.putString("kind",BED);
            site.putLong("end",c.now + 42L*GardenBeds.DAY);
            data.sites.put(b.asLong(),site);
            GardenView.show(c.l,b,BloomStage.BLOOM);
            count++;
        }
        if (count == 0) return false;
        data.setDirty();
        c.h.shrink(1);
        return true;
    }

    static boolean tick(ServerLevel l, BlockPos b, BlockState s, CompoundTag t) {
        boolean valid = t.getLong("end") > l.getGameTime() && PerkAction.name(s).equals(t.getString("block"))
                && Blooms.window(s.getBlock()) != null && (!t.getString("kind").equals(BED) || winter(l,b,s));
        GardenView.show(l,b,valid ? stage(t,l.getGameTime()) : null);
        return valid;
    }

    static BloomStage stage(CompoundTag t, long now) {
        return t.getString("kind").equals(CLIPPED) && t.getLong("end") - now > GardenBeds.DAY
                ? BloomStage.BUD : BloomStage.BLOOM;
    }

    /** Resolve a harvest even on the first tick after reloading. Block drops contain the original plant state. */
    public static BloomStage harvest(ServerLevel l, BlockPos b, BlockState s, BloomStage natural, boolean hand,
            java.util.List<net.minecraft.world.entity.item.ItemEntity> drops) {
        var data = FieldMarks.get(l);
        var t = data.sites.get(b.asLong());
        if (t == null || !planted(t)) return natural;
        boolean valid = tick(l,b,s,t);
        data.sites.remove(b.asLong());
        data.setDirty();
        GardenView.show(l,b,null);
        if (!valid) return natural;
        var stage = stage(t,l.getGameTime());
        if (hand && stage == BloomStage.BLOOM && t.getString("kind").equals(CLIPPED)) {
            drops.stream().map(e -> e.getItem()).filter(item -> item.is(s.getBlock().asItem()) && item.getCount() == 1)
                    .findFirst().ifPresent(item -> item.grow(1));
        }
        return stage;
    }
}
