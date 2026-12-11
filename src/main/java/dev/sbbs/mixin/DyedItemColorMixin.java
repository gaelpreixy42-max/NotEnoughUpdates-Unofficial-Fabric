package dev.sbbs.mixin;

import io.github.moulberry.notenoughupdates.miscfeatures.DefaultArmorColour;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Equivalent de MixinLayerArmorBase (DefaultArmorColour). */
@Mixin(DyedItemColor.class)
public abstract class DyedItemColorMixin {
	@Inject(method = "getOrDefault", at = @At("RETURN"), cancellable = true, require = 0)
	private static void neu$defaultColour(ItemStack stack, int fallback, CallbackInfoReturnable<Integer> cir) {
		int c = DefaultArmorColour.getDefaultArmorColour(stack, cir.getReturnValueI());
		if (c != cir.getReturnValueI()) cir.setReturnValue(c);
	}
}
