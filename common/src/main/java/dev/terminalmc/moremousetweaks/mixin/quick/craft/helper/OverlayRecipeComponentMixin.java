/*
 * Copyright 2022 Siphalor
 * Copyright 2026 TerminalMC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.terminalmc.moremousetweaks.mixin.quick.craft.helper;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.recipebook.OverlayRecipeComponent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.item.crafting.display.RecipeDisplayId;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Iterator;
import java.util.List;

import static dev.terminalmc.moremousetweaks.config.Config.options;

/**
 * Quick-crafting helper for alternative recipes.
 */
@Mixin(OverlayRecipeComponent.class)
public abstract class OverlayRecipeComponentMixin {

    @Shadow
    @Final
    private List<OverlayRecipeComponent.OverlayRecipeButton> recipeButtons;

    @Shadow
    private RecipeDisplayId lastRecipeClicked;

    @Inject(
            method = "mouseClicked",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onMouseClicked(
            MouseButtonEvent event,
            boolean doubleClick,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!options().useQuickCrafting || event.button() != InputConstants.MOUSE_BUTTON_RIGHT)
            return;

        // Find the relevant button
        Iterator<OverlayRecipeComponent.OverlayRecipeButton> iter = recipeButtons.iterator();
        OverlayRecipeComponent.OverlayRecipeButton overlayButton;
        do {
            if (!iter.hasNext()) {
                cir.setReturnValue(false);
                return;
            }
            overlayButton = iter.next();
        } while (!overlayButton.mouseClicked(
                new MouseButtonEvent(
                        event.x(),
                        event.y(),
                        new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)
                ),
                false
        ));

        // Quick-craft
        lastRecipeClicked = overlayButton.recipe;
        cir.setReturnValue(true);
    }
}
