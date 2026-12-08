package dev.flamebeast.serverinsight.command;

import dev.flamebeast.serverinsight.detect.ServerMods;
import dev.flamebeast.serverinsight.detect.ServerSoftware;
import dev.flamebeast.serverinsight.state.ServerInsightRuntime;
import dev.flamebeast.serverinsight.text.ChatFormat;
import dev.flamebeast.serverinsight.text.Palette;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Server-side mods and plugins, each labelled by how it was found. */
final class PluginSection {
	private PluginSection() {
	}

	private static final Set<String> POPULAR_PLUGINS = Set.of(
		"essentials", "essentialsx", "cmi", "tab", "luckperms", "vault",
		"worldedit", "worldguard", "viaversion", "viabackwards", "viarewind",
		"placeholderapi", "coreprotect", "protocolib", "lpc", "excellentcrates",
		"citizens", "dynmap", "multiverse-core", "multiverse", "skript", "gcore",
		"discordsrv", "decentholograms", "advancedban", "plugmanx", "itemedit",
		"pheonixcrateslite", "pheonixcrates", "setspawn", "serverlistplus", "minimotd", "skbee"
	);

	/**
	 * Server-side mods, read from the channels the server declared it can receive.
	 * Only printed when something is there — on a plain Bukkit or vanilla server the
	 * line would always be empty and just add noise.
	 */
	static void printMods(FabricClientCommandSource source) {
		Set<String> mods = ServerMods.detected();
		if (mods.isEmpty()) {
			return;
		}

		MutableComponent summary = ChatFormat.kv("Mods", Component.literal(String.valueOf(mods.size()))
			.withStyle(ChatFormatting.YELLOW)
			.append(Component.literal(" declared").withStyle(ChatFormatting.GRAY)));
		summary.append(copyButton(String.join(", ", mods), "Copy mod list"));
		source.sendFeedback(summary);

		Component hover = Component.literal("Click to copy").withStyle(ChatFormatting.WHITE)
			.append(Component.literal("\nFrom declared network channels — mods without networking are invisible")
				.withStyle(ChatFormatting.DARK_GRAY));
		List<Component> names = new ArrayList<>();
		for (String mod : mods) {
			names.add(Component.literal(mod).setStyle(Style.EMPTY
				.withColor(Palette.YELLOW)
				.withClickEvent(new ClickEvent.CopyToClipboard(mod))
				.withHoverEvent(new HoverEvent.ShowText(hover))));
		}
		source.sendFeedback(list(names));
	}

	/** Completes once the tab-completion scan has finished and its result is printed. */
	static CompletableFuture<Void> printPlugins(FabricClientCommandSource source, Minecraft mc, String brand) {
		if (mc.getConnection() == null) {
			source.sendFeedback(ChatFormat.kv("Plugins", Component.literal("N/A (not connected)").withStyle(ChatFormatting.DARK_GRAY)));
			return CompletableFuture.completedFuture(null);
		}

		ServerSoftware.Family family = ServerSoftware.parse(brand).family();
		printPluginsLine(source, false, family);

		CompletableFuture<List<String>> scanFuture = ServerInsightRuntime.INSTANCE.plugins().requestCompletionScan();
		CompletableFuture<Void> done = new CompletableFuture<>();
		if (!scanFuture.isDone()) {
			source.sendFeedback(ChatFormat.prefix().append(Component.literal("Scanning extra plugin hints (tab completion)...")
				.setStyle(Style.EMPTY.withColor(Palette.ORANGE))));
		}

		scanFuture.whenComplete((ignored, throwable) -> mc.execute(() -> {
			if (throwable != null) {
				source.sendFeedback(ChatFormat.prefix().append(Component.literal("Plugin scan failed: ").withStyle(ChatFormatting.RED))
					.append(Component.literal(throwable.getMessage() == null ? throwable.getClass().getSimpleName() : throwable.getMessage()).withStyle(ChatFormatting.DARK_RED)));
			}
			printPluginsLine(source, true, family);
			done.complete(null);
		}));

		return done;
	}

	private static void printPluginsLine(FabricClientCommandSource source, boolean includeList, ServerSoftware.Family family) {
		var scanner = ServerInsightRuntime.INSTANCE.plugins();
		Set<String> plugins = scanner.combinedPlugins();

		// The per-source breakdown is the user's only handle on how much to trust the
		// total, so guesses get their own counter rather than being folded in silently.
		Component summary = plugins.isEmpty()
			? Component.literal("None detected").withStyle(ChatFormatting.YELLOW)
				.append(Component.literal(" (" + emptyPluginsReason(family) + ")").withStyle(ChatFormatting.DARK_GRAY))
			: Component.literal(String.valueOf(plugins.size())).withStyle(ChatFormatting.YELLOW)
				.append(Component.literal(" detected").withStyle(ChatFormatting.GRAY))
				.append(Component.literal("  cmd:" + scanner.commandTreeCount()
					+ " tab:" + scanner.completionCount()
					+ " guess:" + scanner.guessCount()).withStyle(ChatFormatting.DARK_GRAY));

		MutableComponent summaryLine = ChatFormat.kv("Plugins", summary);
		if (!plugins.isEmpty()) {
			summaryLine.append(copyButton(String.join(", ", plugins), "Copy plugin list"));
		}
		source.sendFeedback(summaryLine);

		if (!includeList || plugins.isEmpty()) {
			return;
		}

		Set<String> guesses = scanner.guessedPlugins();
		List<Component> names = new ArrayList<>();
		for (String name : plugins) {
			names.add(formatPluginName(name, guesses.contains(name)));
		}
		source.sendFeedback(list(names));
	}

	/**
	 * "None detected" means something different depending on what the server runs. On
	 * vanilla or a modded server it is the correct and complete answer; only on a
	 * Bukkit-family server does it actually suggest the server is withholding.
	 */
	private static String emptyPluginsReason(ServerSoftware.Family family) {
		return switch (family) {
			case VANILLA -> "vanilla server has no plugin system";
			case MODDED -> "modded server, mods are listed above";
			default -> "server may hide this";
		};
	}

	private static Component formatPluginName(String name, boolean guessed) {
		String lower = name.toLowerCase(Locale.ROOT);
		boolean security = lower.contains("anticheat")
			|| lower.contains("anti-cheat")
			|| lower.equals("ac")
			|| lower.endsWith("-ac")
			|| lower.contains("grim")
			|| lower.contains("vulcan")
			|| lower.contains("spartan")
			|| lower.contains("matrix")
			|| lower.contains("totemguard")
			|| lower.contains("themis");

		boolean popular = POPULAR_PLUGINS.contains(lower);

		// Guesses are greyed out rather than coloured by category — the point of the
		// colour is confidence, and an inferred plugin has none to convey.
		TextColor color = guessed
			? TextColor.fromLegacyFormat(ChatFormatting.GRAY)
			: security ? Palette.ORANGE : popular ? Palette.GREEN : Palette.YELLOW;

		MutableComponent hover = Component.literal("Click to copy").withStyle(ChatFormatting.WHITE);
		if (guessed) {
			hover.append(Component.literal("\nGUESS — inferred from a command name, not confirmed").withStyle(ChatFormatting.GRAY));
		} else if (security) {
			hover.append(Component.literal("\nLikely security/anti-cheat").setStyle(Style.EMPTY.withColor(Palette.ORANGE)));
		} else if (popular) {
			hover.append(Component.literal("\nPopular plugin").setStyle(Style.EMPTY.withColor(Palette.GREEN)));
		} else {
			hover.append(Component.literal("\nDetected via commands/tab").withStyle(ChatFormatting.DARK_GRAY));
		}

		MutableComponent label = Component.literal(name);
		if (guessed) {
			label.append(Component.literal("?").withStyle(ChatFormatting.DARK_GRAY));
		}

		return label.setStyle(Style.EMPTY
			.withColor(color)
			.withClickEvent(new ClickEvent.CopyToClipboard(name))
			.withHoverEvent(new HoverEvent.ShowText(hover))
		);
	}

	private static Component copyButton(String payload, String hover) {
		return Component.literal("  [copy]").setStyle(Style.EMPTY
			.withColor(Palette.AQUA)
			.withClickEvent(new ClickEvent.CopyToClipboard(payload))
			.withHoverEvent(new HoverEvent.ShowText(Component.literal(hover).withStyle(ChatFormatting.WHITE))));
	}

	/** One prefixed line of comma-separated names. */
	private static Component list(List<Component> names) {
		MutableComponent line = ChatFormat.prefix().append(Component.literal("• ").withStyle(ChatFormatting.DARK_GRAY));
		for (int i = 0; i < names.size(); i++) {
			if (i > 0) {
				line.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY));
			}
			line.append(names.get(i));
		}
		return line;
	}
}
