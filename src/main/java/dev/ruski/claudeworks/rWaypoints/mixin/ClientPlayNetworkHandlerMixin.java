/*
 * Copyright © 2025 moehreag <moehreag@gmail.com> & Contributors
 * Copyright © 2026 ruski
 *
 * This file is part of rWaypoints.
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 *
 * For more information, see the LICENSE file.
 */

package dev.ruski.claudeworks.rWaypoints.mixin;

import dev.ruski.claudeworks.rWaypoints.RWaypoints;
import dev.ruski.claudeworks.rWaypoints.apollo.Apollo;
import dev.ruski.claudeworks.rWaypoints.config.WaypointsConfig;
import dev.ruski.claudeworks.rWaypoints.util.ModFiles;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.BlocksUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChatMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.CustomPayloadS2CPacket;
import net.minecraft.network.packet.s2c.play.LoginS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Loads the waypoints of the joined server, connects to its Apollo API and lets the claims see chat and block changes. */
@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {
	/** the call that moves a packet to the main thread */
	@Unique
	private static final String ON_MAIN_THREAD = "Lnet/minecraft/network/PacketUtils;ensureOnSameThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/handler/PacketHandler;Lnet/minecraft/util/BlockableEventLoop;)V";
	/** chat message type of the text above the hotbar */
	@Unique
	private static final int ACTION_BAR = 2;

	@Inject(method = "handleLogin", at = @At("TAIL"))
	private void rwaypoints$onLogin(LoginS2CPacket packet, CallbackInfo ci) {
		RWaypoints.WAYPOINTS.storage().load(ModFiles.currentWorldDir());
		RWaypoints.CLAIMS.load();
		Apollo.reset();
		if (WaypointsConfig.apolloWaypoints) {
			Apollo.register((ClientPlayNetworkHandler) (Object) this);
		}
	}

	// the injections below run after the packet was moved to the main thread: exactly once, on the client thread

	@Inject(method = "handleChatMessage", at = @At(value = "INVOKE", target = ON_MAIN_THREAD, shift = At.Shift.AFTER))
	private void rwaypoints$onChat(ChatMessageS2CPacket packet, CallbackInfo ci) {
		if (packet.getType() != ACTION_BAR) RWaypoints.CLAIMS.onChat(packet.getMessage().getString());
	}

	@Inject(method = "handleBlockUpdate", at = @At(value = "INVOKE", target = ON_MAIN_THREAD, shift = At.Shift.AFTER))
	private void rwaypoints$onBlockUpdate(BlockUpdateS2CPacket packet, CallbackInfo ci) {
		RWaypoints.CLAIMS.onBlockChange(packet.getPos(), packet.getBlockState());
	}

	@Inject(method = "handleBlocksUpdate", at = @At(value = "INVOKE", target = ON_MAIN_THREAD, shift = At.Shift.AFTER))
	private void rwaypoints$onBlocksUpdate(BlocksUpdateS2CPacket packet, CallbackInfo ci) {
		for (var update : packet.getUpdates()) {
			RWaypoints.CLAIMS.onBlockChange(update.getBlockPos(), update.getBlockState());
		}
	}

	@Inject(method = "handleCustomPayload", at = @At(value = "INVOKE", target = ON_MAIN_THREAD, shift = At.Shift.AFTER), cancellable = true)
	private void rwaypoints$onCustomPayload(CustomPayloadS2CPacket packet, CallbackInfo ci) {
		String channel = packet.getChannel();
		if (!Apollo.isChannel(channel)) return;
		ci.cancel();
		if (!WaypointsConfig.apolloWaypoints) return;
		PacketByteBuf buf = packet.getData();
		try {
			byte[] data = new byte[buf.readableBytes()];
			buf.getBytes(buf.readerIndex(), data);
			Apollo.handle(channel, data);
		} finally {
			buf.release();
		}
	}
}
