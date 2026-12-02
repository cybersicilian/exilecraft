package net.saksolm.monsterexpansion.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Every upstream packet is a payload whose type is looked up from its class in {@link ModNetwork}. */
public interface ModPacket extends CustomPacketPayload {
   @Override
   default Type<? extends CustomPacketPayload> type() {
      return ModNetwork.typeOf(this.getClass());
   }
}
