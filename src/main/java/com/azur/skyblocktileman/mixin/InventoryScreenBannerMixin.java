package com.azur.skyblocktileman.mixin;

import com.azur.skyblocktileman.client.tileman.ui.profile.ProfileBanner;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Right-side profile banner on the inventory screen. Hooks live on
// InventoryScreen.extractRenderState because that override replaces the whole
// chain: AbstractContainerScreen.extractRenderState is never reached here, so
// hooks on the base method would silently never run. The inventory shift is
// reconciled at render time so toggling or the recipe book closing never
// desyncs leftPos.
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenBannerMixin {

    @Unique
    private int tileman$bannerApplied;

    @Inject(method = "init", at = @At("HEAD"))
    private void tileman$bannerInit(CallbackInfo ci) {
        ProfileBanner.onInventoryOpened();
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void tileman$bannerPre(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick,
        CallbackInfo ci
    ) {
        AbstractRecipeBookScreenAccessor recipeBook =
            (AbstractRecipeBookScreenAccessor) (Object) this;
        // recipe book opened underneath us: drop the banner
        if (
            ProfileBanner.isOpen() &&
            recipeBook.getRecipeBookComponent().isVisible()
        ) {
            ProfileBanner.setOpen(false);
        }
        ContainerScreenLayoutAccessor layout =
            (ContainerScreenLayoutAccessor) (Object) this;
        int desired = ProfileBanner.isOpen() ? -ProfileBanner.W : 0;
        int delta = desired - tileman$bannerApplied;
        if (delta != 0) {
            layout.setLeftPos(layout.getLeftPos() + delta);
            tileman$bannerApplied = desired;
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void tileman$bannerRender(
        GuiGraphicsExtractor graphics,
        int mouseX,
        int mouseY,
        float partialTick,
        CallbackInfo ci
    ) {
        ContainerScreenLayoutAccessor layout =
            (ContainerScreenLayoutAccessor) (Object) this;
        ProfileBanner.render(
            graphics,
            mouseX,
            mouseY,
            layout.getLeftPos(),
            layout.getTopPos(),
            layout.getImageWidth(),
            layout.getImageHeight()
        );
    }
}
