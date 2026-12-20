package editora3am.spareclothes.client.mixin;

import editora3am.spareclothes.client.Overrides;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
	@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
	private void spareclothes$swapSkin(CallbackInfoReturnable<PlayerSkin> cir) {
		PlayerSkin changed = Overrides.apply((AbstractClientPlayer) (Object) this, cir.getReturnValue());
		if (changed != null) cir.setReturnValue(changed);
	}
}
