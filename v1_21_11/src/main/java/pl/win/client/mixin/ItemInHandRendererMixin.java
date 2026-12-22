package pl.win.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.win.client.module.ViewmodelModule;

/** Viewmodel WIN Client: przesuniecie / skala / obrot reki z przedmiotem. */
@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"), require = 0)
    private void win$viewmodel(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand, float swing,
                               ItemStack stack, float equip, PoseStack poseStack, SubmitNodeCollector buffers, int light, CallbackInfo ci) {
        ViewmodelModule.apply(poseStack, hand);
    }
}
