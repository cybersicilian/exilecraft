package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Recoverable parts. Each machine has one engineering limit shared by all its internal slots.
 * A tuned part contributes its fraction of that limit. It never consumes an external socket. */
public final class FrameComponent extends Block {
    public enum Function { SPEED, CAPACITY, EFFICIENCY }

    private final String label;
    private final Function function;
    private final boolean tuned;

    private FrameComponent(String label, Function function, boolean tuned, boolean wood) {
        super(Properties.of().mapColor(wood ? MapColor.WOOD : MapColor.METAL)
                .strength(wood ? 1.5f : 3f).sound(wood ? SoundType.WOOD : SoundType.METAL));
        this.label = label;
        this.function = function;
        this.tuned = tuned;
    }

    @Override
    public MutableComponent getName() {
        return Component.translatableWithFallback(getDescriptionId(), label);
    }

    public static void init(IEventBus bus) {
        var blocks = DeferredRegister.createBlocks(ExileCore.MODID);
        var items = DeferredRegister.createItems(ExileCore.MODID);
        List<DeferredItem<BlockItem>> stock = new ArrayList<>();
        for (FrameParts.Spec spec : FrameParts.ALL) {
            for (boolean tuned : new boolean[]{false, true}) {
                String name = (tuned ? "tuned_" : "") + spec.id();
                String title = (tuned ? "Tuned " : "") + spec.name();
                var block = blocks.register(name, () -> new FrameComponent(title, spec.function(), tuned, spec.wood()));
                stock.add(items.register(name, () -> new PartItem(block.get(), spec)));
            }
        }
        blocks.register(bus);
        items.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeSections.MACHINERY) stock.forEach(i -> event.accept(i.get()));
        });
    }

    private static final class PartItem extends BlockItem {
        private final FrameParts.Spec spec;

        PartItem(FrameComponent block, FrameParts.Spec spec) {
            super(block, new Item.Properties());
            this.spec = spec;
        }

        @Override public Component getName(ItemStack stack) { return getBlock().getName(); }

        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, ctx, lines, flag);
            lines.add(Component.translatableWithFallback("exile_core.internal.machine", "%s · Act %s",
                    spec.machine(), spec.act()).withStyle(ChatFormatting.GRAY));
            var part = (FrameComponent)getBlock();
            String kind = part.function.name().toLowerCase(Locale.ROOT);
            String bonus = switch (part.function) {
                case SPEED -> "work rate";
                case CAPACITY -> "capacity";
                case EFFICIENCY -> "energy efficiency";
            };
            boolean rated=com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED;
            lines.add(Component.translatableWithFallback("exile_core.internal." + kind + (rated ? ".rated" : ""),
                    "All internals tuned give " + (rated ? "up to " : "") + "+25% " + bonus + ".").withStyle(
                    part.tuned ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
        }
    }

    private record Rating(long revision, Function function, double bonus, com.cybersicilian.exile.rules.chemistry.MakeupTable chemistry) {}
    private static final Map<FormedMasterBlockEntity, Rating> RATINGS = new WeakHashMap<>();

    private static Rating rate(FormedMasterBlockEntity master) {
        int total = 0;
        double tuned = 0;
        Function kind = null;
        for (var state : master.originals().values()) {
            if (!(state.getBlock() instanceof FrameComponent part)) continue;
            total++;
            if (part.tuned) {
                double retained=1;
                if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) {
                    var id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(part);
                    var materials=com.cybersicilian.exile_core.chemistry.MakeupData.assembly(id);
                    // Only the existing tune can incur losses. No added slot, job, output or grade.
                    double loss=switch(part.function) {
                        case EFFICIENCY -> materials.casingLoss();
                        case CAPACITY -> -materials.shockMargin();
                        case SPEED -> materials.friction();
                    };
                    retained-=Math.clamp(loss,0,.5)*.2;
                }
                tuned+=retained;
            }
            kind = part.function;
        }
        return new Rating(master.materialRevision(), kind, total == 0 ? 0 : .25 * tuned / total,
                com.cybersicilian.exile_core.chemistry.MakeupData.table());
    }

    public static UpgradeSearch.Result apply(FormedMachine machine, UpgradeSearch.Result external) {
        if (!(machine instanceof FormedMasterBlockEntity master)) return external;
        Rating rating = RATINGS.get(master);
        if (rating == null || rating.revision != master.materialRevision()
                || rating.chemistry != com.cybersicilian.exile_core.chemistry.MakeupData.table()) {
            rating = rate(master);
            RATINGS.put(master, rating);
        }
        if (rating.bonus == 0) return external;
        UpgradeStats stats = FrameComponentTable.tune(external.stats(), rating.function, rating.bonus);
        return new UpgradeSearch.Result(external.found(), stats, external.open(), external.overGrade());
    }
}
