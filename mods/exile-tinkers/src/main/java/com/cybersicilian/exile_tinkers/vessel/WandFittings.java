package com.cybersicilian.exile_tinkers.vessel;

import com.cybersicilian.exile.rules.spellcraft.WandParts.*;
import com.cybersicilian.exile_core.spellcraft.deck.VesselHolder;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.mojang.serialization.Codec;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.registries.*;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/** A removable mounting over a cut, plus a channel, socket stones and a passive inscription. */
public final class WandFittings {
    private WandFittings() {}
    static final String BLANK="exile_core:starglass_shard";
    private static final Map<Part,DeferredItem<Piece>> ITEMS=new EnumMap<>(Part.class);
    private static Supplier<DataComponentType<List<String>>> installed;
    static void register(DeferredRegister.Items items,DeferredRegister.DataComponents components) {
        for (Part p:Part.values())
            ITEMS.put(p,items.register("fitting_"+p.id(),() -> new Piece(p)));
        installed=components.registerComponentType("wand_fittings",b -> b
                .persistent(Codec.STRING.listOf(0,11))
                .networkSynchronized(ByteBufCodecs.stringUtf8(48).apply(ByteBufCodecs.list(11))));
        ToolPlans.register(new FittingPlans());
    }
    static ItemStack item(Part p) { return new ItemStack(ITEMS.get(p).get()); }
    static Optional<Build> read(ItemStack stack) {
        return stack.has(installed.get())?Build.decode(stack.get(installed.get())):Optional.of(Build.BARE);
    }
    static void write(ItemStack stack,Build next) {
        // Empty is distinct from absent. Lifting the last part never disables draw checks.
        stack.set(installed.get(),next.ids());
    }
    public static boolean has(ItemStack stack,Part part) {
        return stack.getItem() instanceof VesselItem && read(stack).filter(b -> b.has(part)).isPresent();
    }
    static VesselHolder.Frame frame(ItemStack stack,boolean staff) {
        var parts=read(stack);
        return new VesselHolder.Frame(Vessels.cut(stack,staff),parts.orElse(Build.BARE),
                ToolStack.from(stack).isBroken(),parts.isPresent(),stack.has(installed.get()));
    }
    /** One blank first, then the listed loose materials. Missing optional material makes its one recipe unavailable. */
    static List<String> materials(Part part) {
        String ingredients=switch (part) {
            case APPRENTICE_FOCUS -> "glass copper_ingot";
            case ADEPT_FOCUS -> "glass amethyst_shard copper_ingot";
            case MAGE_FOCUS -> "glass amethyst_shard gold_ingot obsidian";
            case ARCHMAGE_FOCUS -> "glass amethyst_shard gold_ingot obsidian diamond echo_shard";
            case ASTRAL_FOCUS -> "glass amethyst_shard gold_ingot obsidian diamond echo_shard ender_pearl";
            case MYTHIC_FOCUS -> "glass amethyst_shard gold_ingot obsidian diamond echo_shard ender_pearl nether_star";
            case APPRENTICE_CONDUIT -> "copper_ingot iron_nugget";
            case ADEPT_CONDUIT -> "copper_ingot iron_nugget gold_ingot";
            case MAGE_CONDUIT -> "copper_ingot iron_nugget gold_ingot lapis_lazuli";
            case ARCHMAGE_CONDUIT -> "copper_ingot iron_nugget gold_ingot lapis_lazuli diamond";
            case ASTRAL_CONDUIT -> "copper_ingot iron_nugget gold_ingot lapis_lazuli diamond ender_pearl";
            case MYTHIC_CONDUIT -> "copper_ingot iron_nugget gold_ingot lapis_lazuli diamond ender_pearl nether_star";
            case WILLOW_SHAFT -> "stick hexalia:willow_planks";
            case OAK_SHAFT -> "stick oak_planks";
            case BLAZE_ROD_SHAFT -> "stick blaze_rod";
            case OBSIDIAN_SHAFT -> "stick obsidian";
            case AMETHYST_BINDING -> "string amethyst_shard";
            case SILK_BINDING -> "string feather";
            case COPPER_SOCKET -> "flint copper_ingot";
            case ENDER_PEARL_SOCKET -> "flint ender_pearl";
            case STARGLASS_SOCKET -> "flint exile_core:starglass_shard";
            case NETHER_STAR_SOCKET -> "flint nether_star";
            case QUARTZ_SOCKET -> "flint quartz";
            case HIVE_SOCKET -> "flint honeycomb";
            case SWIFT_INSCRIPTION -> "paper ink_sac feather";
            case ECHO_INSCRIPTION -> "paper ink_sac redstone";
            case ELEMENTAL_INSCRIPTION -> "paper ink_sac blaze_powder";
            case FAMILIAR_INSCRIPTION -> "paper ink_sac bone";
            case ARTIFICER_INSCRIPTION -> "paper ink_sac wheat";
        };
        List<String> result=new ArrayList<>();
        result.add(BLANK);
        for (String s:ingredients.split(" ")) result.add(s.contains(":")?s:"minecraft:"+s);
        return List.copyOf(result);
    }
    static List<ItemStack> bill(Part p) {
        return materials(p).stream().map(s -> new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(s)))).toList();
    }
    static List<VesselHolder.Fitting> catalogue() {
        return Arrays.stream(Part.values()).map(p -> new VesselHolder.Fitting(p,item(p),bill(p))).toList();
    }
    static String joins(List<ItemStack> items) {
        var text=new StringJoiner(" + ");
        for (ItemStack it:items) text.add(it.isEmpty()?"Unavailable":it.getHoverName().getString());
        return text.toString();
    }
    static final class Piece extends Item {
        final Part part;
        Piece(Part part) { super(new Item.Properties().stacksTo(1)); this.part=part; }
        @Override public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> lines,TooltipFlag flag) {
            lines.add(Component.literal(part.description).withStyle(ChatFormatting.AQUA));
            lines.add(Component.literal("Act "+part.act+" · Crafting Stump").withStyle(ChatFormatting.GRAY));
            if (flag.isAdvanced()) {
                for (ItemStack ingredient:bill(part)) lines.add(Component.literal("  + ")
                        .append(ingredient.isEmpty()?Component.literal("Unavailable"):ingredient.getHoverName())
                        .withStyle(ChatFormatting.GOLD));
            } else lines.add(Component.literal("F6 · Wand · Upgrade Wand").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
