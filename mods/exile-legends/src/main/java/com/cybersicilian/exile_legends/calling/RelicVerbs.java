package com.cybersicilian.exile_legends.calling;

import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.cybersicilian.exile_legends.world.ChronicleData;
import com.cybersicilian.exile_legends.world.ChronicleTemplates;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What relics do: each carries one verb, never a stat. Three as proof:
 * <ul>
 *   <li>{@code lightbearer}: light where it is carried (an invisible light block follows the bearer's head).</li>
 *   <li>{@code waymark}: on use, points to the nearest place the Chronicle remembers.</li>
 *   <li>{@code remembrance}: on use, speaks the scene it depicts to everyone near.</li>
 * </ul>
 */
public final class RelicVerbs {
    private static final int LIGHT_LEVEL = 13;
    private static final int WAYMARK_RANGE = 4096;

    /** Where each bearer's light stands now. */
    private static final Map<UUID, Placed> LIGHTS = new HashMap<>();

    private record Placed(ResourceKey<Level> dimension, BlockPos pos) {
    }

    private RelicVerbs() {
    }

    static Relic relic(ItemStack stack) {
        return stack.isEmpty() ? null : stack.get(CallingInit.RELIC.get());
    }

    private static boolean bears(ServerPlayer p, String trait) {
        Relic a = relic(p.getMainHandItem()), b = relic(p.getOffhandItem());
        return (a != null && trait.equals(a.trait())) || (b != null && trait.equals(b.trait()));
    }

    // --- lightbearer ---

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        Placed old = LIGHTS.get(p.getUUID());
        if (!bears(p, "lightbearer") || p.isSpectator()) {
            if (old != null) clear(p.serverLevel().getServer().getLevel(old.dimension()), old, p.getUUID());
            return;
        }
        BlockPos at = BlockPos.containing(p.getEyePosition());
        if (old != null && old.pos().equals(at) && old.dimension().equals(p.level().dimension())) return;
        ServerLevel level = p.serverLevel();
        if (old != null) clear(level.getServer().getLevel(old.dimension()), old, p.getUUID());
        if (level.getBlockState(at).isAir()) {
            level.setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, LIGHT_LEVEL), 3);
            LIGHTS.put(p.getUUID(), new Placed(level.dimension(), at));
        }
    }

    private static void clear(ServerLevel level, Placed placed, UUID who) {
        LIGHTS.remove(who);
        if (level != null && level.getBlockState(placed.pos()).is(Blocks.LIGHT)) {
            level.setBlock(placed.pos(), Blocks.AIR.defaultBlockState(), 3);
        }
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            Placed old = LIGHTS.get(p.getUUID());
            if (old != null) clear(p.serverLevel().getServer().getLevel(old.dimension()), old, p.getUUID());
        }
    }

    // --- waymark and remembrance ---

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Relic r = relic(event.getItemStack());
        if (r == null) return;
        if (!"waymark".equals(r.trait()) && !"remembrance".equals(r.trait())) return;
        // Both sides: the client must not start the base item's own use (a spyglass zoom, a horn call).
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (p.getCooldowns().isOnCooldown(event.getItemStack().getItem())) return;
        p.getCooldowns().addCooldown(event.getItemStack().getItem(), 60);
        if ("waymark".equals(r.trait())) waymark(p);
        else remember(p, r);
    }

    private static void waymark(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        String dim = level.dimension().location().toString();
        List<Chronicle.Entry> near = ChronicleData.get(level.getServer()).chronicle
                .near(dim, p.getBlockX(), p.getBlockZ(), WAYMARK_RANGE, 16);
        Chronicle.Entry target = null;
        for (Chronicle.Entry e : near) {
            if (e.distanceSq(dim, p.getBlockX(), p.getBlockZ()) > 24 * 24 && (e.x() != 0 || e.z() != 0)) {
                target = e;
                break;
            }
        }
        if (target == null) {
            p.sendSystemMessage(Component.translatable("message.exile_legends.relic.waymark.none").withStyle(ChatFormatting.GRAY));
            return;
        }
        double dx = target.x() + 0.5 - p.getX(), dz = target.z() + 0.5 - p.getZ();
        double d = Math.hypot(dx, dz);
        for (int i = 1; i <= 12; i++) {
            double f = i * 0.75 / d;
            level.sendParticles(p, ParticleTypes.END_ROD, true, p.getX() + dx * f, p.getEyeY() - 0.2,
                    p.getZ() + dz * f, 1, 0, 0, 0, 0);
        }
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1F, 1.4F);
        p.sendSystemMessage(Component.translatable("message.exile_legends.relic.waymark",
                (int) Math.round(d), ChronicleTemplates.INSTANCE.render(target)).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static void remember(ServerPlayer p, Relic r) {
        String line = r.depicts().isEmpty() ? Component.translatable("message.exile_legends.relic.remembrance.blank").getString()
                : r.depicts();
        Component said = Component.translatable("message.exile_legends.relic.remembrance", r.name(), line)
                .withStyle(ChatFormatting.LIGHT_PURPLE);
        for (ServerPlayer o : p.serverLevel().players()) {
            if (o.distanceToSqr(p) <= 16 * 16) o.sendSystemMessage(said);
        }
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1F, 0.8F);
    }

    /** A relic made on a block item (a lantern) is never placed: placing would strip its component. */
    static void guardPlacement(PlayerInteractEvent.RightClickBlock event) {
        ItemStack held = event.getItemStack();
        if (held.getItem() instanceof BlockItem && relic(held) != null) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }
}
