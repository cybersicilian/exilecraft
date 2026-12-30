package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.crime.ContrabandRules;
import com.cybersicilian.exile_commons.law.contraband.Contraband;
import com.cybersicilian.exile_commons.law.contraband.DeadDrops;
import com.cybersicilian.exile_commons.law.contraband.Smuggling;
import com.cybersicilian.exile_commons.law.fence.FenceSale;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** A physical counter. Its contents are private storage, never an offer to sell. */
public final class CoveMarket {
    private static final String OWNER="exile_cove_owner", SITE="exile_cove_site";
    private static final Map<ServerPlayer,Quote> quotes=new WeakHashMap<>();
    private record Quote(UUID owner,UUID site,BlockPos pos,ItemStack goods,long price,long until) {
        boolean matches(ServerPlayer p,UUID id,BlockPos at,ItemStack stack,long value,long now) {
            return now<until && price==value && Characters.is(p,owner) && site.equals(id) && pos.equals(at)
                    && ItemStack.matches(goods,stack);
        }
    }
    private CoveMarket() {}

    static boolean qualifies(int walls,boolean roof,boolean below,boolean sea) {
        return roof && walls>=2 && (below || sea);
    }

    static boolean room(ServerPlayer p,BlockPos pos) {
        var level=p.serverLevel();
        if (!level.hasChunkAt(pos) || level.canSeeSky(pos.above())) return false;
        boolean roof=false,earth=false,sea=false;
        int walls=0;
        for (int y=2;y<=6;y++) {
            var at=pos.above(y);
            if (!level.getBlockState(at).blocksMotion()) continue;
            roof=true;
            earth=level.getBlockState(at.above()).blocksMotion();
            break;
        }
        if (!roof) return false;
        for (var dir:Direction.Plane.HORIZONTAL) {
            boolean wall=false;
            for (int n=1;n<=6;n++) {
                var at=pos.relative(dir,n);
                if (!level.hasChunkAt(at)) break;
                if (level.getBlockState(at).blocksMotion() && level.getBlockState(at.above()).blocksMotion()) {
                    wall=true;
                    break;
                }
                if (Math.abs(at.getY()-level.getSeaLevel())<=4) {
                    for (int dy=-2;dy<=1;dy++) {
                        var water=at.above(dy);
                        if (level.getFluidState(water).is(FluidTags.WATER)
                                && level.getBiome(water).is(net.minecraft.tags.BiomeTags.IS_OCEAN)) sea=true;
                    }
                }
            }
            if (wall) walls++;
        }
        boolean cellar=earth || Houses.homeBed(p,level.dimension()).filter(b -> b.getY()>pos.getY()
                && Houses.inHome(p,pos)).isPresent();
        return qualifies(walls,roof,cellar,sea);
    }

    public static boolean place(ServerPlayer p,BlockPos pos) {
        if (!ExileSkills.has(p,DeadDrops.COVE) || !p.level().getBlockState(pos).is(Tags.Blocks.BARRELS_WOODEN) || !room(p,pos)) return false;
        var counter=p.serverLevel().getBlockEntity(pos);
        if (counter==null) return false;
        var tag=counter.getPersistentData();
        tag.putUUID(OWNER,Characters.id(p));
        tag.putUUID(SITE,UUID.randomUUID());
        counter.setChanged();
        p.displayClientMessage(Component.literal("Smuggler’s Cove · Crouch and use banned goods for a quote"),true);
        return true;
    }

    public static void use(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isShiftKeyDown() || p.isSpectator() || p.isCreative() || !p.isAlive()) return;
        var pos=e.getPos();
        var level=p.serverLevel();
        var goods=p.getMainHandItem();
        if (!level.getBlockState(pos).is(Tags.Blocks.BARRELS_WOODEN) || Contraband.grade(goods).isEmpty()) return;
        var counter=level.getBlockEntity(pos);
        if (counter==null) return;
        var tag=counter.getPersistentData();
        if (!tag.hasUUID(OWNER) || !tag.hasUUID(SITE)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getHand()!=InteractionHand.MAIN_HAND || e.getFace()==null) return;
        var last=quotes.get(p);
        long now=level.getGameTime();
        if (last!=null && now<last.until-196) return;
        quotes.remove(p);
        if (!CountingHouse.local() || !Characters.is(p,tag.getUUID(OWNER)) || !ExileSkills.has(p,DeadDrops.COVE)
                || !p.mayBuild() || !level.mayInteract(p,pos) || !p.mayUseItemAt(pos,e.getFace(),goods)
                || Locks.keepsOut(level,pos,p) || !room(p,pos)) return;
        long price=ContrabandRules.fencePays(FenceSale.honest(p,goods),false);
        if (price<=0 || price>Long.MAX_VALUE-Purse.balance(p)) return;
        var id=tag.getUUID(SITE);
        if (last==null || !last.matches(p,id,pos,goods,price,now)) {
            quotes.put(p,new Quote(Characters.id(p),id,pos.immutable(),goods.copy(),price,now+200));
            p.displayClientMessage(Component.literal("Sell "+goods.getCount()+" × ").append(goods.getHoverName())
                    .append(" for "+price+" garnets? Crouch and use again."),true);
            return;
        }
        goods.setCount(0);
        Purse.add(p,price);
        Smuggling.sold(p,price);
        p.displayClientMessage(Component.literal("Smuggler’s Cove · +"+price+" garnets"),true);
    }
}
