package dev.flamebeast.serverinsight.command;

import dev.flamebeast.serverinsight.detect.LocationInfo;
import dev.flamebeast.serverinsight.detect.ServerSoftware;
import dev.flamebeast.serverinsight.mixin.ClientPacketListenerAccessor;
import dev.flamebeast.serverinsight.state.GeoLocator;
import dev.flamebeast.serverinsight.state.LoginAuth;
import dev.flamebeast.serverinsight.state.ServerInsightRuntime;
import dev.flamebeast.serverinsight.text.ChatFormat;
import dev.flamebeast.serverinsight.text.LocationTooltip;
import dev.flamebeast.serverinsight.text.Palette;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.status.ServerStatus;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.Difficulty;

import java.net.InetAddress;
import java.util.Objects;

/** What the server is: address, software, location, players, settings, security. */
final class ServerSection {
	private ServerSection() {
	}

	static void printSingleplayer(FabricClientCommandSource source, Minecraft mc) {
		IntegratedServer server = mc.getSingleplayerServer();
		source.sendFeedback(ChatFormat.kv("Type", Component.literal("Singleplayer").setStyle(Style.EMPTY.withColor(Palette.AQUA))));
		if (server != null) {
			source.sendFeedback(ChatFormat.kv("Version", Component.literal(server.getServerVersion()).withStyle(ChatFormatting.YELLOW)));
		}
		source.sendFeedback(ChatFormat.kv("Difficulty", difficultyText(mc)));
		source.sendFeedback(ChatFormat.kv("Permissions", permissionText(source)));
	}

	static void printMultiplayer(FabricClientCommandSource source, Minecraft mc, ClientPacketListener network) {
		ServerData serverInfo = mc.getCurrentServer();
		String host;

		if (serverInfo != null) {
			ServerAddress parsed = ServerAddress.parseString(serverInfo.ip);
			host = parsed.getHost();
			source.sendFeedback(ChatFormat.kv("Address", clickableAddress(serverInfo.ip, host, parsed.getPort())));
			Component motd = Objects.requireNonNullElse(serverInfo.motd, Component.literal("N/A").withStyle(ChatFormatting.DARK_GRAY));
			source.sendFeedback(ChatFormat.kv("MOTD", motd.copy().withStyle(ChatFormatting.GRAY)));
			source.sendFeedback(ChatFormat.kv("Version", serverInfo.version.copy().withStyle(ChatFormatting.YELLOW)));
			source.sendFeedback(ChatFormat.kv("Protocol", Component.literal(String.valueOf(serverInfo.protocol)).withStyle(ChatFormatting.YELLOW)));
		} else {
			ServerAddress parsed = ServerAddress.parseString(network.getConnection().getRemoteAddress().toString());
			host = parsed.getHost();
			source.sendFeedback(ChatFormat.kv("Address", clickableAddress(host + ":" + parsed.getPort(), host, parsed.getPort())));
		}

		printLocation(source, host);
		printSoftware(source, network.serverBrand());
		printPlayers(source, network, serverInfo);
		printChunks(source, network);
		printSecurity(source, network);
		source.sendFeedback(ChatFormat.kv("Difficulty", difficultyText(mc)));
		source.sendFeedback(ChatFormat.kv("Permissions", permissionText(source)));
	}

	/**
	 * Where the address points. Uses the same cache the server list fills, so by the
	 * time anyone is in-game this is almost always already resolved; if it isn't, the
	 * lookup starts and the line is simply skipped this run rather than blocking.
	 */
	private static void printLocation(FabricClientCommandSource source, String host) {
		LocationInfo location = GeoLocator.lookup(host);
		if (location == null) {
			return;
		}

		MutableComponent value = Component.literal(location.describePlace())
			.setStyle(Style.EMPTY
				.withColor(Palette.AQUA)
				.withHoverEvent(new HoverEvent.ShowText(LocationTooltip.joined(location, GeoLocator.localLocation())))
			);

		if (location.isp() != null) {
			value.append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY))
				.append(Component.literal(location.isp()).withStyle(ChatFormatting.GRAY));
		}

		source.sendFeedback(ChatFormat.kv("Location", value));
	}

	private static void printSoftware(FabricClientCommandSource source, String brand) {
		ServerSoftware software = ServerSoftware.parse(brand);

		MutableComponent value = Component.literal(software.displayName())
			.setStyle(Style.EMPTY
				.withColor(Palette.YELLOW)
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Raw brand: " + (brand == null ? "unknown" : brand))
					.withStyle(ChatFormatting.GRAY)))
			);

		if (software.family().hint() != null) {
			value.append(Component.literal("  (" + software.family().hint() + ")").withStyle(ChatFormatting.DARK_GRAY));
		}

		if (software.proxy() != null && software.family() != ServerSoftware.Family.PROXY) {
			value.append(Component.literal("  via ").withStyle(ChatFormatting.DARK_GRAY))
				.append(Component.literal(software.proxy()).withStyle(ChatFormatting.GRAY));
		}

		source.sendFeedback(ChatFormat.kv("Software", value));
	}

	/**
	 * The tab list against what the server list's ping claimed. Neither is the truth on
	 * its own: the tab list can hide players, and the ping is whatever the server chose
	 * to answer, from whenever the list was last refreshed. A ping higher than the tab
	 * list is worth showing, but it proves nothing, so the hint lists every reason.
	 */
	private static void printPlayers(FabricClientCommandSource source, ClientPacketListener network, ServerData serverInfo) {
		int inTab = safeOnlineCount(network);
		if (inTab < 0) {
			return;
		}

		MutableComponent value = Component.literal(String.valueOf(inTab)).withStyle(ChatFormatting.YELLOW)
			.append(Component.literal(" in tab").withStyle(ChatFormatting.GRAY));

		ServerStatus.Players ping = serverInfo == null ? null : serverInfo.players;
		if (ping != null) {
			value.append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY))
				.append(Component.literal("server list showed ").withStyle(ChatFormatting.GRAY))
				.append(Component.literal(ping.online() + "/" + ping.max()).withStyle(ChatFormatting.YELLOW));

			if (ping.online() > inTab) {
				value.append(Component.literal("  (an old ping, a network-wide total, hidden players, or a padded count)")
					.withStyle(ChatFormatting.DARK_GRAY));
			}
		}

		source.sendFeedback(ChatFormat.kv("Players", value));
	}

	/** The server's own view and simulation distance, as it told the client. */
	private static void printChunks(FabricClientCommandSource source, ClientPacketListener network) {
		ClientPacketListenerAccessor settings = (ClientPacketListenerAccessor) network;
		Component value = Component.literal("view ").withStyle(ChatFormatting.GRAY)
			.append(Component.literal(String.valueOf(settings.serverinsight$viewDistance())).withStyle(ChatFormatting.YELLOW))
			.append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal("simulation ").withStyle(ChatFormatting.GRAY))
			.append(Component.literal(String.valueOf(settings.serverinsight$simulationDistance())).withStyle(ChatFormatting.YELLOW));
		source.sendFeedback(ChatFormat.kv("Chunks", value));
	}

	/**
	 * Behind a proxy, the login is the proxy's, so this describes the proxy's setting.
	 * That is still the one that decides who can join.
	 */
	private static void printSecurity(FabricClientCommandSource source, ClientPacketListener network) {
		MutableComponent value = switch (ServerInsightRuntime.INSTANCE.loginAuth().mode()) {
			case ONLINE -> Component.literal("online mode").withStyle(ChatFormatting.GREEN)
				.append(Component.literal(" (accounts verified by Mojang)").withStyle(ChatFormatting.DARK_GRAY));
			case OFFLINE -> Component.literal("offline mode").withStyle(ChatFormatting.GOLD)
				.append(Component.literal(" (accounts not verified by Mojang)").withStyle(ChatFormatting.DARK_GRAY));
			case ENCRYPTED_UNVERIFIED -> Component.literal("encrypted, accounts not verified").withStyle(ChatFormatting.GOLD);
			case UNKNOWN -> Component.literal("login not seen").withStyle(ChatFormatting.DARK_GRAY);
		};

		boolean signed = ((ClientPacketListenerAccessor) network).serverinsight$enforcesSecureChat();
		value.append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal(signed ? "chat signing enforced" : "chat signing not enforced")
				.withStyle(signed ? ChatFormatting.GREEN : ChatFormatting.GRAY));

		source.sendFeedback(ChatFormat.kv("Security", value));
	}

	private static MutableComponent clickableAddress(String shown, String host, int port) {
		MutableComponent base = Component.literal(shown)
			.setStyle(Style.EMPTY
				.withColor(TextColor.fromLegacyFormat(ChatFormatting.GRAY))
				.withClickEvent(new ClickEvent.CopyToClipboard(shown))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to copy").withStyle(ChatFormatting.WHITE)))
			);

		// Whatever the join-time lookup produced; null while it is still in flight, and
		// never awaited here — that would put DNS back on the client thread. Only worth
		// showing when it adds something: not an IP the user already typed, not loopback.
		String resolved = ServerInsightRuntime.INSTANCE.address().resolvedFor(host);
		if (resolved == null || resolved.equalsIgnoreCase(host) || isLoopback(resolved)) {
			return base;
		}

		String resolvedWithPort = (resolved.contains(":") ? "[" + resolved + "]" : resolved) + ":" + port;
		return base.append(Component.literal("  (").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal(resolvedWithPort)
				.setStyle(Style.EMPTY
					.withColor(TextColor.fromLegacyFormat(ChatFormatting.GRAY))
					.withClickEvent(new ClickEvent.CopyToClipboard(resolvedWithPort))
					.withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to copy resolved IP").withStyle(ChatFormatting.WHITE)))
				))
			.append(Component.literal(")").withStyle(ChatFormatting.DARK_GRAY));
	}

	/** Parses the literal only — the resolver hands back an IP string, so no DNS happens here. */
	private static boolean isLoopback(String ip) {
		try {
			InetAddress address = InetAddress.ofLiteral(ip);
			return address.isLoopbackAddress() || address.isAnyLocalAddress();
		} catch (IllegalArgumentException notAnAddress) {
			return false;
		}
	}

	private static Component difficultyText(Minecraft mc) {
		var world = mc.level;
		if (world == null) {
			return Component.literal("unknown").withStyle(ChatFormatting.DARK_GRAY);
		}
		Difficulty difficulty = world.getDifficulty();
		int numeric = switch (difficulty) {
			case PEACEFUL -> 0;
			case EASY -> 1;
			case NORMAL -> 2;
			case HARD -> 3;
		};
		return difficulty.getDisplayName().copy().withStyle(ChatFormatting.YELLOW)
			.append(Component.literal(" (" + numeric + ")").withStyle(ChatFormatting.DARK_GRAY));
	}

	private static int safeOnlineCount(ClientPacketListener network) {
		try {
			return network.getOnlinePlayers().size();
		} catch (Throwable ignored) {
			return -1;
		}
	}

	private static Component permissionText(FabricClientCommandSource source) {
		PermissionSet permissions = source.permissions();
		int level;
		String label;
		if (permissions.hasPermission(Permissions.COMMANDS_OWNER)) {
			level = 4;
			label = "Owner/OP";
		} else if (permissions.hasPermission(Permissions.COMMANDS_ADMIN)) {
			level = 3;
			label = "Admin";
		} else if (permissions.hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
			level = 2;
			label = "Game Master";
		} else if (permissions.hasPermission(Permissions.COMMANDS_MODERATOR)) {
			level = 1;
			label = "Moderator";
		} else {
			level = 0;
			label = "Player";
		}
		return Component.literal(level + " (" + label + ")").withStyle(ChatFormatting.YELLOW);
	}
}
