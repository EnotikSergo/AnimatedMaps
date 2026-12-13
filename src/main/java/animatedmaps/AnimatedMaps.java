package animatedmaps;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import animatedmaps.mixin.ItemFrameAccessor;

public class AnimatedMaps implements ModInitializer {
	public static final String MOD_ID = "animatedmaps";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** Key inside minecraft:custom_data. Plain vanilla data, so vanilla clients are fine. */
	private static final String KEY = "animated_maps";
	private static final String FRAMES = "frames";
	private static final String SPEED = "speed";
	/** How often (ticks) every frame's picture is offered to nearby players. */
	private static final int SEND_INTERVAL = 20;

	@Override
	public void onInitialize() {
		Config.load(FabricLoader.getInstance().getConfigDir().resolve("animated-maps.properties"));
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> registerCommands(dispatcher));
		LOGGER.info("Animated Maps loaded: {} ticks per frame, up to {} frames", Config.ticksPerFrame, Config.maxFrames);
	}

	// ---------------------------------------------------------------- data

	/** Frame map ids of an animated map, or null if the stack is not one. */
	public static int @Nullable [] getFrames(ItemStack stack) {
		if (!stack.has(DataComponents.MAP_ID)) {
			return null;
		}
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return null;
		}
		int[] frames = data.copyTag().getCompoundOrEmpty(KEY).getIntArray(FRAMES).orElse(null);
		return frames != null && frames.length >= 2 ? frames : null;
	}

	public static boolean isAnimated(ItemStack stack) {
		return getFrames(stack) != null;
	}

	/** Frames of any filled map: its animation, or just its own id. */
	public static int @Nullable [] framesOrSelf(ItemStack stack) {
		int[] frames = getFrames(stack);
		if (frames != null) {
			return frames;
		}
		MapId id = stack.get(DataComponents.MAP_ID);
		return id == null ? null : new int[] {id.id()};
	}

	/** Per-map speed in ticks, 0 if the map uses the server default. */
	public static int getOwnSpeed(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? 0 : data.copyTag().getCompoundOrEmpty(KEY).getIntOr(SPEED, 0);
	}

	public static int getSpeed(ItemStack stack) {
		int own = getOwnSpeed(stack);
		return own > 0 ? own : Config.ticksPerFrame;
	}

	/**
	 * Writes the frame list (and speed, 0 = default) onto the stack. With fewer than two frames the stack
	 * becomes an ordinary map again.
	 */
	public static void setFrames(ItemStack stack, int[] frames, int speed, Lang lang) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(KEY));
		if (stack.get(DataComponents.CUSTOM_DATA) != null && stack.get(DataComponents.CUSTOM_DATA).isEmpty()) {
			stack.remove(DataComponents.CUSTOM_DATA);
		}
		stack.remove(DataComponents.ITEM_NAME);
		stack.remove(DataComponents.LORE);
		if (frames.length == 0) {
			return;
		}
		stack.set(DataComponents.MAP_ID, new MapId(frames[0]));
		if (frames.length < 2) {
			return;
		}
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
			CompoundTag own = new CompoundTag();
			own.putIntArray(FRAMES, frames);
			if (speed > 0) {
				own.putInt(SPEED, speed);
			}
			tag.put(KEY, own);
		});
		stack.set(DataComponents.ITEM_NAME, Component.literal(lang.itemName()));
		List<Component> lore = new ArrayList<>();
		lore.add(grey(lang.framesLore(frames.length)));
		lore.add(grey(speed > 0 ? lang.speedLore(speed, false) : lang.speedLore(Config.ticksPerFrame, true)));
		stack.set(DataComponents.LORE, new ItemLore(lore));
	}

	private static Component grey(String text) {
		return Component.literal(text).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY));
	}

	/**
	 * Result of putting {@code first} and {@code second} into the cartography table, or null when they do
	 * not combine. Frames of {@code second} are appended after those of {@code first}.
	 */
	public static @Nullable ItemStack combine(ItemStack first, ItemStack second, Lang lang) {
		int[] a = framesOrSelf(first);
		int[] b = framesOrSelf(second);
		if (a == null || b == null || a.length + b.length > Config.maxFrames) {
			return null;
		}
		int[] all = Arrays.copyOf(a, a.length + b.length);
		System.arraycopy(b, 0, all, a.length, b.length);
		ItemStack result = first.copyWithCount(1);
		setFrames(result, all, getOwnSpeed(first), lang);
		return result;
	}

	// ----------------------------------------------------------- animation

	/** Called every server tick for every item frame. */
	public static void tickFrame(ItemFrame frame, ServerLevel level) {
		ItemStack stack = frame.getItem();
		int[] frames = getFrames(stack);
		if (frames == null) {
			return;
		}
		long time = level.getGameTime();
		int index = (int) Math.floorMod(time / getSpeed(stack), (long) frames.length);
		MapId target = new MapId(frames[index]);
		if (!target.equals(stack.get(DataComponents.MAP_ID))) {
			ItemStack shown = stack.copy();
			shown.set(DataComponents.MAP_ID, target);
			// Set the synced data directly: setItem() would play the "item added" sound every frame.
			frame.getEntityData().set(ItemFrameAccessor.animatedmaps$dataItem(), shown);
		}
		// Offer every frame's picture to nearby players, spread over ticks per entity.
		if ((time + frame.getId()) % SEND_INTERVAL == 0) {
			sendPictures(frame, level, frames);
		}
	}

	private static void sendPictures(ItemFrame frame, ServerLevel level, int[] frames) {
		double max = (double) Config.sendDistance * Config.sendDistance;
		List<ServerPlayer> near = new ArrayList<>();
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(frame) <= max) {
				near.add(player);
			}
		}
		if (near.isEmpty()) {
			return;
		}
		for (int raw : frames) {
			MapId id = new MapId(raw);
			MapItemSavedData data = MapItem.getSavedData(id, level);
			if (data == null) {
				continue;
			}
			for (ServerPlayer player : near) {
				data.getHoldingPlayer(player);
				// Sends the full picture once per player, then only changes.
				Packet<?> packet = data.getUpdatePacket(id, player);
				if (packet != null) {
					player.connection.send(packet);
				}
			}
		}
	}

	// ------------------------------------------------------------ commands

	private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("animatedmap")
			.then(Commands.literal("info").executes(AnimatedMaps::info))
			.then(Commands.literal("speed")
				.then(Commands.literal("default").executes(ctx -> speed(ctx, 0)))
				.then(Commands.argument("ticks", IntegerArgumentType.integer(1, 1200))
					.executes(ctx -> speed(ctx, IntegerArgumentType.getInteger(ctx, "ticks")))))
			.then(Commands.literal("pop").executes(AnimatedMaps::pop)));
	}

	private static Lang lang(CommandContext<CommandSourceStack> ctx) {
		return Lang.of(ctx.getSource().getPlayer());
	}

	private static @Nullable ItemStack heldAnimated(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ItemStack stack = ctx.getSource().getPlayerOrException().getItemInHand(InteractionHand.MAIN_HAND);
		if (!isAnimated(stack)) {
			ctx.getSource().sendFailure(Component.literal(lang(ctx).holdAnimatedMap()));
			return null;
		}
		return stack;
	}

	private static int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ItemStack stack = heldAnimated(ctx);
		if (stack == null) {
			return 0;
		}
		int[] frames = getFrames(stack);
		int speed = getSpeed(stack);
		Lang lang = lang(ctx);
		ctx.getSource().sendSuccess(() -> Component.literal(lang.info(frames.length, speed,
			String.format(Locale.ROOT, "%.1f", 20.0 / speed), Arrays.toString(frames))), false);
		return frames.length;
	}

	private static int speed(CommandContext<CommandSourceStack> ctx, int ticks) throws CommandSyntaxException {
		ItemStack stack = heldAnimated(ctx);
		if (stack == null) {
			return 0;
		}
		Lang lang = lang(ctx);
		setFrames(stack, getFrames(stack), ticks, lang);
		int shown = getSpeed(stack);
		ctx.getSource().sendSuccess(() -> Component.literal(lang.speedSet(shown, ticks == 0)), false);
		return shown;
	}

	/** Takes the last frame off the held animated map and gives it back as an ordinary map. */
	private static int pop(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ItemStack stack = heldAnimated(ctx);
		if (stack == null) {
			return 0;
		}
		if (stack.getCount() != 1) {
			ctx.getSource().sendFailure(Component.literal(lang(ctx).holdSingleMap()));
			return 0;
		}
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		int[] frames = getFrames(stack);
		int last = frames[frames.length - 1];
		setFrames(stack, Arrays.copyOf(frames, frames.length - 1), getOwnSpeed(stack), lang(ctx));
		ItemStack back = new ItemStack(Items.FILLED_MAP);
		back.set(DataComponents.MAP_ID, new MapId(last));
		player.getInventory().placeItemBackInInventory(back, Prediction.SERVER_ONLY);
		Lang lang = lang(ctx);
		ctx.getSource().sendSuccess(() -> Component.literal(lang.popped(last, frames.length - 1)), false);
		return 1;
	}
}
