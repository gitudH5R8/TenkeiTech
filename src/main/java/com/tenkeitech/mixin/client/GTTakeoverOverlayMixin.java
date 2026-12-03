/*
 * SPDX-FileCopyrightText: 2026 TenkeiTech
 * SPDX-License-Identifier: GPL-3.0-only
 */
package com.tenkeitech.mixin.client;

import java.util.List;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tenkeitech.takeover.TakeoverNetwork;
import com.tenkeitech.takeover.TakeoverRecipes;

import codechicken.nei.NEIClientUtils;
import codechicken.nei.recipe.GuiOverlayButton;
import codechicken.nei.recipe.RecipeHandlerRef;
import gregtech.nei.GTNEIDefaultHandler;

@Mixin(value = GuiOverlayButton.class, remap = false)
public abstract class GTTakeoverOverlayMixin {

    @Unique
    private RecipeHandlerRef tenkeitech$recipe;

    @Unique
    private boolean tenkeitech$supported() {
        GuiContainer gui = ((GuiOverlayButton) (Object) this).firstGui;
        return gui != null && TakeoverNetwork.supportsContainer(gui.inventorySlots)
            && tenkeitech$recipe != null
            && tenkeitech$recipe.handler instanceof GTNEIDefaultHandler gt
            && gt.getRecipeMap() == TakeoverRecipes.ASSEMBLER.map()
            && tenkeitech$recipe.recipeIndex >= 0
            && tenkeitech$recipe.recipeIndex < gt.arecipes.size();
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void tenkeitech$enable(GuiContainer gui, RecipeHandlerRef recipe, int x, int y, CallbackInfo ci) {
        tenkeitech$recipe = recipe;
        if (tenkeitech$supported()) ((GuiOverlayButton) (Object) this).enabled = true;
    }

    @Inject(method = "updateEnabled", at = @At("RETURN"))
    private void tenkeitech$keepEnabled(CallbackInfo ci) {
        if (tenkeitech$supported()) ((GuiOverlayButton) (Object) this).enabled = true;
    }

    @Inject(method = "handleTooltip", at = @At("RETURN"))
    private void tenkeitech$hint(List<String> tooltip, CallbackInfoReturnable<List<String>> cir) {
        if (tenkeitech$supported()) cir.getReturnValue()
            .add(net.minecraft.util.StatCollector.translateToLocal("tenkeitech.gui.gt_takeover.overlay_hint"));
    }

    @Inject(method = "overlayRecipe", at = @At("HEAD"), cancellable = true)
    private void tenkeitech$order(boolean shift, CallbackInfo ci) {
        if (!NEIClientUtils.controlKey() || !tenkeitech$supported()) return;
        GuiOverlayButton button = (GuiOverlayButton) (Object) this;
        if (button.firstGui == null) return;
        GTNEIDefaultHandler handler = (GTNEIDefaultHandler) tenkeitech$recipe.handler;
        if (!(handler.arecipes
            .get(tenkeitech$recipe.recipeIndex) instanceof GTNEIDefaultHandler.CachedDefaultRecipe recipe)) return;
        NBTTagCompound key = TakeoverRecipes.key(recipe.mRecipe);
        if (key != null) {
            TakeoverNetwork.request(button.firstGui.inventorySlots.windowId, TakeoverRecipes.hash(key));
        } else com.tenkeitech.client.TakeoverNoticeClient.show("tenkeitech.gui.gt_takeover.rejected");
        ci.cancel();
    }
}
