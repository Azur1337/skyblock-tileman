package com.azur.skyblocktileman.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// Layout fields of the container screen, readable and writable from mixins on
// subclasses (InventoryScreen overrides extractRenderState and never reaches
// AbstractContainerScreen's copy, so the banner hooks live there instead).
// Accessors must target the declaring class: Mixin does not search superclasses.
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenLayoutAccessor {
    @Accessor("leftPos")
    int getLeftPos();

    @Accessor("leftPos")
    void setLeftPos(int value);

    @Accessor("topPos")
    int getTopPos();

    @Accessor("imageWidth")
    int getImageWidth();

    @Accessor("imageHeight")
    int getImageHeight();
}
