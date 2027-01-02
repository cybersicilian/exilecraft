package com.cybersicilian.exile_core.multiblock.form;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Rates and batches may only narrow the hardware. A zero limit uses the part's rating.
 * A reserve stays in an output slot or single tank, or leaves room in an input. */
public record HatchPolicy(Mode mode,List<Match> filter,int rate,int batch,int reserve) {
    public enum Mode { OPEN, ALLOW, DENY, CLOSED }
    public static final HatchPolicy OPEN=new HatchPolicy(Mode.OPEN,List.of(),0,0,0);
    public static final HatchPolicy CLOSED=new HatchPolicy(Mode.CLOSED,List.of(),0,0,0);

    public sealed interface Match permits Named, Sample {}
    private enum Sample implements Match {
        INSTANCE;
        public String toString() { return "@sample"; }
    }
    public record Named(ResourceLocation id,boolean tag) implements Match {
        boolean item(ItemStack stack) {
            return tag?stack.is(TagKey.create(Registries.ITEM,id)):id.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        }
        boolean fluid(FluidStack stack) {
            return tag?stack.getFluid().is(TagKey.create(Registries.FLUID,id)):id.equals(BuiltInRegistries.FLUID.getKey(stack.getFluid()));
        }
        public String toString() { return (tag?"#":"")+id; }
    }

    public HatchPolicy {
        filter=List.copyOf(filter);
        if (mode==null || rate<0 || batch<0 || reserve<0 || filter.size()>9
                || (mode==Mode.ALLOW || mode==Mode.DENY)==filter.isEmpty())
            throw new IllegalArgumentException("Invalid hatch settings");
    }

    public String expression() { return String.join(",",filter.stream().map(Match::toString).toList()); }
    public boolean enabled() { return mode!=Mode.CLOSED; }
    public boolean filtered() { return !filter.isEmpty(); }

    private boolean accepts(Predicate<Match> test) {
        return switch(mode) {
            case OPEN -> true;
            case CLOSED -> false;
            case ALLOW -> filter.stream().anyMatch(test);
            case DENY -> filter.stream().noneMatch(test);
        };
    }

    public boolean usesSample() { return filter.contains(Sample.INSTANCE); }
    boolean accepts(ItemStack stack,Predicate<ItemStack> sample) {
        if (usesSample() && sample==null) return false;
        return accepts(candidate->candidate instanceof Named id?id.item(stack):sample.test(stack));
    }
    boolean accepts(FluidStack stack) { return accepts(candidate->candidate instanceof Named id && id.fluid(stack)); }
    int limit(int rating) { return rate==0?rating:Math.min(rate,rating); }
    int take(int offer) { return batch==0?offer:Math.min(batch,offer); }
    int free(int available) { return Math.max(0,Math.max(0,available)-reserve); }

    public static HatchPolicy decode(Role role,PanelGrade grade,Mode mode,String expression,int rate,int batch,int reserve) {
        if (!role.rated() || grade==null || expression.length()>192) throw new IllegalArgumentException();
        var choices=new ArrayList<Match>();
        boolean liquid=role==Role.FLUID || role==Role.DRAIN;
        if (!expression.isEmpty()) {
            if (role==Role.RECEIVER || role==Role.GENERATOR || role==Role.OPTICAL) throw new IllegalArgumentException();
            for (String part:expression.split(",",-1)) {
                String key=part.strip();
                if (key.equals("@sample") && !liquid && !choices.contains(Sample.INSTANCE)) {
                    choices.add(Sample.INSTANCE);
                    continue;
                }
                boolean tag=key.startsWith("#");
                if (tag) key=key.substring(1);
                var id=ResourceLocation.tryParse(key);
                if (id==null || id.getPath().isEmpty() || id.getPath().equals("air") && !tag
                        || !tag && !(liquid?BuiltInRegistries.FLUID.containsKey(id):BuiltInRegistries.ITEM.containsKey(id))
                        || tag && !(liquid?BuiltInRegistries.FLUID.getTag(TagKey.create(Registries.FLUID,id)).isPresent():
                                    BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM,id)).isPresent()))
                    throw new IllegalArgumentException("Unknown resource");
                choices.add(new Named(id,tag));
            }
        }
        if (choices.size()>grade.filterSlots() || rate>FrameRates.maximum(role,grade) || batch>FrameRates.maximum(role,grade))
            throw new IllegalArgumentException("Above interface rating");
        var result=new HatchPolicy(mode,choices,rate,batch,reserve);
        if (result.expression().length()>192) throw new IllegalArgumentException("Filter too long");
        return result;
    }

    CompoundTag save() {
        var tag=new CompoundTag();
        tag.putString("mode",mode.name());
        tag.putString("filter",expression());
        tag.putInt("rate",rate);
        tag.putInt("batch",batch);
        tag.putInt("reserve",reserve);
        return tag;
    }

    static HatchPolicy restore(Role role,PanelGrade grade,CompoundTag tag) {
        try {
            return decode(role,grade,Mode.valueOf(tag.getString("mode")),tag.getString("filter"),
                    tag.getInt("rate"),tag.getInt("batch"),tag.getInt("reserve"));
        } catch (IllegalArgumentException bad) { return CLOSED; }
    }
}
