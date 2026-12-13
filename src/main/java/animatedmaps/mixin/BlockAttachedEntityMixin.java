package animatedmaps.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import animatedmaps.AnimatedMaps;

/** Item frames have no tick of their own; hook the parent's. */
@Mixin(BlockAttachedEntity.class)
public abstract class BlockAttachedEntityMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void animatedmaps$tick(CallbackInfo ci) {
		BlockAttachedEntity self = (BlockAttachedEntity) (Object) this;
		if (self instanceof ItemFrame frame && !frame.isRemoved() && frame.level() instanceof ServerLevel level) {
			AnimatedMaps.tickFrame(frame, level);
		}
	}
}
