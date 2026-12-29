package com.azur.skyblocktileman.mixin;

import com.azur.skyblocktileman.client.tileman.ui.profile.ProfileBanner;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Click routing for the right-side profile banner. Lives on
// AbstractContainerScreen because that is where leftPos/imageWidth are
// declared (@Shadow cannot see inherited fields) and mouseClicked is not
// overridden by InventoryScreen; rendering hooks live in
// InventoryScreenBannerMixin instead.
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenBannerMixin {

    @Shadow
    protected int leftPos;

    @Shadow
    protected int topPos;

    @Shadow
    protected int imageWidth;

    @Shadow
    protected int imageHeight;

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void tileman$bannerClick(
        MouseButtonEvent event,
        boolean doubleClick,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (
            event.button() == 0 &&
            ProfileBanner.handleMouseDown(
                event.x(),
                event.y(),
                leftPos,
                topPos,
                imageWidth,
                imageHeight
            )
        ) {
            cir.setReturnValue(true);
            return;
        }
        if (
            (Object) this instanceof InventoryScreen &&
            event.button() == 0 &&
            ProfileBanner.handleClick(
                event.x(),
                event.y(),
                leftPos,
                topPos,
                imageWidth
            )
        ) {
            if (
                ProfileBanner.isOpen() &&
                (Object) this instanceof
                    AbstractRecipeBookScreenAccessor accessor &&
                accessor.getRecipeBookComponent().isVisible()
            ) {
                accessor.getRecipeBookComponent().toggleVisibility();
            }
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void tileman$bannerScroll(
        double x,
        double y,
        double scrollX,
        double scrollY,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (
            (Object) this instanceof InventoryScreen &&
            ProfileBanner.handleScroll(
                x,
                y,
                scrollY,
                leftPos,
                topPos,
                imageWidth,
                imageHeight
            )
        ) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void tileman$bannerDrag(
        MouseButtonEvent event,
        double dx,
        double dy,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (
            (Object) this instanceof InventoryScreen &&
            ProfileBanner.handleMouseDragged(
                event.x(),
                event.y(),
                leftPos,
                topPos,
                imageWidth,
                imageHeight
            )
        ) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void tileman$bannerRelease(
        MouseButtonEvent event,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (
            (Object) this instanceof InventoryScreen &&
            ProfileBanner.handleMouseReleased(event.x(), event.y())
        ) {
            cir.setReturnValue(true);
        }
    }
}
