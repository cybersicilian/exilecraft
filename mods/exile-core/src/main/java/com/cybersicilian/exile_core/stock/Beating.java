package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Stock;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.joml.Vector3f;

/**
 * The metal stock ladder's hand rung for plates (docs/progression/processing-ladders.md, metal stock; #2337): a cold
 * ingot laid on a hard flat face and struck flat with a hammer, a stroke a use, until it is a plate
 * ({@link MetalStock#pressed}). The anvil that calls in (the stone anvil, {@code dressing/SpallingStoneBlock}) keeps
 * its own verbs; this holds the ingot in a {@link Worktop} slot of its own and counts the blows there. The hammer wears
 * by one a plate, and the work trains Smithing. Cold work: a hot ingot on a metal anvil is the forge's (Exile Tinkers).
 */
public final class Beating {
    /** The worktop slot the ingot lies in. */
    public static final String SLOT = "stock";
    /** Calories a beaten plate costs a player: hammer work, as a spalled ore. */
    static final double CALORIES = 3;
    static final double XP = 1.5;
    /** Ticks between blows at the hammer's own pace ({@link Swing}), as the spalling stone's. */
    static final int TEMPO = 15;
    /** How far an ingot spreads before it is a plate. */
    private static final float SPREAD = 0.6f;
    private static final Vector3f ON_FACE = new Vector3f(0, -0.36f, 0);

    private Beating() {}

    /** Whether {@code held} beats into a plate. */
    public static boolean takes(ServerLevel level, ItemStack held) {
        return MetalStock.beats(level, held);
    }

    /** Lays one ingot from {@code held} on the face; false when anything lies there already or it doesn't beat. */
    public static boolean lay(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
        if (!Worktop.items(level, pos).isEmpty() || !takes(level, held)) return false;
        ItemStack one = held.copyWithCount(1);
        if (who.spends()) held.shrink(1);
        Worktop.place(level, pos, SLOT, one, ON_FACE, Worktop.flat(), 0.5f);
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
        return true;
    }

    /** One blow of {@code hammer}; false when no ingot lies on the face. */
    public static boolean strike(ServerLevel level, BlockPos pos, ItemStack hammer, Worker who) {
        ItemStack ingot = Worktop.get(level, pos, SLOT);
        if (ingot.isEmpty()) return false;
        int done = Math.min(Stock.BEATING.strokes(), Worktop.work(level, pos, SLOT,
                Swing.stroke(who, pos, TEMPO, Skill.SMITHING, WorkBeat.STRIKE, "smithy")));
        Worktop.beaten(level, pos, SLOT, (float) Stock.BEATING.progress(done), SPREAD);
        ItemStack plate = MetalStock.at(MetalStock.pressed(level, ingot), Stock.BEATING);
        level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.35f, 1.2f + 0.4f * done / Stock.BEATING.strokes());
        level.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5, 4, 0.12, 0.04, 0.12, 0.1);
        if (done < Stock.BEATING.strokes()) {
            who.cue(p -> Cue.glance(p, pos, Cue.Gauge.PROGRESS, Stock.BEATING.progress(done), plate));
            return true;
        }
        Optional<ServerPlayer> player = who.asPlayer();
        if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES)) {
            Cue.spent(player.get());
            return true;   // the last blow waits for a meal
        }
        Worktop.take(level, pos, SLOT);
        who.use(hammer);
        ItemStack out = plate.isEmpty() ? ingot : plate;   // the press recipe went with a reload: the ingot comes back
        Cue.made(level, pos, List.of(out));
        Cue.done(level, pos);
        if (player.isPresent()) {
            Block.popResource(level, pos.above(), out);
            ExileXp.award(player.get(), Skill.SMITHING, XP);
        } else {
            who.receive(out);
        }
        return true;
    }

    /** Takes the ingot back off into {@code taker}'s hand, blows and all; empty when there is none. */
    public static ItemStack take(ServerLevel level, BlockPos pos, Entity taker) {
        return Worktop.take(level, pos, SLOT, taker);
    }

    /** With an ingot on the face, the blows dial and the plate it gives; null when there is none. */
    public static @Nullable Tell tell(ServerLevel level, BlockPos pos) {
        ItemStack ingot = Worktop.get(level, pos, SLOT);
        if (ingot.isEmpty()) return null;
        int done = Worktop.worked(level, pos, SLOT);
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, Stock.BEATING.progress(done),
                MetalStock.at(MetalStock.pressed(level, ingot), Stock.BEATING)));
    }
}
