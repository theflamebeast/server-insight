package dev.flamebeast.serverinsight.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPacketListener.class)
public interface ClientPacketListenerAccessor {
	@Accessor("serverChunkRadius")
	int serverinsight$viewDistance();

	@Accessor("serverSimulationDistance")
	int serverinsight$simulationDistance();

	@Accessor("serverEnforcesSecureChat")
	boolean serverinsight$enforcesSecureChat();
}
