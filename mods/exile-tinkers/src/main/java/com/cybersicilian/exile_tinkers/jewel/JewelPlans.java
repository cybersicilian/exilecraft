package com.cybersicilian.exile_tinkers.jewel;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.Plan;
import com.cybersicilian.exile_tinkers.assembly.PlanSource;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.SocketedGems;
import dev.shadowsoffire.apotheosis.socket.gem.GemInstance;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * Third {@link PlanSource} for the assembly bench (#684; docs/gemcutting-and-jewelry.md): reads
 * {@code data/<ns>/exile_tinkers/jewel_plans/*.json}. Each plan names its jewel output ({@code exile_tinkers:ring},
 * {@code pendant}, {@code circlet}), its ordered Tinkers parts ({@code jewel_band}, {@code jewel_chain},
 * {@code jewel_setting}), socket count, and act. Seated with the hammer like tools and guns, graded by
 * {@link JewelBuild}, transferring any cut gems set in the laid settings into the finished jewel's Apotheosis sockets,
 * and training {@link Skill#GEMCUTTING}.
 */
public final class JewelPlans extends SimpleJsonResourceReloadListener implements PlanSource {
    public static final JewelPlans INSTANCE = new JewelPlans();

    public record Spec(ResourceLocation id, Item output, List<Item> parts, int settings, int act) {}

    private volatile List<Spec> specs = List.of();

    private JewelPlans() {
        super(new Gson(), "exile_tinkers/jewel_plans");
    }

    public List<Spec> specs() {
        return specs;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<Spec> out = new ArrayList<>();
        for (Map.Entry<ResourceLocation, JsonElement> e : files.entrySet()) {
            parse(e.getKey(), e.getValue().getAsJsonObject()).ifPresent(out::add);
        }
        specs = List.copyOf(out);
        ExileTinkers.LOGGER.info("Jewel plans: {} of {} loaded", out.size(), files.size());
    }

    private static Optional<Spec> parse(ResourceLocation id, JsonObject json) {
        ResourceLocation outId = ResourceLocation.parse(json.get("output").getAsString());
        Optional<Item> output = BuiltInRegistries.ITEM.getOptional(outId);
        if (output.isEmpty()) {
            return Optional.empty();
        }
        List<Item> parts = new ArrayList<>();
        for (JsonElement p : json.getAsJsonArray("parts")) {
            Optional<Item> part = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(p.getAsString()));
            if (part.isEmpty()) {
                return Optional.empty();
            }
            parts.add(part.get());
        }
        int settings = json.has("settings") ? json.get("settings").getAsInt()
                : (int) parts.stream().filter(i -> i == Jewelry.SETTING.get()).count();
        int act = json.has("act") ? json.get("act").getAsInt() : 1;
        return Optional.of(new Spec(id, output.get(), List.copyOf(parts), Math.max(1, settings), act));
    }

    @Override
    public List<Plan> plans(Level level, List<ItemStack> laid) {
        List<Plan> out = new ArrayList<>();
        for (Spec spec : specs) {
            List<Predicate<ItemStack>> wanted = new ArrayList<>();
            for (Item part : spec.parts()) {
                wanted.add(stack -> stack.is(part) && part instanceof IMaterialItem m
                        && m.canUseMaterial(IMaterialItem.getMaterialFromStack(stack).getId()));
            }
            ToolPlans.match(wanted, laid).map(ordered -> new JewelPlan(spec, ordered))
                    .filter(plan -> !plan.build().isEmpty()).ifPresent(out::add);
        }
        return out;
    }

    public record JewelPlan(Spec spec, List<ItemStack> ordered) implements Plan {
        @Override
        public Skill skill() {
            return Skill.GEMCUTTING;
        }

        @Override
        public ResourceLocation id() {
            return spec.id();
        }

        @Override
        public Item output() {
            return spec.output();
        }

        @Override
        public ItemStack build() {
            // Test the whole combination on a fresh stack. Each insertion sees earlier gems,
            // including unique ones. A rejected gem must leave its setting on the bench.
            ItemStack jewel = new ItemStack(spec.output());
            SocketHelper.setSockets(jewel, spec.settings());
            for (ItemStack part : ordered) {
                ItemStack gem = SetGem.in(part);
                if (gem.isEmpty()) continue;
                if (!SocketHelper.canSocketGemInItem(jewel, gem)) return ItemStack.EMPTY;
                // socketGemInItem fires ItemSocketingEvent. A preview must never claim a real insertion.
                int slot = SocketHelper.getFirstEmptySocket(jewel);
                if (slot < 0) return ItemStack.EMPTY;
                var gems = new ArrayList<>(SocketHelper.getGems(jewel).gems());
                gems.set(slot, GemInstance.socketed(jewel, gem, slot));
                SocketHelper.setGems(jewel, new SocketedGems(gems));
            }
            return jewel;
        }

        @Override
        public ItemStack finish(ForgeQuality fit) {
            if (build().isEmpty()) return ItemStack.EMPTY;
            ItemStack jewel = new ItemStack(spec.output());
            SocketHelper.setSockets(jewel, spec.settings());
            JewelBuild build = JewelBuild.of(ordered, fit);
            jewel.set(Jewelry.JEWEL_BUILD.get(), build);
            for (ItemStack part : ordered) {
                ItemStack gem = SetGem.in(part);
                if (gem.isEmpty()) continue;
                jewel = SocketHelper.socketGemInItem(jewel, gem);
                if (jewel.isEmpty()) return ItemStack.EMPTY;
            }
            MaterialId primary = build.primaryMaterial();
            if (!primary.equals(MaterialId.UNKNOWN)) {
                Component matName = Component.translatable("material." + primary.getNamespace() + "." + primary.getPath());
                jewel.set(DataComponents.ITEM_NAME,
                        Component.empty().append(matName).append(" ").append(spec.output().getDescription()));
            }
            return jewel;
        }
    }
}
