package animatedmaps.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The cartography table's lower slot (slot 1, anonymous class $4) also takes filled maps: the next frame. */
@Mixin(targets = "net.minecraft.world.inventory.CartographyTableMenu$4")
public abstract class CartographyAdditionalSlotMixin {
	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void animatedmaps$acceptFilledMap(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (stack.has(DataComponents.MAP_ID)) {
			cir.setReturnValue(true);
		}
	}
}
