package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.defense.TurretBlockEntity;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** No extra inventory. Resolve the current counter or room on every request. A post can
 * receive only supplies its native magazine accepts and can never eject those supplies. */
record SitePort(ServerLevel level,SiteFrames.Binding site,long generation,FormedPartBlockEntity part,
                Direction side,Role role,long revision,FrameRates rates,BlockEntity target)
        implements LivePorts.Access<IItemHandler> {
    static IItemHandler items(FormedPartBlockEntity part,Direction side) {
        if (!(part.getLevel() instanceof ServerLevel level) || side==null || !part.fitted()) return null;
        var rack=part.rack();
        var role=rack.role(side);
        if (role!=Role.INPUT && role!=Role.OUTPUT) return null;
        var site=SiteFrames.resolve(level,part.getBlockPos(),side,role);
        if (site==null || !site.origin().equals(part.masterPos())) return null;
        var target=site.owner() instanceof TurretBlockEntity ? level.getBlockEntity(site.origin().below()) : site.owner();
        if (target==null || target instanceof FormedPartBlockEntity) return null;
        var port=new SitePort(level,site,site.revision(),part,side,role,rack.revision(side),rack.rates(side),target);
        return new LivePorts.Items(port,()->role==Role.INPUT,()->role==Role.OUTPUT,port.rates());
    }

    @Override public <R> R use(R denied,Function<IItemHandler,R> action) {
        if (part.isRemoved() || target.isRemoved() || site.revision()!=generation || !part.fitted()
                || !MachineFrame.staged(part.getBlockState()) || !site.origin().equals(part.masterPos())
                || part.rack().revision(side)!=revision || part.rack().rates(side)!=rates
                || SiteFrames.resolve(level,part.getBlockPos(),side,role)!=site
                || level.getBlockEntity(part.getBlockPos())!=part || level.getBlockEntity(target.getBlockPos())!=target)
            return denied;
        if (site.owner() instanceof TurretBlockEntity post) {
            if (!post.supplyOpen()) return denied;
            var supply=level.getCapability(Capabilities.ItemHandler.BLOCK,target.getBlockPos(),Direction.UP);
            if (supply==null) return denied;
            var filter=new LivePorts.Limits() {
                public boolean permits(ItemStack offered) { return post.acceptsSupply(offered); }
            };
            return action.apply(new LivePorts.Items(new LivePorts.Bound<>(supply,post::supplyOpen),()->true,()->false,filter));
        }
        var store=((SiteFrames.Owner)site.owner()).siteInventory();
        return store==null ? denied : action.apply(store);
    }
}
