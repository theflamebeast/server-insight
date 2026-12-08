package dev.flamebeast.serverinsight.mixin;

import dev.flamebeast.serverinsight.state.ServerInsightRuntime;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.commands.SuggestionBox;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Since 26.4 the command tree is a common packet, handled here rather than on
// ClientPacketListener. TAIL for the same reason as handleSetTime: the method opens
// with ensureRunningOnSameThread, so only the client-thread pass reaches the end.
@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ClientCommonPacketListenerMixin {
	@Shadow
	protected SuggestionBox commandSuggestions;

	@Inject(method = "handleCommands", at = @At("TAIL"))
	private void serverinsight_onCommandTree(ClientboundCommandsPacket packet, CallbackInfo ci) {
		ServerInsightRuntime.INSTANCE.onCommandTree(((CommandBoxAccessor) commandSuggestions).serverinsight$dispatcher());
	}
}
