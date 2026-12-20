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

package dev.terminalmc.moremousetweaks.mixin.scroll.inject;

import dev.terminalmc.moremousetweaks.inventory.util.ScrollAction;
import dev.terminalmc.moremousetweaks.util.inject.IRecipeBookResults;
import dev.terminalmc.moremousetweaks.util.inject.IRecipeBookWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeBookPage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import static dev.terminalmc.moremousetweaks.config.Config.options;

/**
 * Recipe book scrolling.
 */
@Mixin(RecipeBookComponent.class)
public abstract class RecipeBookComponentMixin implements IRecipeBookWidget {

    @Shadow
    @Final
    private RecipeBookPage recipeBookPage;
    @Shadow
    protected abstract void updateCollections(boolean resetPage, boolean isFiltering);

    @Shadow
    protected Minecraft minecraft;

    @Shadow
    protected abstract boolean isFiltering();

    @Shadow
    private TabNavigationBar tabBar;

    @Shadow
    @Final
    private TabManager tabManager;

    @Shadow
    protected abstract boolean isVisibleAccordingToBookData();

    /**
     * Recipe book page and tab scrolling.
     */
    @Override
    public ScrollAction mmt$scrollRecipeBook(double mouseX, double mouseY, double scrollAmount) {
        if (!this.isVisibleAccordingToBookData())
            return ScrollAction.PASS;

        int pageLeft = this.recipeBookPage.getX();
        int pageRight = pageLeft + this.recipeBookPage.getWidth();
        int pageTop = this.recipeBookPage.getY();
        int pageBottom = pageTop + this.recipeBookPage.getHeight();

        int tabsLeft = this.tabBar.getX();
        int tabsRight = tabsLeft + this.tabBar.getWidth();
        int tabsTop = this.tabBar.getY();
        int tabsBottom = tabsTop + this.tabBar.getHeight();

        boolean isOverPage = mouseX >= pageLeft
                && mouseX <= pageRight
                && mouseY >= pageTop
                && mouseY <= pageBottom;

        boolean isOverTabs = mouseX >= tabsLeft
                && mouseX <= tabsRight
                && mouseY >= tabsTop
                && mouseY <= tabsBottom;

        if (options().scrollRecipeBookPages && isOverPage) {
            // Page scrolling
            // Ugly approach since assigning the cast value causes a runtime mixin error
            int maxPage = ((IRecipeBookResults) recipeBookPage).mmt$getPageCount() - 1;
            ((IRecipeBookResults) recipeBookPage).mmt$setCurrentPage(Math.clamp(
                    (int) (((IRecipeBookResults) recipeBookPage).mmt$getCurrentPage() + Math.round(
                            scrollAmount)), 0, Math.max(maxPage, 0)
            ));
            ((IRecipeBookResults) recipeBookPage).mmt$refreshResultButtons();
            return ScrollAction.SUCCESS;
        } else if (options().scrollRecipeBookTabs && isOverTabs) {
            // Tab scrolling
            int index = tabBar.getTabs().indexOf(tabManager.getCurrentTab());
            int newIndex =
                    Math.clamp(
                            index + (int) (Math.round(scrollAmount)),
                            0,
                            tabBar.getTabs().size() - 1
                    );
            if (newIndex != index) {
                tabBar.selectTab(newIndex, true);
                updateCollections(true, isFiltering());
            }
            return ScrollAction.SUCCESS;
        }
        return ScrollAction.PASS;
    }
}
