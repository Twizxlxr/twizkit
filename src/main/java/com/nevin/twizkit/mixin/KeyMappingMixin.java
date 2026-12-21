package com.nevin.twizkit.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.nevin.twizkit.feature.ExtraKeys;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Consumer;

/** Extra keys: a press or release of an extra key acts on its action too. */
@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
	@Shadow
	protected InputConstants.Key key;

	@Inject(method = "forAllKeyMappings", at = @At("TAIL"))
	private static void twizkit$extraKeys(InputConstants.Key pressed, Consumer<KeyMapping> action, CallbackInfo ci) {
		for (KeyMapping mapping : ExtraKeys.actionsFor(pressed)) {
			if (!mapping.matches(pressed)) {
				action.accept(mapping);
			}
		}
	}

	@Inject(method = "matches(Lnet/minecraft/client/input/KeyEvent;)Z", at = @At("RETURN"), cancellable = true)
	private void twizkit$matchesExtra(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() && ExtraKeys.matches((KeyMapping) (Object) this, InputConstants.Type.KEYBOARD, event.key())) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "matchesMouse", at = @At("RETURN"), cancellable = true)
	private void twizkit$matchesMouseExtra(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() && ExtraKeys.matches((KeyMapping) (Object) this, InputConstants.Type.MOUSE, event.button())) {
			cir.setReturnValue(true);
		}
	}
}
