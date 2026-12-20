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

package dev.terminalmc.moremousetweaks.mixin.mousetweaks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.terminalmc.moremousetweaks.inventory.ClickHandler;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import yalter.mousetweaks.handlers.GuiContainerHandler;
import yalter.mousetweaks.mixin.AbstractContainerScreenAccessor;

import java.util.List;

@Mixin(GuiContainerHandler.class)
public abstract class GuiContainerHandlerMixin {

    @Shadow
    public List<Slot> getSlots() {
        return null;
    }

    @Shadow
    @Final
    private AbstractContainerScreenAccessor screenAccessor;

    /**
     * Wraps an implementation of {@link yalter.mousetweaks.IGuiScreenHandler} to allow triggering
     * modified click operations.
     *
     * @see IMTModGuiContainer3ExHandlerMixin
     */
    @WrapOperation(
            method = "clickSlot",
            at = @At(
                    value = "INVOKE",
                    target = "Lyalter/mousetweaks/mixin/AbstractContainerScreenAccessor;mousetweaks$invokeSlotClicked(Lnet/minecraft/client/gui/components/inventory/SlotWidget;IILnet/minecraft/world/inventory/ContainerInput;)V"
            )
    )
    private void wrapSlotClicked(
            AbstractContainerScreenAccessor instance,
            SlotWidget slotWidget,
            int index,
            int button,
            ContainerInput clickType,
            Operation<Void> original
    ) {
        if (!ClickHandler.handleSlotClick(
                slotWidget.slot(),
                button,
                (s, b, c) -> {
                    for (SlotGroup group : screenAccessor.mousetweaks$getSlotGroups()) {
                        for (SlotWidget widget : group.children()) {
                            if (widget.slot() == s) {
                                original.call(instance, widget, s.index, b, c);
                            }
                        }
                    }
                },
                this::getSlots
        )) {
            original.call(instance, slotWidget, index, button, clickType);
        }
    }
}
