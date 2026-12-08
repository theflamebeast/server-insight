package dev.flamebeast.serverinsight.mixin;

import dev.flamebeast.serverinsight.state.ServerInsightRuntime;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.network.protocol.login.ClientboundKeyPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// HEAD is safe on handleKey, unlike the play-phase handlers: login packets are not
// deferred to the client thread, so the method runs exactly once.
@Mixin(ClientHandshakePacketListenerImpl.class)
public abstract class ClientHandshakePacketListenerMixin {
	@Inject(method = "<init>", at = @At("RETURN"))
	private void serverinsight_onLoginStart(CallbackInfo ci) {
		ServerInsightRuntime.INSTANCE.loginAuth().beginLogin();
	}

	@Inject(method = "handleKey", at = @At("HEAD"))
	private void serverinsight_onEncryptionRequest(ClientboundKeyPacket packet, CallbackInfo ci) {
		ServerInsightRuntime.INSTANCE.loginAuth().onEncryptionRequest(packet.shouldAuthenticate());
	}
}
