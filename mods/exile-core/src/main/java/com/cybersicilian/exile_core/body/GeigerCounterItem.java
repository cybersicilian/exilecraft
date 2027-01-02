package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile.rules.body.Radiation;
import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.progress.Progress;
import com.cybersicilian.exile_core.progress.WorkEvidence;
import com.cybersicilian.exile_core.body.ExposureTable.Source;
import com.cybersicilian.exile_core.body.ExposureTable.Trigger;
import com.cybersicilian.exile_core.contamination.GrazeDose;
import com.cybersicilian.exile_core.contamination.LandContamination;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Geiger counter (#1033): held in either hand, it clicks at the rate the dose where you stand gives
 * ({@link RadiationDose}, {@link Radiation#clicksPerSecond}), so a reactor's fuel ports chatter in the open and fall
 * quiet behind walls, quieter still behind lead or concrete. It hears the dose before worn shielding: what lead lining
 * keeps off you, the counter still counts. Contaminated land and scraped soil click too (#2524).
 *
 * <p>Its dial (#2769): each reading also goes on the held stack as {@link #READING}, rounded to units of land
 * contamination, and the client's {@code exile_core:reading} item property swings the needle past the marks at 1, 10
 * and 100 (the lines in exile-rules {@code world/Contamination}). Put away, the needle falls back to rest. Pointed at
 * an animal close by, the needle adds its body load read as land (#2817): a cow off a 10-unit field reads 10.
 */
public final class GeigerCounterItem extends Item implements OffhandUse.Tool {
    @Override
    public String offhandNote() { return "exile_core.ledger.offhand.geiger"; }

    /** Ticks between readings: the dose scan walks block entities, so it reads twice a second and clicks every tick. */
    private static final int READ_TICKS = 10;
    /** Each holder's last reading, in clicks a second. */
    private static final Map<ServerPlayer, Double> RATE = new WeakHashMap<>();

    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);
    /** The dial's reading in units of land contamination (#2769): synced for the needle, never saved (absent at rest). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> READING =
            COMPONENTS.registerComponentType("geiger_reading", b -> b.networkSynchronized(ByteBufCodecs.VAR_INT));
    /** The item property the dial's model overrides read: {@link #dial}. */
    public static final ResourceLocation READING_PROPERTY = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "reading");
    /** The dial's top figure: past it the needle is pinned anyway. */
    public static final int MAX_UNITS = 999;
    /** One unit's dose a second when the data has no land row: nuclear.json's (0.0001 a band, a band a unit). */
    private static final double DEFAULT_UNIT_DOSE = 0.0001;

    public GeigerCounterItem(Properties properties) {
        super(properties);
    }

    /** How fast a counter held by {@code player} clicks, from every radiating source in {@code sources}. */
    public static double clicksPerSecond(ServerPlayer player, List<Source> sources) {
        double dose = 0;
        for (Source s : sources) dose += RadiationDose.at(player, s);
        return Radiation.clicksPerSecond(dose);
    }

    /**
     * The full reading where {@code player} stands: every radiating source, and the land's contamination with the soil
     * they carry (#2524, {@link AreaExposure#contaminationDose}), so fallout ground clicks as a fuel port does.
     */
    public static double clicksPerSecond(ServerPlayer player) {
        return Radiation.clicksPerSecond(dose(player));
    }

    /**
     * The dose a second the counter hears where {@code player} stands: radiating sources, the land (#2524), and the
     * animal it is pointed at ({@link #animalDose}, #2817).
     */
    public static double dose(ServerPlayer player) {
        double dose = AreaExposure.contaminationDose(player) + animalDose(player);
        for (Source s : ExposureTable.INSTANCE.sources(Trigger.RADIATING)) dose += RadiationDose.at(player, s);
        return dose;
    }

    private static double survey(ServerPlayer player) {
        if (!Progress.knows(player, "exile_frontier:ender_dragon/geiger")
                || Progress.knows(player, "exile_frontier:ender_dragon/shielded")) return dose(player);
        double[] exposed = {0};
        double measured = 0;
        for (Source source : ExposureTable.INSTANCE.sources(Trigger.RADIATING))
            measured += RadiationDose.measure(player, source, exposed);
        // Compare like for like. Soil and animals belong on the dial but cannot be shielded by walls.
        if (Radiation.shielded(exposed[0], measured))
            WorkEvidence.nearby(player.level(), player.blockPosition(), "shielded");
        return measured + AreaExposure.contaminationDose(player) + animalDose(player);
    }

    /**
     * Held toward an animal within {@link Contamination#PROBE_REACH}, the counter hears its body load ({@link GrazeDose})
     * as the land it grazed would read ({@link Contamination#bodyUnits}), on top of the ground (#2817).
     */
    public static double animalDose(ServerPlayer player) {
        Mob a = pointedAnimal(player);
        if (a == null) return 0;
        return Contamination.bodyUnits(GrazeDose.of(a, LandContamination.now(player.serverLevel()))) * unitDose();
    }

    /**
     * The livestock ({@link GrazeDose#bodied}, mod livestock too, #2822) {@code player} looks at within
     * {@link Contamination#PROBE_REACH}, not through a block; null for none.
     */
    static Mob pointedAnimal(ServerPlayer player) {
        double reach = Contamination.PROBE_REACH;
        Vec3 eye = player.getEyePosition();
        HitResult block = player.pick(reach, 1.0F, false);
        Vec3 end = block.getType() == HitResult.Type.MISS ? eye.add(player.getViewVector(1.0F).scale(reach)) : block.getLocation();
        AABB box = player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, box,
                e -> GrazeDose.bodied(e) && e.isAlive(), eye.distanceToSqr(end));
        return hit != null && hit.getEntity() instanceof Mob a ? a : null;
    }

    /**
     * {@code dose} in units of land contamination, rounded, to {@link #MAX_UNITS}: what the dial shows (#2769). A unit is
     * the dose one unit of a chunk's level gives, by the data's land row ({@code min_contamination} source), so a
     * reactor's fuel port reads on the same scale as fallout ground.
     */
    public static int units(double dose) {
        double unit = unitDose();
        return dose <= 0 || unit <= 0 ? 0 : (int) Math.min(MAX_UNITS, Math.round(dose / unit));
    }

    private static double unitDose() {
        for (Source s : ExposureTable.INSTANCE.sources(Trigger.AREA)) {
            if (s.where() != null && s.where().minContamination() > 0) return s.amount() / s.where().minContamination();
        }
        return DEFAULT_UNIT_DOSE;
    }

    /** The reading on {@code stack}'s dial, in units of land contamination (0 at rest). */
    public static int dial(ItemStack stack) {
        return stack.getOrDefault(READING.get(), 0);
    }

    private static void setDial(ItemStack stack, int units) {
        if (units <= 0) {
            if (stack.has(READING.get())) stack.remove(READING.get());
        } else if (dial(stack) != units) {
            stack.set(READING.get(), units);
        }
    }

    /** The holder's last reading (0 when it has read nothing). */
    public static double reading(ServerPlayer player) {
        return RATE.getOrDefault(player, 0.0);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof ServerPlayer player)) return;
        if (player.getMainHandItem() != stack && player.getOffhandItem() != stack) {
            setDial(stack, 0);  // put away, the needle falls back to rest
            return;
        }
        if (player.tickCount % READ_TICKS == 0) {
            double dose = survey(player);
            RATE.put(player, Radiation.clicksPerSecond(dose));
            setDial(stack, units(dose));
        }
        double perTick = reading(player) / 20;
        if (perTick > 0 && level.random.nextDouble() < perTick) {
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.NOTE_BLOCK_HAT.value(),
                    SoundSource.PLAYERS, 0.35F, 1.8F + level.random.nextFloat() * 0.4F);
        }
    }

    /** The needle moving is not a new item in the hand: no re-equip bob when the reading changes (#2769). */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.exile_core.geiger_counter.desc").withStyle(ChatFormatting.GRAY));
    }
}
