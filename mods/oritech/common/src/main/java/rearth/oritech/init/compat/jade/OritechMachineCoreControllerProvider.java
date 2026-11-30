package rearth.oritech.init.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import rearth.oritech.Oritech;
import rearth.oritech.block.entity.MachineCoreEntity;
import rearth.oritech.util.PortRole;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public enum OritechMachineCoreControllerProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {

    INSTANCE;

    private static final ResourceLocation ID = Oritech.id("machine_core_controller");

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (accessor.getServerData().contains("controller")) {
            tooltip.add(Component.translatable(accessor.getServerData().getString("controller")).withStyle(ChatFormatting.WHITE).withStyle(ChatFormatting.ITALIC));
        }
        // pack change (#449): a port core names its one role
        if (accessor.getServerData().contains("port_role")) {
            tooltip.add(Component.translatable("tooltip.oritech.port_role." + accessor.getServerData().getString("port_role")).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (accessor.getBlockEntity() instanceof MachineCoreEntity coreEntity) {
            if (coreEntity.getPortRole() != PortRole.NONE) data.putString("port_role", coreEntity.getPortRole().id());
            var controllerEntity = coreEntity.getCachedController();
            if (controllerEntity != null) {
                var controller = accessor.getLevel().getBlockState(controllerEntity.getPosForMultiblock()).getBlock();
                data.putString("controller", controller.getDescriptionId());
            }
        }
    }

    @Override
    public ResourceLocation getUid() {
        return ID;
    }
        
}
