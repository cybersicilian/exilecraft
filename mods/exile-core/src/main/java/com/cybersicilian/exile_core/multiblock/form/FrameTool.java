package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.service.ServiceBook;
import com.cybersicilian.exile.rules.multiblock.upgrade.RackTree;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect;
import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Complete bolt-on assemblies. Each belongs to a single paid face. Material, task,
 * host and performance are independent of the underlying frame and the control grade. */
public final class FrameTool extends Item implements FacadeItem {
    public record Rating(int outlets, int reach, double factor, double speed, double efficiency,
                         double capacity, double yield) {
        public Rating {
            if (outlets < 1 || outlets > 32 || reach < 1 || reach > 128 || !(factor > 0 && factor <= 2)
                    || !(speed>0 && speed<=1 && efficiency>0 && efficiency<=1 && capacity>0 && capacity<=1
                    && yield>0 && yield<=1)) throw new IllegalArgumentException("Invalid attachment rating");
        }
    }
    public record Spec(String group, String name, String kind, String source, String host,
                       String rule, String profile) {
        boolean matches(ResourceLocation id) { return host == null || host.equals(id.toString()); }
        boolean yard() { return group.equals("yard"); }
        boolean bay() { return group.equals("bay"); }
        boolean trim() { return group.equals("trim"); }
        boolean service() { return group.equals("service") || yard(); }
    }
    private record Book(Map<String,Rating> grades, Map<String,Spec> assemblies) {}
    private static final Map<String,Supplier<? extends Item>> ITEMS = new LinkedHashMap<>();

    final String series;
    final Spec spec;
    final Rating rating;
    private final PanelGrade grade;
    private final String label;

    private FrameTool(String series, Spec spec, PanelGrade grade, Rating rating) {
        super(new Item.Properties().stacksTo(16));
        this.series=series;
        this.spec=spec;
        this.grade=grade;
        this.rating=rating;
        this.label=Character.toUpperCase(grade.id().charAt(0))+grade.id().substring(1)+" "+spec.name();
    }

    @Override public FrameSocket.Role role() { return FrameSocket.Role.UPGRADE; }
    @Override public PanelGrade grade() { return grade; }
    @Override public String model() { return "exile_core:formed/facades/mounted/"+grade.id()+"_"+spec.profile(); }
    @Override public Component getName(ItemStack stack) {
        return Component.translatableWithFallback(getDescriptionId(),label);
    }
    public boolean connector() { return series.equals("upgrade_connector"); }
    public boolean rack() { return spec.kind().equals("rack"); }
    static final int LEACH=8;
    int bank(int priority) {
        if (series.equals("efficiency_regulator")) return StationTools.REGULATOR;
        if (series.equals("air_handler")) return StationTools.FAN;
        if (series.equals("yard_dissolving_plant")) return LEACH;
        if (series.equals("yard_rbmk") || series.equals("yard_greenhouse")) return StationHeat.THERMAL;
        if (spec.kind().equals("processing")) return 1+priority;
        if (spec.bay()) return 5;
        if (series.equals("heat_exchanger")) return DockInterlock.COOLING;
        if (series.equals("pressure_vessel")) return DockInterlock.FUEL;
        if (series.equals("recovery_assembly")) return DockInterlock.SORT;
        return 0;
    }
    /** A booster alters storage only on an actual energy inlet. */
    boolean capacitor() { return series.equals("charge_acceptor") || series.equals("buffer_connector"); }
    public boolean movable() {
        return switch (spec.profile()) {
            case "fan","indexer","recovery","spindle","chamber","anvil",
                   "winch","chuck","cam","valve","guide","louvre","screen" -> true;
            default -> false;
        };
    }
    public boolean piston() { return spec.profile().equals("chamber") || spec.profile().equals("anvil"); }
    public float travel() { return spec.profile().equals("anvil") ? .88f : spec.profile().equals("spindle") ? .52f : -.96f; }
    public boolean linear() {
        return piston() || switch (spec.profile()) {
            case "spindle","guide","louvre","screen" -> true;
            default -> false;
        };
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack,context,lines,flag);
        String detail=connector() ? rating.outlets()+" rack slots · "+rating.reach()+" block reach"
                : rack() ? "Join adjacent Machine Frames into an upgrade rack"
                : spec.yard() ? "Leave one block clear, then build the yard"
                : spec.bay() ? "Inspect completed sections of this extension"
                : spec.trim() ? "Adjust a matching installed part"
                : spec.kind().equals("processing") ? "One extra working head · needs power and a free lane"
                : spec.kind()+" · "+Math.round(rating.factor()*100)+"% rating";
        lines.add(Component.literal(detail).withStyle(ChatFormatting.GOLD));
        if (spec.host()!=null) {
            var host=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(spec.host()))
                    .map(net.minecraft.world.level.block.Block::getName)
                    .orElseGet(()->Component.literal(spec.host()));
            lines.add(host.copy().withStyle(ChatFormatting.GRAY));
        }
        String help=connector()?"connector":rack()?"rack":"direct";
        lines.add(Component.translatable("tooltip.exile_core.mounted."+help).withStyle(ChatFormatting.GRAY));
        if (connector()) lines.add(Component.translatable("tooltip.exile_core.mounted.panel").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatableWithFallback("tooltip.exile_core.mounted",
                "Fit to an exposed Machine Frame face. Recover with a forming hammer.").withStyle(ChatFormatting.GRAY));
    }

    /** A single purchased head always means one chamber. A better housing reduces its load. */
    UpgradeEffect effect(ResourceLocation host) {
        if (capacitor() || spec.bay()) return UpgradeEffect.NONE;
        if (spec.service()) {
            var fit = ServiceBook.forFrame(host,ResourceLocation.parse(spec.source()));
            if (fit==null || !fit.kind().equals(spec.kind())) return UpgradeEffect.NONE;
            var base = fit.effect();
            double k = rating.factor();
            return new UpgradeEffect(k*base.speed(),k*base.efficiency(),k*base.capacity(),base.chambers(),
                    Math.min(1,k*base.yield()),false);
        }
        double k=spec.trim()?.4:1;
        return switch (spec.kind()) {
            case "speed" -> new UpgradeEffect(k*rating.speed()*(series.equals("compound_drive")?1.25:1),
                    -k*rating.speed()*(series.equals("compound_drive")?1:.5),0,0,0,false);
            case "efficiency" -> new UpgradeEffect(0,k*rating.efficiency(),0,0,0,false);
            case "processing" -> new UpgradeEffect(0,0,0,1,0,false);
            case "capacity" -> new UpgradeEffect(0,0,k*rating.capacity()*(series.equals("charge_acceptor")?.5:1),0,0,false);
            case "yield" -> new UpgradeEffect(0,0,0,0,k*rating.yield(),false);
            case "extender" -> series.equals("buffer_connector")
                    ? new UpgradeEffect(0,0,rating.capacity()*.5,0,0,false) : UpgradeEffect.NONE;
            default -> UpgradeEffect.NONE;
        };
    }

    /** Include the real per-pass load of the additional feed and transmission.
     * Never make a free pass, even when the base machine has a tuned drive. */
    int cost(int fe) {
        if (fe<=0) return 0;
        return (int)Math.min(Integer.MAX_VALUE,fe+Math.ceil(fe*(.26-rating.efficiency())));
    }

    static ItemStack stack(String name,PanelGrade grade) {
        var entry=ITEMS.get(grade.id()+"_mounted_"+name);
        return entry==null ? ItemStack.EMPTY : new ItemStack(entry.get());
    }

    static void register(DeferredRegister.Items items,IEventBus bus) {
        Book book;
        try (var reader=new InputStreamReader(Objects.requireNonNull(FrameTool.class.getResourceAsStream(
                "/data/exile_core/exile/mounted_tools.json")),StandardCharsets.UTF_8)) {
            book=new Gson().fromJson(reader,Book.class);
        } catch (java.io.IOException e) { throw new IllegalStateException("Missing factory upgrade data",e); }
        for (var grade:PanelGrade.values()) {
            var rating=Objects.requireNonNull(book.grades.get(grade.id()));
            if (rating.outlets()!=RackTree.outlets(grade.ordinal()) || rating.reach()!=RackTree.reach(grade.ordinal()))
                throw new IllegalStateException("Connector progression differs from router: "+grade);
            book.assemblies.forEach((key,spec)->{
                String id=grade.id()+"_mounted_"+key;
                if (spec.kind().equals("conduit") || spec.kind().equals("distributor")) {
                    String label=Character.toUpperCase(grade.id().charAt(0))+grade.id().substring(1)+" "+spec.name();
                    ITEMS.put(id,UpgradeLine.register(items,id,grade,spec.kind().equals("distributor"),label,rating.reach()));
                } else ITEMS.put(id,items.register(id,()->new FrameTool(key,spec,grade,rating)));
            });
        }
        bus.addListener((BuildCreativeModeTabContentsEvent event)->{
            if (event.getTabKey()==CreativeModeTabs.FUNCTIONAL_BLOCKS)
                ITEMS.values().forEach(part->event.accept(part.get()));
        });
    }
}
