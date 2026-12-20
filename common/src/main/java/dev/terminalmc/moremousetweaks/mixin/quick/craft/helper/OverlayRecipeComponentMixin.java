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

import dev.terminalmc.moremousetweaks.util.inject.IRecipeBookOverlay;
import net.minecraft.client.gui.screens.recipebook.OverlayRecipeComponent;
import net.minecraft.client.gui.screens.recipebook.OverlayRecipeComponent.OverlayRecipeButton;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent.RecipePlacer;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

/**
 * Quick-crafting helper for alternative recipes.
 */
@Mixin(OverlayRecipeComponent.class)
public abstract class OverlayRecipeComponentMixin implements IRecipeBookOverlay {

    @Shadow
    @Final
    private List<OverlayRecipeComponent.OverlayRecipeButton> recipeButtons;

    @Shadow
    private RecipeCollection collection;

    @Shadow
    @Final
    private RecipePlacer recipePlacer;

    @Override
    public List<OverlayRecipeButton> mmt$getRecipeButtons() {
        return recipeButtons;
    }

    @Override
    public RecipeCollection mmt$getCollection() {
        return collection;
    }

    @Override
    public RecipePlacer mmt$getRecipePlacer() {
        return recipePlacer;
    }
}
