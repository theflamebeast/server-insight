package dev.flamebeast.serverinsight.command;

import dev.flamebeast.serverinsight.text.ChatFormat;
import dev.flamebeast.serverinsight.text.Palette;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.level.GameType;

import java.util.Locale;

/** The client and the player: Java, FPS, name, gamemode, ping, position. */
final class PlayerSection {
	private PlayerSection() {
	}

	static void printClient(FabricClientCommandSource source, Minecraft mc) {
		Component value = Component.literal("Java ").withStyle(ChatFormatting.DARK_GRAY)
			.append(Component.literal(System.getProperty("java.version", "?")).withStyle(ChatFormatting.GRAY))
			.append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal("FPS ").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal(String.valueOf(mc.getFps())).withStyle(ChatFormatting.GRAY));
		source.sendFeedback(ChatFormat.kv("Client", value));
	}

	static void printPlayer(FabricClientCommandSource source, Minecraft mc, ClientPacketListener network) {
		LocalPlayer player = source.getPlayer();
		if (player == null) {
			return;
		}

		Component who = Component.literal(player.getName().getString())
			.setStyle(Style.EMPTY
				.withColor(Palette.AQUA)
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(player.getStringUUID()).withStyle(ChatFormatting.GRAY)))
			);
		source.sendFeedback(ChatFormat.kv("You", who));

		GameType mode = (mc.gameMode == null) ? null : mc.gameMode.getPlayerMode();
		Component gmText = Component.literal(mode == null ? "unknown" : mode.getName()).setStyle(Style.EMPTY.withColor(Palette.AQUA));

		PlayerInfo entry = (network == null) ? null : network.getPlayerInfo(player.getUUID());
		Component pingText = entry == null
			? Component.literal("N/A").withStyle(ChatFormatting.GRAY)
			: Component.literal(entry.getLatency() + " ms")
				.withStyle(entry.getLatency() <= 80 ? ChatFormatting.GREEN : entry.getLatency() <= 150 ? ChatFormatting.YELLOW : ChatFormatting.RED);

		Component combined = gmText.copy()
			.append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal("Ping ").withStyle(ChatFormatting.GRAY))
			.append(pingText);
		source.sendFeedback(ChatFormat.kv("Mode", combined));

		// Locale.ROOT: the copy is pasted into commands, which only parse a dot.
		String coordsCopy = String.format(Locale.ROOT, "%.1f %.1f %.1f", player.getX(), player.getY(), player.getZ());
		Component pos = Component.literal(String.format(Locale.ROOT, "%.1f, %.1f, %.1f", player.getX(), player.getY(), player.getZ()))
			.setStyle(Style.EMPTY
				.withColor(TextColor.fromLegacyFormat(ChatFormatting.GRAY))
				.withClickEvent(new ClickEvent.CopyToClipboard(coordsCopy))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to copy coordinates").withStyle(ChatFormatting.WHITE)))
			);
		source.sendFeedback(ChatFormat.kv("Pos", pos));
	}
}
