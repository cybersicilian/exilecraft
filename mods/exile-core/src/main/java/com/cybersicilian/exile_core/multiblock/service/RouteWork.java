package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile_core.storage.nearby.NearbySupplies;
import com.cybersicilian.exile.rules.units.PhysicalUnits;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.service.ProductionRoutes.Route;
import com.cybersicilian.exile_core.multiblock.service.ProductionRoutes.Stock;
import com.cybersicilian.exile_core.progress.Acts;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

/** Only coordinates are commissioned. Check the whole line on demand, without requesting chunk loads. */
final class RouteWork {
    private static final String ROOT = "exile_core.production_routes";
    private RouteWork() {}

    private static String label(ResourceLocation id) {
        if (id.toString().equals("minecraft:end_portal")) return "end portal (aim at the outside of an active frame)";
        if (id.toString().equals("twilightforest:twilight_portal")) return "twilight portal (aim at the pool rim)";
        String station = id.getPath().replace('_', ' ');
        return id.getNamespace().equals("exile_core") || id.getNamespace().equals("minecraft")
                ? station : station + " (" + id.getNamespace() + ")";
    }
    private static String step(Route route, int index) {
        return String.join(" / ", route.steps().get(index).stream().map(RouteWork::label).toList());
    }
    private static String stack(Stock s) {
        return s.count() + " × " + s.item().getDefaultInstance().getHoverName().getString();
    }
    private static String bill(Route r) {
        String result = switch (r.kind()) {
            case SERVICE -> "Service fittings · +1 grade for " + r.amount() + "s";
            case PRODUCT -> stack(r.product());
            case AURA -> label(r.effect()) + " · " + r.amount() + "s · " + r.radius() + "m";
            case REPAIR -> "Worn armour · +" + r.amount() + " durability each";
            case CHARGE -> "Hotbar · up to " + PhysicalUnits.stored(r.amount());
        };
        return r.name() + " · " + stack(r.feed()) + " + " + stack(r.extra()) + " → " + result
                + " · " + (r.ticks() / 20.0) + "s";
    }

    private static void hint(ServerPlayer p, String message) {
        p.displayClientMessage(Component.literal(message), true);
    }

    // A route can recognize an extra station without making its inventory accessible through service pipes.
    static List<ResourceLocation> stations(ServerPlayer p, BlockPos core) {
        ServerLevel level = p.serverLevel();
        if (!level.isLoaded(core) || !(level.getBlockState(core).getBlock() instanceof ServiceCore)
                || ServiceLink.isolated(level, core) || !level.mayInteract(p, core)) return List.of();
        var hosts = new ArrayList<ResourceLocation>();
        for (var side : ServiceLink.SIDES) {
            var eye = core.relative(side);
            var target = eye.relative(side);
            if (!level.isLoaded(eye) || !level.isLoaded(target)
                    || ServiceEye.target(level.getBlockState(eye)) != side) continue;
            var host = ServiceLink.host(level, target);
            // A pack may also use a valid rim as its own station. Check both against the same face.
            var face = level.getBlockState(target);
            if (host != null && !ProductionRoutes.at(host).isEmpty() && available(p, target, host, face))
                hosts.add(host);
            // A horizontal portal is enclosed. Read exactly one rim cell and its immediate inside.
            // Do not turn a frame into an inventory link, bypass a claim or load the far chunk.
            var portal = RouteStation.inside(face);
            if (portal == null || ProductionRoutes.at(portal).isEmpty() || !level.mayInteract(p, target)) continue;
            var inner = target.relative(side);
            if (!level.isLoaded(inner)) continue;
            var field = level.getBlockState(inner);
            if (portal.equals(ServiceLink.id(field)) && available(p, inner, portal, field)) hosts.add(portal);
        }
        return hosts;
    }

    static boolean available(ServerPlayer p, BlockPos target, ResourceLocation host) {
        return available(p, target, host, null);
    }

    private static boolean available(ServerPlayer p, BlockPos target, ResourceLocation host, @Nullable BlockState seen) {
        var level = p.serverLevel();
        if (!level.mayInteract(p, target)) return false;
        if (!RouteStation.ready(host, seen != null ? seen : level.getBlockState(target))) return false;
        if (level.getBlockEntity(target) instanceof RouteStation gate && !gate.exile$allowsRoute(p)) return false;
        var master = FormedParts.master(level, target);
        if (master.isPresent()) return MachineSettings.running(master.get());
        if (level.getBlockEntity(target) instanceof com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity building)
            return building.isFormed();
        return com.cybersicilian.exile_core.multiblock.MultiblockTable.INSTANCE.get(host).isEmpty();
    }

    static void use(ServerPlayer p, BlockPos pos, ItemStack held) {
        if (p.isSpectator() || !p.getAbilities().mayBuild) return;
        boolean preview = held.is(Items.BOOK);
        int act = p.isCreative() ? 10 : Acts.of(p);
        var candidates = new LinkedHashMap<Route,Integer>();
        for (var host : stations(p, pos)) for (var r : ProductionRoutes.at(host)) {
            if (r.act() > act || (!preview && !held.is(r.feed().item()))) continue;
            for (int i = 0; i < r.steps().size(); i++) if (r.matches(i, host)) {
                var old = candidates.put(r, i);
                if (!preview && old != null && old != i) {
                    hint(p, "Use separate cores for these two steps");
                    return;
                }
            }
        }
        if (preview) {
            if (RouteCharge.remaining(p) > 0) p.sendSystemMessage(Component.literal("Reserve · " + RouteCharge.location(p)));
            if (candidates.isEmpty()) { hint(p, "No available routes · check the Smart Observer, shutoff and act"); return; }
            for (var r : candidates.keySet()) {
                var line = new ArrayList<String>();
                for (int i = 0; i < r.steps().size(); i++) line.add(step(r,i));
                p.sendSystemMessage(Component.literal(bill(r) + "\n" + String.join(" → ", line)));
            }
            p.sendSystemMessage(Component.literal("Off hand · book. Main hand · first ingredient. Visit each core in order, then use the last again to pay both costs."));
            return;
        }
        if (candidates.size() != 1) {
            hint(p, candidates.isEmpty() ? "Use a book in your main hand to see routes" : "Separate the Smart Observer arms for this ingredient");
            return;
        }
        var route = candidates.keySet().iterator().next();
        advance(p, pos, route, candidates.get(route), held);
    }

    static CompoundTag saved(ServerPlayer p) {
        var data = p.getPersistentData();
        if (!data.contains(Player.PERSISTED_NBT_TAG)) data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }

    private static void advance(ServerPlayer p, BlockPos core, Route r, int index, ItemStack held) {
        var root = saved(p).getCompound(ROOT);
        var entry = root.getCompound(r.id());
        String dim = p.level().dimension().location().toString();
        // Require fresh commissioning after a datapack changes the bill or station order.
        String contract = r.revision().toString();
        long[] points = dim.equals(entry.getString("world")) && contract.equals(entry.getString("contract"))
                ? entry.getLongArray("cores") : new long[0];
        int n = r.steps().size();
        boolean run = index == n - 1 && points.length == n && points[index] == core.asLong();
        if (!run && index > points.length) {
            hint(p, r.name() + " → " + step(r, points.length));
            return;
        }
        if (!run) {
            for (int i = 0; i < index; i++) if (points[i] == core.asLong()) {
                hint(p, "Each station needs its own core");
                return;
            }
            points = Arrays.copyOf(points, index + 1);
            points[index] = core.asLong();
            entry.putString("world", dim);
            entry.putString("contract", contract);
            entry.putLongArray("cores", points);
            root.put(r.id(), entry);
            saved(p).put(ROOT, root);
            Cue.mark(p, core);
            if (index + 1 < n) hint(p, r.name() + " · " + (index + 1) + "/" + n + " → " + step(r,index+1));
            else p.sendSystemMessage(Component.literal(bill(r) + "\nUse again to run. The second ingredient can come from nearby storage."));
            return;
        }
        long now = p.serverLevel().getGameTime();
        long left = entry.getLong("ready") - now;
        if (left > 0) { hint(p, r.name() + " · " + ((left + 19) / 20) + "s"); return; }
        // Only credit a unique live alternative at each stop, never all options in the recipe.
        var used = new java.util.LinkedHashSet<ResourceLocation>();
        for (int i = 0; i < n; i++) {
            var at = BlockPos.of(points[i]);
            int stage = i;
            var live = stations(p, at).stream().filter(host -> r.matches(stage, host)).distinct().toList();
            if (live.size() == 1) used.add(live.getFirst());
            if (live.isEmpty()) {
                hint(p, "Check " + step(r,i) + " · " + at.toShortString());
                return;
            }
        }
        if (r.kind() == ProductionRoutes.Kind.CHARGE && RouteCharge.remaining(p) > 0) {
            RouteCharge.start(p, core, outlet(p, core, r), RouteCharge.remaining(p));
            hint(p, "Moved prepaid reserve · " + RouteCharge.location(p));
            return;
        }
        var extra = r.extra();
        var inventory = p.getInventory().items;
        try (var nearby = new NearbySupplies(p)) {
            var debits = new ArrayList<Debit>();
            var stores = p.isCreative() ? null : nearby;
            // The route loader requires distinct feed and extra items.
            if (!price(r.feed(), held, inventory, stores, debits) || !price(extra, null, inventory, stores, debits)) {
                hint(p, "Need unmodified stock · " + stack(r.feed()) + " + " + stack(extra));
                return;
            }
            if (!deliver(p, core, r, points)) {
                hint(p, r.kind() == ProductionRoutes.Kind.SERVICE
                        ? "Fit an unused speed or efficiency cap on a compatible core"
                        : "No eligible recipient · " + bill(r));
                return;
            }
            if (!p.isCreative()) {
                debits.forEach(Debit::take);
                p.getInventory().setChanged();
            }
            nearby.commit();
        }
        entry.putLong("ready", now + r.ticks());
        com.cybersicilian.exile_core.hints.ExileHints.fire(p, "exile_core:production_route", r.id());
        for (var host : used) com.cybersicilian.exile_core.progress.OperatorCredit.route(p, host);
        Cue.mark(p, core);
        hint(p, "✓ " + r.name() + " · " + (r.ticks() / 20.0) + "s");
    }

    record Debit(ItemStack stack, int units) {
        void take() { stack.shrink(units); }
    }

    /** Price the full order before delivery. Hold the first stack of feed and carry any overflow. */
    static List<Debit> payment(Stock cost, @Nullable ItemStack held, List<ItemStack> inventory) {
        var bill = new ArrayList<Debit>();
        return price(cost, held, inventory, null, bill) ? bill : List.of();
    }

    private static boolean price(Stock cost, @Nullable ItemStack held, List<ItemStack> inventory,
                                 @Nullable NearbySupplies nearby, List<Debit> bill) {
        int remaining = cost.count();
        if (held != null) {
            int first = Math.min(remaining, held.getMaxStackSize());
            if (!plain(held, cost) || held.getCount() < first) return false;
            bill.add(new Debit(held, first));
            remaining -= first;
        }
        for (var stack : inventory) {
            if (remaining == 0) break;
            if (stack == held || !plain(stack, cost)) continue;
            int used = Math.min(remaining, stack.getCount());
            bill.add(new Debit(stack, used));
            remaining -= used;
        }
        return remaining == 0 || nearby != null && nearby.reserve(stack -> plain(stack, cost), remaining);
    }

    static List<ItemStack> products(Stock product) {
        var result = new ArrayList<ItemStack>();
        int limit = product.item().getDefaultInstance().getMaxStackSize();
        for (int left = product.count(); left > 0; left -= limit)
            result.add(new ItemStack(product.item(), Math.min(left, limit)));
        return result;
    }

    private static boolean plain(ItemStack stack, Stock s) {
        return stack.is(s.item()) && ItemStack.isSameItemSameComponents(stack, s.item().getDefaultInstance());
    }

    private static ResourceLocation outlet(ServerPlayer p, BlockPos core, Route r) {
        return stations(p, core).stream().filter(r.steps().getLast()::contains).findFirst().orElseThrow();
    }

    private static boolean deliver(ServerPlayer p, BlockPos core, Route r, long[] points) {
        boolean changed = false;
        switch (r.kind()) {
            case PRODUCT -> {
                for (var made : products(r.product())) {
                    Cue.made(p.serverLevel(), core, made.copy(), p);
                    p.getInventory().add(made);
                    if (!made.isEmpty()) p.drop(made, false);
                }
                return true;
            }
            case AURA -> {
                var effect = BuiltInRegistries.MOB_EFFECT.getHolder(r.effect()).orElseThrow();
                for (var other : p.serverLevel().players()) {
                    if (!other.isAlive() || other.isSpectator() || !core.closerToCenterThan(other.position(), r.radius())
                            || (other != p && !p.isAlliedTo(other))) continue;
                    var old = other.getEffect(effect);
                    if (old == null || (old.getAmplifier() == 0 && !old.isInfiniteDuration()
                            && old.getDuration() < r.amount() * 20))
                        changed |= other.addEffect(new MobEffectInstance(effect, r.amount() * 20));
                }
            }
            case REPAIR -> {
                for (var gear : p.getArmorSlots()) if (gear.isDamaged() && gear.isRepairable()) {
                    gear.setDamageValue(Math.max(0, gear.getDamageValue() - r.amount()));
                    changed = true;
                }
            }
            case SERVICE -> { return ServiceBoost.apply(p, r, points); }
            case CHARGE -> { return RouteCharge.start(p, core, outlet(p, core, r), r.amount()); }
        }
        return changed;
    }
}
