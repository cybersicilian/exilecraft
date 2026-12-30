package com.cybersicilian.exile_legends.reeve;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

public final class QuarryCheck {
    public static void main(String[] args) {
        var s=new GreatHunts.Standing(ResourceLocation.parse("hunt:ogre"),new UUID(1,4),new UUID(1,5),
            "minecraft:overworld",BlockPos.ZERO,2);
        var book=new GreatHunts.Book();
        book.standing.put(s.key(),s);
        var plain=GreatHunts.Book.load(book.save(new CompoundTag(),null),null).standing.get(s.key());
        assert plain.writ==0 && !plain.marked(null);
        s.quarry=new UUID(1,7);
        s.writ=12;
        var check=GreatHunts.Book.load(book.save(new CompoundTag(),null),null).standing.get(s.key());
        assert check.writ==12 && check.marked(s.quarry) && !check.marked(s.hunter);
        assert check.town.equals(s.town) && check.taken==2;
        assert book.paid.isEmpty() && book.owed.isEmpty();
        System.out.println("PASS legacy and bonded Great Hunt cards, wrong quarry rejected, standing serial survives reeve save");
    }
}
