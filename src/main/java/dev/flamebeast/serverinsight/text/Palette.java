package dev.flamebeast.serverinsight.text;

import net.minecraft.network.chat.TextColor;

/** The colours no vanilla ChatFormatting constant matches. Use ChatFormatting where one does. */
public final class Palette {
	private Palette() {
	}

	public static final TextColor YELLOW = TextColor.fromRgb(0xFFFF00);
	public static final TextColor AQUA = TextColor.fromRgb(0x00FFFF);
	public static final TextColor ORANGE = TextColor.fromRgb(0xFF6C00);
	public static final TextColor GREEN = TextColor.fromRgb(0x00FF00);
}
