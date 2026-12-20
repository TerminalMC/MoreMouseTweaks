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

package dev.terminalmc.moremousetweaks.mixin.quick.craft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.InputConstants;
import dev.terminalmc.moremousetweaks.inventory.helper.InteractionHelper;
import dev.terminalmc.moremousetweaks.network.InteractionManager;
import dev.terminalmc.moremousetweaks.util.InputUtil;
import dev.terminalmc.moremousetweaks.util.KeyUtil;
import dev.terminalmc.moremousetweaks.util.inject.IRecipeBookOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractContainerWidget;
import net.minecraft.client.gui.screens.recipebook.*;
import net.minecraft.client.gui.screens.recipebook.OverlayRecipeComponent.OverlayRecipeButton;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.display.RecipeDisplayId;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.sdl.SDLKeyboard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static dev.terminalmc.moremousetweaks.MoreMouseTweaks.LOG;
import static dev.terminalmc.moremousetweaks.config.Config.options;

/**
 * Quick-crafting.
 */
@Mixin(RecipeBookComponent.class)
public abstract class RecipeBookComponentMixin extends AbstractContainerWidget {

    @Shadow
    @Final
    private RecipeBookPage recipeBookPage;

    @Shadow
    private boolean ignoreTextInput;

    @Shadow
    protected Minecraft minecraft;

    @Shadow
    @Final
    protected RecipeBookMenu menu;

    @Shadow
    private @Nullable RecipeDisplayId lastPlacedRecipe;

    @Shadow
    private @Nullable RecipeCollection lastRecipeCollection;

    @Shadow
    @Final
    private OverlayRecipeComponent overlay;

    @Shadow
    @Final
    private GhostSlots ghostSlots;

    @Shadow
    protected abstract void updateStackedContents();

    @Shadow
    private @Nullable RecipeDisplayId lastRecipe;

    @Shadow
    public abstract boolean closeOverlay();

    public RecipeBookComponentMixin(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    //
    // Mixins
    // Note: there's a bunch of duplicated code between these - I figure it's easier to keep it
    //       like that since it's likely to need a rewrite all too soon anyway.
    //

    /**
     * Quick-crafting via RMB click on variant-selector overlay item.
     */
    @WrapOperation(
            method = "mouseClicked",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/recipebook/OverlayRecipeComponent;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"
            )
    )
    public boolean mouseClickedOnOverlay(
            OverlayRecipeComponent instance,
            MouseButtonEvent event,
            boolean doubleClick,
            Operation<Boolean> original
    ) {
        // Preference the vanilla operation
        if (original.call(instance, event, doubleClick))
            return true;

        // Not in spectator, and not if the page is hidden
        if (minecraft.player.isSpectator() || !recipeBookPage.isVisible())
            return false;

        // Only if enabled, and only on right-click
        if (!options().useQuickCrafting || event.button() != InputConstants.MOUSE_BUTTON_RIGHT)
            return false;

        Iterator<OverlayRecipeButton> iter =
                ((IRecipeBookOverlay) instance).mmt$getRecipeButtons().iterator();
        OverlayRecipeComponent.OverlayRecipeButton overlayButton;
        do {
            if (!iter.hasNext()) {
                return false;
            }
            overlayButton = iter.next();
        } while (!overlayButton.mouseClicked(
                new MouseButtonEvent(
                        event.x(),
                        event.y(),
                        new MouseButtonInfo(
                                InputConstants.MOUSE_BUTTON_LEFT,
                                SDLKeyboard.SDL_GetModState()
                        )
                ),
                false
        ));

        // Place the recipe
//        ((IRecipeBookOverlay) instance).mmt$getRecipePlacer().placeRecipe(
//                ((IRecipeBookOverlay) instance).mmt$getCollection(),
//                overlayButton.recipe,
//                false
//        );

        // Check that the recipe was placed
        @Nullable RecipeDisplayId placedRecipe = lastPlacedRecipe;
        @Nullable RecipeDisplayId recipe = lastRecipe;
        @Nullable RecipeCollection collection = lastRecipeCollection;
        if (placedRecipe == null || recipe == null || collection == null) {
            // Recipe wasn't placed; abort (but first sanity-check the results)
            if (placedRecipe != null || recipe != null || collection != null) {
                LOG.error(
                        "Unexpected state after left-click in mouseClickedOnOverlay: lastPlacedRecipe: {}, lastRecipe: {}, lastRecipeCollection: {}",
                        placedRecipe,
                        recipe,
                        collection
                );
            }
            mmt$resetState();
            return false;
        }

        // Handle as a single or bulk operation, depending on key state
        int resultSlotId = mmt$getResultSlotIndex(menu);
        boolean bulk = event.hasShiftDown() && InputUtil.isMatchingSlotsKeyDown();

        if (!bulk) {
            mmt$singleQuickCraft(resultSlotId);
        } else {
            mmt$bulkQuickCraft(recipe, collection, resultSlotId, false);
        }
        return true;
    }

    /**
     * Quick-crafting via RMB click on recipe book item.
     */
    @WrapOperation(
            method = "mouseClicked",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/components/AbstractContainerWidget;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"
            )
    )
    public boolean mouseClickedNotOnOverlay(
            RecipeBookComponent<?> instance,
            MouseButtonEvent event,
            boolean doubleClick,
            Operation<Boolean> original
    ) {
        // Preference the vanilla operation
        if (original.call(instance, event, doubleClick))
            return true;

        // Not in spectator, and not if the page is hidden
        if (minecraft.player.isSpectator() || !recipeBookPage.isVisible())
            return false;

        // Only if enabled, and only on right-click
        if (!options().useQuickCrafting || event.button() != InputConstants.MOUSE_BUTTON_RIGHT)
            return false;

        // Reset so we can observe what happens when we left-click
        mmt$resetState();
        if (lastPlacedRecipe != null) {
            LOG.error("lastPlacedRecipe is not null after reset in mouseClickedNotOnOverlay");
            return false;
        }

        // Left-click the book at the cursor position (which may or may not select the recipe)
        boolean clicked = recipeBookPage.mouseClicked(
                new MouseButtonEvent(
                        event.x(),
                        event.y(),
                        new MouseButtonInfo(
                                InputConstants.MOUSE_BUTTON_LEFT,
                                SDLKeyboard.SDL_GetModState()
                        )
                ),
                false
        );
        if (!clicked)
            return false;

        // Determine the effect of the click
        @Nullable RecipeDisplayId placedRecipe = lastPlacedRecipe;
        @Nullable RecipeDisplayId recipe = lastRecipe;
        @Nullable RecipeCollection collection = lastRecipeCollection;
        if (placedRecipe == null || recipe == null || collection == null) {
            // Click didn't select a recipe; abort (but first sanity-check the results)
            if (placedRecipe != null || recipe != null || collection != null) {
                LOG.error(
                        "Unexpected state after left-click in mouseClickedNotOnOverlay: lastPlacedRecipe: {}, lastRecipe: {}, lastRecipeCollection: {}",
                        placedRecipe,
                        recipe,
                        collection
                );
            }
            mmt$resetState();
            return false;
        }

        // Handle as a single or bulk operation, depending on key state
        int resultSlotId = mmt$getResultSlotIndex(menu);
        boolean bulk = event.hasShiftDown() && InputUtil.isMatchingSlotsKeyDown();

        if (!bulk) {
            mmt$singleQuickCraft(resultSlotId);
        } else {
            mmt$bulkQuickCraft(recipe, collection, resultSlotId, false);
        }
        return true;
    }

    /**
     * Quick-crafting via drop key press.
     */
    @Inject(
            method = "keyPressed",
            at = @At("HEAD"),
            cancellable = true
    )
    public void keyPressed(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        // Not in spectator, and not if the page is hidden
        if (minecraft.player.isSpectator() || !recipeBookPage.isVisible())
            return;

        // Only if enabled, and only on press of the drop key
        if (!options().useQuickCrafting || !minecraft.options.keyDrop.matches(event))
            return;

        // Drop interaction doesn't work if the cursor is carrying an item
        if (!minecraft.player.containerMenu.getCarried().isEmpty())
            return;

        // Preference an overlay interaction
        if (this.overlay.isVisible()) {
            if (mmt$overlayKeyPressed(this.overlay, event)) {
                return;
            } else {
                this.closeOverlay();
            }
        }

        // Reset so we can observe what happens when we left-click
        mmt$resetState();
        if (lastPlacedRecipe != null) {
            LOG.error("lastPlacedRecipe is not null after reset in keyPressed");
            return;
        }

        // Left-click the book at the cursor position (which may or may not select the recipe)
        // Note: This may cause unexpected interactions with other components on the page, but is
        //       simpler than iterating over the buttons and checking them individually.
        ignoreTextInput = false; // not sure why we're doing this
        boolean clicked = recipeBookPage.mouseClicked(
                new MouseButtonEvent(
                        InputUtil.getMouseX(),
                        InputUtil.getMouseY(),
                        new MouseButtonInfo(
                                InputConstants.MOUSE_BUTTON_LEFT,
                                SDLKeyboard.SDL_GetModState()
                        )
                ),
                false
        );
        if (!clicked)
            return;

        // Determine the effect of the click
        @Nullable RecipeDisplayId placedRecipe = lastPlacedRecipe;
        @Nullable RecipeDisplayId recipe = lastRecipe;
        @Nullable RecipeCollection collection = lastRecipeCollection;
        if (placedRecipe == null || recipe == null || collection == null) {
            // Click didn't select a recipe; abort (but first sanity-check the results)
            if (placedRecipe != null || recipe != null || collection != null) {
                LOG.error(
                        "Unexpected state after left-click in keyPressed: lastPlacedRecipe: {}, lastRecipe: {}, lastRecipeCollection: {}",
                        placedRecipe,
                        recipe,
                        collection
                );
            }
            mmt$resetState();
            return;
        }

        // Handle as a single or bulk operation, depending on key state
        int resultSlotId = mmt$getResultSlotIndex(menu);
        boolean bulk = event.hasShiftDown() && InputUtil.isMatchingSlotsKeyDown();

        if (!bulk) {
            if (event.hasShiftDown()) {
                mmt$dropAll(resultSlotId);
            } else {
                InteractionHelper.drop(menu.containerId, resultSlotId);
            }
        } else {
            mmt$bulkQuickCraft(recipe, collection, resultSlotId, true);
        }

        cir.setReturnValue(true);
    }

    //
    // Helper methods
    //

    @Unique
    private boolean mmt$overlayKeyPressed(OverlayRecipeComponent instance, KeyEvent event) {
        Iterator<OverlayRecipeButton> iter =
                ((IRecipeBookOverlay) instance).mmt$getRecipeButtons().iterator();
        OverlayRecipeComponent.OverlayRecipeButton overlayButton;
        do {
            if (!iter.hasNext()) {
                return false;
            }
            overlayButton = iter.next();
        } while (!overlayButton.mouseClicked(
                new MouseButtonEvent(
                        InputUtil.getMouseX(),
                        InputUtil.getMouseY(),
                        new MouseButtonInfo(
                                InputConstants.MOUSE_BUTTON_LEFT,
                                SDLKeyboard.SDL_GetModState()
                        )
                ),
                false
        ));

        // Place the recipe
//        ((IRecipeBookOverlay) instance).mmt$getRecipePlacer().placeRecipe(
//                ((IRecipeBookOverlay) instance).mmt$getCollection(),
//                overlayButton.recipe,
//                false
//        );

        // Check that the recipe was placed
        @Nullable RecipeDisplayId placedRecipe = lastPlacedRecipe;
        @Nullable RecipeDisplayId recipe = lastRecipe;
        @Nullable RecipeCollection collection = lastRecipeCollection;
        if (placedRecipe == null || recipe == null || collection == null) {
            // Recipe wasn't placed; abort (but first sanity-check the results)
            if (placedRecipe != null || recipe != null || collection != null) {
                LOG.error(
                        "Unexpected state after left-click in mmt$overlayKeyPressed: lastPlacedRecipe: {}, lastRecipe: {}, lastRecipeCollection: {}",
                        placedRecipe,
                        recipe,
                        collection
                );
            }
            mmt$resetState();
            return false;
        }

        // Handle as a single or bulk operation, depending on key state
        int resultSlotId = mmt$getResultSlotIndex(menu);
        boolean bulk = event.hasShiftDown() && InputUtil.isMatchingSlotsKeyDown();

        if (!bulk) {
            if (event.hasShiftDown()) {
                mmt$dropAll(resultSlotId);
            } else {
                InteractionHelper.drop(menu.containerId, resultSlotId);
            }
        } else {
            mmt$bulkQuickCraft(recipe, collection, resultSlotId, true);
        }
        return true;
    }

    /**
     * Pick up (and/)or quick-move (the remainder of) a single result instance or stack.
     */
    @Unique
    private void mmt$singleQuickCraft(int resultSlotId) {
        boolean pickupClick = false;
        boolean quickMoveClick = false;

        if (KeyUtil.hasShiftDown()) {
            quickMoveClick = true;
        } else {
            switch (options().qcSingleCraftMode) {
                case CURSOR -> pickupClick = true;
                case CURSOR_INVENTORY -> {
                    pickupClick = true;
                    quickMoveClick = true;
                }
                case INVENTORY -> quickMoveClick = true;
            }
        }

        if (pickupClick) {
            InteractionHelper.pickup(menu.containerId, resultSlotId);
        }
        if (quickMoveClick) {
            InteractionHelper.quickMove(menu.containerId, resultSlotId);
        }
    }

    /**
     * Exhaustively shift-select and shift-craft the recipe.
     * <p>
     * Figuring out how many crafts are needed, with the info we have at this point, is possible but
     * annoying. Instead, we queue the theoretical max number of interactions and abort early if the
     * recipe becomes unavailable.
     */
    @Unique
    private void mmt$bulkQuickCraft(
            @NotNull RecipeDisplayId recipe,
            @NotNull RecipeCollection collection,
            int resultSlotId,
            boolean drop
    ) {
        // Count the number of nonempty inventory slots
        int maxOps = 0;
        for (Slot slot : minecraft.player.containerMenu.slots) {
            if (slot.hasItem()) {
                maxOps++;
            }
        }
        // Normally the loop will finish naturally before the interaction manager aborts, but we
        // can't guarantee that so this allows aborting the loop as well
        AtomicBoolean abort = new AtomicBoolean(false);

        // Queue interactions
        for (int i = 0; i < maxOps; i++) {
            if (abort.get())
                break;
            // Shift-select the recipe
            InteractionManager.pushPacketEvent(
                    new ServerboundPlaceRecipePacket(
                            menu.containerId,
                            recipe,
                            true
                    ),
                    (type) -> {
                        // Check abort condition
                        if (!collection.isCraftable(recipe)) {
                            abort.set(true);
                            InteractionManager.clear();
                            return false;
                        }
                        return true;
                    }
            );
            // Drop the result slot or quick-move it to the inventory
            if (drop) {
                mmt$dropAll(resultSlotId);
            } else {
                InteractionHelper.quickMove(menu.containerId, resultSlotId);
            }
        }
    }

    @Unique
    private void mmt$resetState() {
        closeOverlay();
        this.lastPlacedRecipe = null;
        this.ghostSlots.clear();
        if (this.isVisible()) {
            this.updateStackedContents();
        }
    }

    @Unique
    private void mmt$dropAll(int resSlot) {
        int maxOps = mmt$getBiggestCraftingStackSize();
        for (int i = 0; i < maxOps; i++) {
            InteractionHelper.drop(menu.containerId, resSlot);
        }
    }

    @Unique
    private int mmt$getResultSlotIndex(RecipeBookMenu menu) {
        return switch (menu) {
            case AbstractCraftingMenu m -> m.getResultSlot().index;
            case AbstractFurnaceMenu m -> m.getResultSlot().index;
            default -> 0;
        };
    }

    @Unique
    public Collection<Slot> mmt$getInputSlots() {
        if (menu instanceof AbstractCraftingMenu m) {
            return m.getInputGridSlots();
        } else {
            return List.of();
        }
    }

    @Unique
    private int mmt$getBiggestCraftingStackSize() {
        int max = 0;
        for (Slot slot : mmt$getInputSlots()) {
            max = Math.max(max, slot.getItem().getCount());
        }
        return max;
    }
}
