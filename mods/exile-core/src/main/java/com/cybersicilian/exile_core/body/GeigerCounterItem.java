package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Radiation;
import com.cybersicilian.exile_core.body.ExposureTable.Source;
import com.cybersicilian.exile_core.body.ExposureTable.Trigger;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The Geiger counter (#1033): held in either hand, it clicks at the rate the dose where you stand gives
 * ({@link RadiationDose}, {@link Radiation#clicksPerSecond}), so a reactor's fuel ports chatter in the open and fall
 * quiet behind walls, quieter still behind lead or concrete. It hears the dose before worn shielding: what lead lining
 * keeps off you, the counter still counts. Contaminated land and scraped soil click too (#2524).
 */
public final class GeigerCounterItem extends Item {
    /** Ticks between readings: the dose scan walks block entities, so it reads twice a second and clicks every tick. */
    private static final int READ_TICKS = 10;
    /** Each holder's last reading, in clicks a second. */
    private static final Map<ServerPlayer, Double> RATE = new WeakHashMap<>();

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
        double dose = AreaExposure.contaminationDose(player);
        for (Source s : ExposureTable.INSTANCE.sources(Trigger.RADIATING)) dose += RadiationDose.at(player, s);
        return Radiation.clicksPerSecond(dose);
    }

    /** The holder's last reading (0 when it has read nothing). */
    public static double reading(ServerPlayer player) {
        return RATE.getOrDefault(player, 0.0);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof ServerPlayer player)) return;
        if (player.getMainHandItem() != stack && player.getOffhandItem() != stack) return;
        if (player.tickCount % READ_TICKS == 0) {
            RATE.put(player, clicksPerSecond(player));
        }
        double perTick = reading(player) / 20;
        if (perTick > 0 && level.random.nextDouble() < perTick) {
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.NOTE_BLOCK_HAT.value(),
                    SoundSource.PLAYERS, 0.35F, 1.8F + level.random.nextFloat() * 0.4F);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.exile_core.geiger_counter.desc").withStyle(ChatFormatting.GRAY));
    }
}
