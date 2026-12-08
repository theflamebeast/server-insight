package dev.flamebeast.serverinsight.command;

import dev.flamebeast.serverinsight.state.ServerInsightRuntime;
import dev.flamebeast.serverinsight.text.ChatFormat;
import dev.flamebeast.serverinsight.text.Palette;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.Locale;
import java.util.OptionalDouble;

/** The world the player is in, and how fast the server is ticking it. */
final class WorldSection {
	private WorldSection() {
	}

	static void printWorld(FabricClientCommandSource source, Minecraft mc) {
		var world = mc.level;
		if (world == null) {
			return;
		}

		source.sendFeedback(ChatFormat.kv("Dim", Component.literal(world.dimension().identifier().toString()).withStyle(ChatFormatting.GRAY)));

		LocalPlayer player = source.getPlayer();
		if (player != null) {
			String biomeId;
			try {
				biomeId = world.getBiome(player.blockPosition()).unwrapKey().map(key -> key.identifier().toString()).orElse("unknown");
			} catch (Throwable ignored) {
				biomeId = "unknown";
			}
			source.sendFeedback(ChatFormat.kv("Biome", Component.literal(biomeId).withStyle(biomeId.equals("unknown") ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY)));
		}

		long worldTime = world.getDefaultClockTime();
		long day = Math.max(0, worldTime / 24000L);
		long dayTick = Math.floorMod(worldTime, 24000L);
		Component time = Component.literal("Day " + day + "  (tick " + dayTick + ")").withStyle(ChatFormatting.YELLOW)
			.append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal(clock(dayTick)).withStyle(ChatFormatting.GRAY));
		source.sendFeedback(ChatFormat.kv("Time", time));

		String weather = world.isRaining() ? (world.isThundering() ? "Thunder" : "Rain") : "Clear";
		source.sendFeedback(ChatFormat.kv("Weather", Component.literal(weather).setStyle(Style.EMPTY.withColor(Palette.YELLOW))));
	}

	static void printTps(FabricClientCommandSource source) {
		OptionalDouble estimate = ServerInsightRuntime.INSTANCE.timing().estimatedTps();

		// No data is its own answer. Substituting a plausible 20.00 here — which this
		// used to do — is the one thing the mod must not do, since the whole point of
		// the reading is that the user can't otherwise tell.
		if (estimate.isEmpty()) {
			Component unknown = Component.literal("unknown").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(" (server sends no time updates)").withStyle(ChatFormatting.DARK_GRAY));
			source.sendFeedback(ChatFormat.kv("Perf", unknown));
			return;
		}

		double tps = estimate.getAsDouble();
		ChatFormatting color = tps >= 19.5 ? ChatFormatting.GREEN : tps >= 17.5 ? ChatFormatting.YELLOW : tps >= 14.0 ? ChatFormatting.GOLD : ChatFormatting.RED;

		// ms/t used to sit here as 1000/tps, which is just the TPS restated and reads
		// like a second, independent measurement. Real ms/t is how long the server
		// spends processing a tick, which a client cannot see.
		Component value = Component.literal(String.format(Locale.ROOT, "%.2f", tps)).withStyle(color)
			.append(Component.literal(" TPS").withStyle(ChatFormatting.GRAY))
			.append(Component.literal(" (est)").withStyle(ChatFormatting.DARK_GRAY));
		source.sendFeedback(ChatFormat.kv("Perf", value));
	}

	private static String clock(long dayTick) {
		long adjusted = Math.floorMod(dayTick + 6000L, 24000L);
		int hours = (int) (adjusted / 1000L);
		int minutes = (int) ((adjusted % 1000L) * 60L / 1000L);
		return String.format(Locale.ROOT, "%02d:%02d", hours, minutes);
	}
}
