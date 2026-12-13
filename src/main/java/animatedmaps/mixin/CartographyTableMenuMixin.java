package animatedmaps.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import animatedmaps.AnimatedMaps;
import animatedmaps.Lang;

@Mixin(CartographyTableMenu.class)
public abstract class CartographyTableMenuMixin extends AbstractContainerMenu {
	@Shadow
	@Final
	private ContainerLevelAccess access;

	@Shadow
	@Final
	private ResultContainer resultContainer;

	/** Who opened the table: labels on the result are written in this player's language. */
	@Unique
	private @Nullable Player animatedmaps$player;

	@Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
		at = @At("TAIL"))
	private void animatedmaps$rememberPlayer(int containerId, Inventory inventory, ContainerLevelAccess access, CallbackInfo ci) {
		this.animatedmaps$player = inventory.player;
	}

	protected CartographyTableMenuMixin(MenuType<?> type, int containerId) {
		super(type, containerId);
	}

	/**
	 * Map + filled map: append the frames. Animated map + paper or glass pane: no result, since zooming or
	 * locking would only touch the first frame. Animated map + empty map still clones it (vanilla).
	 */
	@Inject(method = "setupResultSlot", at = @At("HEAD"), cancellable = true)
	private void animatedmaps$setup(ItemStack mapStack, ItemStack additionalStack, ItemStack resultStack, CallbackInfo ci) {
		boolean frame = additionalStack.has(DataComponents.MAP_ID);
		boolean blocked = AnimatedMaps.isAnimated(mapStack)
			&& (additionalStack.is(Items.PAPER) || additionalStack.is(Items.GLASS_PANE));
		if (!frame && !blocked) {
			return;
		}
		ci.cancel();
		this.access.execute((level, pos) -> {
			ItemStack result = frame ? AnimatedMaps.combine(mapStack, additionalStack, Lang.of(this.animatedmaps$player)) : null;
			if (result == null) {
				this.resultContainer.removeItemNoUpdate(2);
			} else if (!ItemStack.matches(result, resultStack)) {
				this.resultContainer.setItem(2, result);
			}
			this.broadcastChanges();
		});
	}

	/** Shift-click: a filled map goes to the top slot, or to the bottom one if the top is taken. */
	@WrapOperation(
		method = "quickMoveStack",
		at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/CartographyTableMenu;moveItemStackTo(Lnet/minecraft/world/item/ItemStack;IIZ)Z"))
	private boolean animatedmaps$shiftClickToSecondSlot(CartographyTableMenu menu, ItemStack stack, int start, int end,
			boolean backwards, Operation<Boolean> original) {
		boolean moved = original.call(menu, stack, start, end, backwards);
		if (!moved && start == 0 && end == 1 && stack.has(DataComponents.MAP_ID)) {
			return original.call(menu, stack, 1, 2, false);
		}
		return moved;
	}
}
