package com.cybersicilian.exile_core.food.larder;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.KegTemperature;
import com.cybersicilian.exile_core.skills.BlockSense;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/** Work only on the real cellar adapters and their exposed inventory faces. */
public final class FermentCare {
    private FermentCare() {}
    private static final String SKIMMED="exile_skimmed";

    public static boolean vessel(ServerLevel level,BlockPos at) {
        if (!level.hasChunkAt(at)) return false;
        var be=level.getBlockEntity(at);
        return be!=null && Ferment.any(be);
    }

    static ItemStack lift(IItemHandler handler,long today,boolean simulate) {
        if (handler==null) return ItemStack.EMPTY;
        for (int i=0;i<handler.getSlots();i++) {
            ItemStack preview=handler.extractItem(i,handler.getStackInSlot(i).getCount(),true);
            if (preview.isEmpty() || FoodStacks.stage(preview,today)!=Spoilage.Stage.SPOILING
                    || preview.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(SKIMMED)) continue;
            if (simulate) return preview;
            ItemStack saved=handler.extractItem(i,preview.getCount(),false);
            if (saved.isEmpty()) return ItemStack.EMPTY;
            var stamp=saved.get(ExileFood.STAMP.get());
            if (stamp!=null) {
                saved.set(ExileFood.STAMP.get(),stamp.withShelf(new Spoilage.Shelf(stamp.freshDays(),stamp.rotDays()+1,true)));
                CustomData.update(DataComponents.CUSTOM_DATA,saved,tag -> tag.putBoolean(SKIMMED,true));
            }
            return saved;
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack skim(ServerLevel level,BlockPos at,boolean simulate) {
        if (!vessel(level,at)) return ItemStack.EMPTY;
        long today=FoodStacks.today(level);
        for (Direction face:Direction.values()) {
            var item=lift(level.getCapability(Capabilities.ItemHandler.BLOCK,at,face),today,simulate);
            if (!item.isEmpty()) return item;
        }
        return ItemStack.EMPTY;
    }

    /** The five bands follow the keg recipe's temperature test. Room-temperature batches accept the middle three. */
    static boolean fits(int measured,int target) {
        if (measured<1 || measured>5) return false;
        return switch (target) {
            case 1,2 -> measured<=target;
            case 3 -> measured>=2 && measured<=4;
            case 4,5 -> measured>=target;
            default -> false;
        };
    }

    static String band(int t) {
        return switch (t) {
            case 1 -> "frigid";
            case 2 -> "cold or colder";
            case 3 -> "chilly to warm";
            case 4 -> "warm or hotter";
            case 5 -> "hot";
            default -> "unknown";
        };
    }

    /** Read real thermometers once per survey, including kegs outside the nearby search.
     * A room without a loaded thermometer cannot give a reliable reading. */
    public static boolean rooms(ServerPlayer p) {
        var level=p.serverLevel();
        if (!com.cybersicilian.exile_core.house.Houses.inHome(p,p.blockPosition())) return false;
        var home=com.cybersicilian.exile_core.house.HouseData.get(p.server).of(
                com.cybersicilian.exile_core.character.Characters.id(p));
        var options=new java.util.TreeMap<Integer,java.util.Set<String>>();
        var type=net.minecraft.core.registries.BuiltInRegistries.RECIPE_TYPE.getOptional(KegBrews.FERMENTING).orElse(null);
        if (type!=null) for (var entry:level.getRecipeManager().getRecipes()) {
            var recipe=entry.value();
            if (recipe.getType()!=type) continue;
            var drink=recipe.getResultItem(level.registryAccess());
            if (!drink.isEmpty()) options.computeIfAbsent(KegBrews.temperature(level,recipe),k->new java.util.TreeSet<>())
                    .add(drink.getHoverName().getString());
        }
        var matches=new java.util.TreeMap<Integer,java.util.Set<String>>();
        var lines=new java.util.ArrayList<net.minecraft.network.chat.Component>();
        for (var room:home.rooms) {
            int[] b=room.bounds();
            if (b.length<6) continue;
            for (int x=b[0]>>4;x<=b[3]>>4;x++) for (int z=b[2]>>4;z<=b[5]>>4;z++) {
                var chunk=level.getChunkSource().getChunkNow(x,z);
                if (chunk==null) continue;
                for (var be:chunk.getBlockEntities().values()) {
                    if (!(be instanceof LastFerment)) continue;
                    var at=be.getBlockPos();
                    if (at.getX()<b[0] || at.getY()<b[1] || at.getZ()<b[2]
                            || at.getX()>b[3] || at.getY()>b[4] || at.getZ()>b[5]) continue;
                    int actual=KegTemperature.of(be);
                    for (int target:options.keySet()) if (fits(actual,target))
                        matches.computeIfAbsent(target,k->new java.util.TreeSet<>()).add(room.type()+" ("+at.toShortString()+")");
                }
            }
        }
        lines.add(net.minecraft.network.chat.Component.literal("Cellar Sense"));
        options.forEach((target,drinks)->{
            lines.add(net.minecraft.network.chat.Component.literal(String.join(", ",drinks)+" · "+band(target)));
            lines.add(net.minecraft.network.chat.Component.literal(matches.containsKey(target)
                    ? String.join(", ",matches.get(target)) : "No matching keg in loaded rooms"));
        });
        if (options.isEmpty()) lines.add(net.minecraft.network.chat.Component.literal("No keg recipes available"));
        Cue.read(p,lines);
        return true;
    }

    public static String survey(ServerPlayer p,BlockPos at,ItemStack order) {
        ServerLevel level=p.serverLevel();
        var be=level.getBlockEntity(at);
        if (!(be instanceof LastFerment last)) return "";
        var brew=order.isEmpty() ? KegBrews.byId(level,last.exile$lastFerment()) : KegBrews.forOrder(level,order);
        if (brew.isEmpty()) return "Hold a finished keg product or inspect a working keg";
        var recipe=brew.get().recipe().value();
        int want=KegBrews.temperature(level,recipe);
        int here=KegTemperature.of(be);
        var result=recipe.getResultItem(level.registryAccess());
        String hint=result.getHoverName().getString()+" · "+band(want);
        if (fits(here,want)) {
            Cue.mark(p,at);
            return hint+" · This keg suits it";
        }
        for (BlockPos candidate:BlockSense.near(level,at,16,s -> s.is(KegWork.KEGS),32)) {
            if (at.distSqr(candidate)>256 || !fits(KegTemperature.of(level.getBlockEntity(candidate)),want)) continue;
            Cue.mark(p,candidate);
            return hint+" · "+candidate.toShortString();
        }
        return hint+(here<1 ? "" : here<want ? " · Warm this keg" : " · Cool this keg");
    }
}
