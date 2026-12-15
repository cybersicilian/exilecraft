package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.keep.KeepsState;
import com.cybersicilian.exile_frontier.boss.Tempering;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The heart plinth's gear frame (docs/bosses/05-mossback-engine.md § Summon and arena). Its sockets take
 * {@link #COGS} cogwheels, a shaft and a bronze ingot ({@code #c:ingots/bronze}, Act 3's alloy), each fitted by using it
 * on the plinth; a missing one shows through Exile Core's {@code Cue.want} ghosts. Fitted, a hand crank worked on it
 * (held use, the frame turning under it) for {@link #CRANK} ticks wakes the Engine: the gear line in the floor lights
 * from the plinth to the mound {@link #MOUND} blocks along {@code FACING}, the mound clears, and the Engine heaves out
 * of it ({@link MossbackEngineEntity#fromShrine}), its 100-tick wake its own. The frame keeps its parts, so a repeat
 * summon needs only the crank.
 * <p>Once the Seal is broken, a world that has beaten the Engine wakes it <b>Starborn</b> here (#3380,
 * {@link Tempering#returns}): the lit gear line carries starlight while the crank turns, and the Engine that heaves out
 * is the returned form ({@link MossbackEngineEntity#temper}).
 * <p>With no Engine awake and nobody near, it heaps the mound again ({@link MossbackMound}): a fresh shrine's, one
 * slain, one put back to sleep by a reset.
 */
@KeepsState.Exempt("Shrine work in a structure, unbreakable in survival; its parts stay in the frame.")
public class MossbackPlinthBlockEntity extends BlockEntity {
    static final int COGS = 2, CRANK = 60, MOUND = 12;
    /** A crank use counts toward the turn only if it follows the last within this many ticks (held use repeats at 4). */
    private static final int CRANK_GAP = 8;
    /** How far it looks for an Engine awake, and how near a player stops the mound heaping. */
    private static final double AWAKE = 40.0, WATCHED = 30.0;
    private static final int CHECK = 100;

    private int cogs;
    private boolean shaft, bronze;
    private int crank;
    private long lastCrank = Long.MIN_VALUE / 2;

    public MossbackPlinthBlockEntity(BlockPos pos, BlockState state) {
        super(MossbackRegistry.MOSSBACK_PLINTH_ENTITY.get(), pos, state);
    }

    Direction facing() {
        return getBlockState().getValue(MossbackPlinthBlock.FACING);
    }

    /** The mound's floor block: where the Engine sleeps and wakes. */
    BlockPos home() {
        return worldPosition.relative(facing(), MOUND);
    }

    boolean fitted() {
        return cogs >= COGS && shaft && bronze;
    }

    /** A used item: a part fitted, a crank turned, or the wants shown. True when it took the use. */
    boolean use(ServerLevel level, ServerPlayer player, ItemStack stack) {
        if (stack.is(MossbackRegistry.CRANKS)) {
            if (!fitted()) {
                showWants(player);
            } else if (awake(level) == null) {
                turn(level, level.getGameTime());
            }
            return true;
        }
        if (stack.is(MossbackRegistry.COGWHEELS) && cogs < COGS) {
            cogs++;
        } else if (stack.is(MossbackRegistry.SHAFTS) && !shaft) {
            shaft = true;
        } else if (stack.is(MossbackRegistry.BRONZE) && !bronze) {
            bronze = true;
        } else {
            if (!fitted()) showWants(player);
            return false;
        }
        stack.consume(1, player);
        MossbackRig.sound(level, Vec3.atCenterOf(worldPosition), "socket", 1.0F, 0.8F + 0.1F * parts());
        setChanged();
        return true;
    }

    /** Whether {@code stack} is a part or a crank (the client's guess at a use). */
    static boolean takes(ItemStack stack) {
        return stack.is(MossbackRegistry.CRANKS) || stack.is(MossbackRegistry.COGWHEELS) || stack.is(MossbackRegistry.SHAFTS)
                || stack.is(MossbackRegistry.BRONZE);
    }

    private int parts() {
        return cogs + (shaft ? 1 : 0) + (bronze ? 1 : 0);
    }

    /** Ghosts of what the frame still wants over it; once fitted, the crank's. */
    void showWants(ServerPlayer player) {
        List<ItemStack> want = new ArrayList<>();
        for (int i = cogs; i < COGS; i++) want.add(first(MossbackRegistry.COGWHEELS));
        if (!shaft) want.add(first(MossbackRegistry.SHAFTS));
        if (!bronze) want.add(first(MossbackRegistry.BRONZE));
        if (want.isEmpty()) want.add(first(MossbackRegistry.CRANKS));
        Cue.want(player, want, worldPosition);
    }

    private static ItemStack first(TagKey<Item> tag) {
        return BuiltInRegistries.ITEM.getTag(tag).flatMap(set -> set.stream().findFirst())
                .map(item -> new ItemStack(item.value())).orElse(ItemStack.EMPTY);
    }

    /** One crank use at {@code now}: the frame turns while the uses keep coming, and the gear line lights toward the mound. */
    void turn(ServerLevel level, long now) {
        long gap = now - lastCrank;
        crank = gap <= CRANK_GAP ? crank + (int) gap : 1;
        lastCrank = now;
        Vec3 from = Vec3.atBottomCenterOf(worldPosition), to = Vec3.atBottomCenterOf(home());
        double lit = Math.min(1.0, crank / (double) CRANK);
        boolean starborn = returnsStarborn(level); // the line carries starlight: what wakes is the returned form
        for (double t = 0.0; t <= lit; t += 0.08) {
            Vec3 at = from.add(to.subtract(from).scale(t));
            level.sendParticles(MossbackRig.fx(MossbackRig.P_SPARK), at.x, at.y + 0.05, at.z, 1, 0.1, 0.0, 0.1, 0.0);
            if (starborn) level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.3, at.z, 1, 0.1, 0.1, 0.1, 0.0);
        }
        MossbackRig.sound(level, Vec3.atCenterOf(worldPosition), "crank", 0.8F, 0.7F + 0.6F * (float) lit);
        if (crank >= CRANK) wake(level);
    }

    /** The Engine heaves itself out of its mound; the plinth is its arena's centre. */
    @Nullable MossbackEngineEntity wake(ServerLevel level) {
        crank = 0;
        MossbackEngineEntity engine = FrontierRegistries.MOSSBACK_ENGINE.get().create(level);
        if (engine == null) return null;
        BlockPos home = home();
        MossbackMound.clear(level, home, facing());
        Vec3 at = Vec3.atBottomCenterOf(home);
        engine.moveTo(at.x, at.y, at.z, facing().getOpposite().toYRot(), 0.0F);
        engine.face(Vec3.atBottomCenterOf(worldPosition));
        engine.fromShrine(worldPosition);
        if (returnsStarborn(level)) engine.temper();
        level.addFreshEntity(engine);
        setChanged();
        return engine;
    }

    /** Whether the Engine this plinth wakes now is the Starborn form: the Seal broken, and the Engine beaten once. */
    boolean returnsStarborn(ServerLevel level) {
        return Tempering.returns(level, MossbackEngineEntity.FLAG);
    }

    /** The Engine awake at this shrine, if any. */
    @Nullable MossbackEngineEntity awake(ServerLevel level) {
        List<MossbackEngineEntity> near = level.getEntitiesOfClass(MossbackEngineEntity.class,
                new AABB(worldPosition).inflate(AWAKE), MossbackEngineEntity::isAlive);
        return near.isEmpty() ? null : near.get(0);
    }

    /** Every {@link #CHECK} ticks: with no Engine awake and nobody near, the mound is heaped again. */
    void serverTick(ServerLevel level) {
        if ((level.getGameTime() + worldPosition.asLong()) % CHECK != 0) return;
        BlockPos home = home();
        if (MossbackMound.stands(level, home) || awake(level) != null) return;
        Vec3 c = Vec3.atCenterOf(worldPosition);
        boolean watched = level.getNearestPlayer(c.x, c.y, c.z, WATCHED,
                p -> p instanceof Player player && !player.isSpectator()) != null;
        if (!watched) MossbackMound.build(level, home, facing());
    }

    /** GameTests: every part fitted, as by hand. */
    void fitAll() {
        cogs = COGS;
        shaft = true;
        bronze = true;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Cogs", cogs);
        tag.putBoolean("Shaft", shaft);
        tag.putBoolean("Bronze", bronze);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cogs = tag.getInt("Cogs");
        shaft = tag.getBoolean("Shaft");
        bronze = tag.getBoolean("Bronze");
    }
}
