package com.opsurvivalx.spearmaceswap;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Client-side Spear <-> Mace swap helper for Minecraft 26.3.
 */
public class SpearMaceSwapClient implements ClientModInitializer {

    public static final String MOD_ID = "spearmaceswap";

    private enum SwapMode {
        SPEAR_TO_MACE("Spear -> Mace"),
        MACE_TO_SPEAR("Mace -> Spear"),
        AUTO_BOTH("Auto (Spear <-> Mace)");

        final String label;

        SwapMode(String label) {
            this.label = label;
        }

        SwapMode next() {
            SwapMode[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "main")
    );

    private static KeyMapping toggleKey;
    private static KeyMapping modeKey;
    private static KeyMapping autoReturnKey;
    private static KeyMapping hudToggleKey;

    private static boolean enabled = true;
    private static boolean autoReturn = true;
    private static boolean hudVisible = true;
    private static SwapMode mode = SwapMode.SPEAR_TO_MACE;

    private static int pendingReturnSlot = -1;
    private static int returnDelayTicks = 0;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.spearmaceswap.toggle",
                InputConstants.KEY_G,
                KEY_CATEGORY
        ));

        modeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.spearmaceswap.mode",
                InputConstants.KEY_H,
                KEY_CATEGORY
        ));

        autoReturnKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.spearmaceswap.auto_return",
                InputConstants.KEY_J,
                KEY_CATEGORY
        ));

        hudToggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.spearmaceswap.hud",
                InputConstants.KEY_K,
                KEY_CATEGORY
        ));

        // Attach before chat: this layer follows Minecraft's normal HUD visibility rules (F1).
        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "status_hud"),
                SpearMaceSwapClient::renderHud
        );

        // Switch hotbar slots at attack time so the selected weapon is used for the hit.
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (!enabled || !level.isClientSide() || hand != InteractionHand.MAIN_HAND) {
                return InteractionResult.PASS;
            }

            Minecraft client = Minecraft.getInstance();
            if (client.player == null || player != client.player) {
                return InteractionResult.PASS;
            }

            Inventory inventory = client.player.getInventory();
            int currentSlot = inventory.getSelectedSlot();
            ItemStack held = inventory.getItem(currentSlot);

            int targetSlot = findSwapTargetSlot(inventory, held);
            if (targetSlot != -1 && targetSlot != currentSlot) {
                inventory.setSelectedSlot(targetSlot);
                if (autoReturn) {
                    pendingReturnSlot = currentSlot;
                    returnDelayTicks = 1;
                }
            }

            return InteractionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) {
                pendingReturnSlot = -1;
                returnDelayTicks = 0;
                return;
            }

            while (toggleKey.consumeClick()) {
                enabled = !enabled;
            }

            while (modeKey.consumeClick()) {
                mode = mode.next();
            }

            while (autoReturnKey.consumeClick()) {
                autoReturn = !autoReturn;
            }

            while (hudToggleKey.consumeClick()) {
                hudVisible = !hudVisible;
            }

            if (pendingReturnSlot != -1) {
                if (returnDelayTicks > 0) {
                    returnDelayTicks--;
                } else {
                    client.player.getInventory().setSelectedSlot(pendingReturnSlot);
                    pendingReturnSlot = -1;
                }
            }
        });
    }

    /**
     * Compact status panel. The dark panel uses ARGB alpha, so the world remains
     * visible through it. Press K to hide/show the panel without disabling swapping.
     */
    private static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        if (!hudVisible || client.player == null) {
            return;
        }

        int x = 8;
        int y = 8;
        int width = 194;
        int height = 66;

        // Semi-transparent background and a slim purple accent stripe.
        graphics.fill(x, y, x + width, y + height, 0x99080B14);
        graphics.fill(x, y, x + 3, y + height, 0xFF9B63FF);
        graphics.text(client.font, "SPEAR-MACE SWAP", x + 10, y + 6, 0xFFFFFFFF, true);
        graphics.fill(x + 10, y + 17, x + width - 8, y + 18, 0x779B63FF);

        int enabledColor = enabled ? 0xFF65E69A : 0xFFFF737D;
        int enabledRight = x + width - 28;
        graphics.text(client.font, "1-CLICK SWAP", x + 10, y + 22, 0xFFE6E8F0, true);
        graphics.text(client.font, enabled ? "ON" : "OFF", enabledRight, y + 22, enabledColor, true);

        graphics.text(client.font, "MODE: " + mode.label, x + 10, y + 33, 0xFFE6E8F0, true);

        int returnColor = autoReturn ? 0xFF65E69A : 0xFFFFC66D;
        graphics.text(client.font, "AUTO-RETURN", x + 10, y + 44, 0xFFE6E8F0, true);
        graphics.text(client.font, autoReturn ? "ON" : "OFF", enabledRight, y + 44, returnColor, true);

        graphics.text(client.font, "K: SHOW / HIDE HUD", x + 10, y + 55, 0xFF9DA3B5, false);
    }

    private static int findSwapTargetSlot(Inventory inventory, ItemStack held) {
        boolean holdingSpear = isSpear(held);
        boolean holdingMace = isMace(held);

        return switch (mode) {
            case SPEAR_TO_MACE -> holdingSpear ? findMaceSlot(inventory) : -1;
            case MACE_TO_SPEAR -> holdingMace ? findSpearSlot(inventory) : -1;
            case AUTO_BOTH -> {
                if (holdingSpear) {
                    yield findMaceSlot(inventory);
                } else if (holdingMace) {
                    yield findSpearSlot(inventory);
                }
                yield -1;
            }
        };
    }

    private static int findMaceSlot(Inventory inventory) {
        for (int slot = 0; slot < 9; slot++) {
            if (isMace(inventory.getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private static int findSpearSlot(Inventory inventory) {
        for (int slot = 0; slot < 9; slot++) {
            if (isSpear(inventory.getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private static boolean isMace(ItemStack stack) {
        return !stack.isEmpty() && stack.is(Items.MACE);
    }

    private static boolean isSpear(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.equals("spear") || path.endsWith("_spear");
    }
}
