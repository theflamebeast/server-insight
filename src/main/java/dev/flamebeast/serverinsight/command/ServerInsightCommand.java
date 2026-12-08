package dev.flamebeast.serverinsight.command;

import com.mojang.brigadier.CommandDispatcher;
import dev.flamebeast.serverinsight.text.ChatFormat;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.net.URI;

/** /serverinsight: decides which sections apply and in what order. Each section prints itself. */
public final class ServerInsightCommand {
	private ServerInsightCommand() {
	}

	private static final String SUPPORT_URL = "https://paypal.me/theflamebeast";

	public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		dispatcher.register(ClientCommands.literal("serverinsight")
			.executes(ctx -> showSummary(ctx.getSource()))
		);
	}

	private static int showSummary(FabricClientCommandSource source) {
		Minecraft mc = source.getClient();
		ClientPacketListener network = mc.getConnection();

		source.sendFeedback(ChatFormat.header("Server Insight"));
		PlayerSection.printClient(source, mc);

		if (mc.isLocalServer()) {
			ServerSection.printSingleplayer(source, mc);
			PlayerSection.printPlayer(source, mc, null);
			WorldSection.printWorld(source, mc);
			WorldSection.printTps(source);
			PluginSection.printPlugins(source, mc, network == null ? null : network.serverBrand())
				.whenComplete((ignored, throwable) -> printSupport(source));
			return 1;
		}

		if (network == null) {
			source.sendFeedback(ChatFormat.prefix().append(Component.literal("Not connected.").withStyle(ChatFormatting.RED)));
			printSupport(source);
			return 0;
		}

		ServerSection.printMultiplayer(source, mc, network);
		PlayerSection.printPlayer(source, mc, network);
		WorldSection.printWorld(source, mc);
		WorldSection.printTps(source);
		PluginSection.printMods(source);
		PluginSection.printPlugins(source, mc, network.serverBrand())
			.whenComplete((ignored, throwable) -> printSupport(source));
		return 1;
	}

	private static void printSupport(FabricClientCommandSource source) {
		Component link = Component.literal(SUPPORT_URL)
			.setStyle(Style.EMPTY
				.withColor(TextColor.fromLegacyFormat(ChatFormatting.DARK_GRAY))
				.withUnderlined(true)
				.withClickEvent(new ClickEvent.OpenUrl(URI.create(SUPPORT_URL)))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Support me here!").withStyle(ChatFormatting.GRAY)))
			);

		source.sendFeedback(ChatFormat.prefix()
			.append(Component.literal("Support: ").withStyle(ChatFormatting.DARK_GRAY))
			.append(link)
		);
	}
}
