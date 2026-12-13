package animatedmaps;

import java.util.Locale;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Text is translated on the server: players use vanilla clients, which do not have this mod's language files.
 * The language comes from the config: en (default), ru, or auto (each player's own client language).
 */
public enum Lang {
	EN, RU;

	/** Language for texts shown to this player (or to the console when null). */
	public static Lang of(@Nullable Player player) {
		return switch (Config.language) {
			case "ru" -> RU;
			case "auto" -> player instanceof ServerPlayer sp
				&& sp.clientInformation().language().toLowerCase(Locale.ROOT).startsWith("ru") ? RU : EN;
			default -> EN;
		};
	}

	private boolean ru() {
		return this == RU;
	}

	public String itemName() {
		return ru() ? "Анимированная карта" : "Animated Map";
	}

	public String framesLore(int frames) {
		return ru() ? "Кадров: " + frames : "Frames: " + frames;
	}

	public String speedLore(int ticks, boolean isDefault) {
		if (isDefault) {
			return ru() ? "Скорость: по умолчанию (" + ticks + " тик. на кадр)"
				: "Speed: default (" + ticks + " ticks per frame)";
		}
		return ru() ? "Скорость: " + ticks + " тик. на кадр" : "Speed: " + ticks + " ticks per frame";
	}

	public String holdAnimatedMap() {
		return ru() ? "Возьмите анимированную карту в основную руку." : "Hold an animated map in your main hand.";
	}

	public String holdSingleMap() {
		return ru() ? "Держите одну анимированную карту, а не стопку." : "Hold a single animated map, not a stack.";
	}

	public String info(int frames, int ticks, String fps, String ids) {
		return ru() ? "Кадров: " + frames + ", " + ticks + " тик. на кадр (" + fps + " кадр/с), карты: " + ids
			: "Frames: " + frames + ", " + ticks + " ticks per frame (" + fps + " fps), maps: " + ids;
	}

	public String speedSet(int ticks, boolean isDefault) {
		String base = ru() ? "Скорость: " + ticks + " тик. на кадр" : "Speed: " + ticks + " ticks per frame";
		return isDefault ? base + (ru() ? " (по умолчанию)" : " (default)") : base;
	}

	public String popped(int mapId, int left) {
		return ru() ? "Кадр #" + mapId + " снят, осталось кадров: " + left
			: "Removed frame #" + mapId + ", frames left: " + left;
	}
}
