package dev.utilit.mixin;

import dev.utilit.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pickups: the server tells the client which item entity a player took and how many. */
@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {
	@Inject(method = "handleTakeItemEntity", at = @At("HEAD"))
	private void utilit$pickup(ClientboundTakeItemEntityPacket packet, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		// the handler first runs on the network thread only to hand itself to the game thread
		if (!Modules.PICKUPS.enabled() || !mc.isSameThread() || mc.player == null || mc.level == null
			|| packet.playerId() != mc.player.getId()) {
			return;
		}
		Entity from = mc.level.getEntity(packet.itemId());
		if (from instanceof ItemEntity item) {
			Modules.PICKUPS.picked(item.getItem(), packet.amount());
		}
	}
}
