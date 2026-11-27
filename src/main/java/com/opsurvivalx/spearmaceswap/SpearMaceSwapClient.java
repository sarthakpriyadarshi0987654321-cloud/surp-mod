package com.opsurvivalx.spearmaceswap;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Client-side Spear <-> Mace swap helper for Minecraft 26.3.
 *
 * The selected-slot packet is sent before vanilla sends the attack packet.
 * This keeps the server's selected hotbar slot in sync with the weapon used.
 */
public class SpearMaceSwapClient implements ClientModInitializer {

    public static final String MOD_ID = "spearmaceswap";
    private static final int AUTO_RETURN_DELAY_TICKS = 3;

    private enum SwapMode {
        SPEAR_TO_MACE("Spear -> Mace"),
        MACE_TO_SPEAR("Mace -> Spear"),
        AUTO_BOTH("Auto Both");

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
    private static SwapMode mode = SwapMode.AUTO_BOTH;

    private static int pendingReturnSlot = -1;
    private static int pendingSwappedSlot = -1;
    private static int returnDelayTicks = 0;

    private static String lastStatus = "READY - AIM AT AN ENTITY";
    private static int lastStatusTicks = 0;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.spearmaceswap.toggle", InputConstants.KEY_G, KEY_CATEGORY
        ));
        modeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.spearmaceswap.mode", InputConstants.KEY_H, KEY_CATEGORY
        ));
        autoReturnKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.spearmaceswap.auto_return", InputConstants.KEY_J, KEY_CATEGORY
        ));
        hudToggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.spearmaceswap.hud", InputConstants.KEY_K, KEY_CATEGORY
        ));

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "status_hud"),
                SpearMaceSwapClient::renderHud
        );

        // Runs before vanilla processes the left-click attack.
        ClientPreAttackCallback.EVENT.register((client, player, clickCount) -> {
            if (!enabled || clickCount == 0 || client.hitResult == null
                    || !(client.hitResult instanceof EntityHitResult)) {
                return false;
            }

            if (pendingReturnSlot != -1) {
                setStatus("WAITING FOR AUTO-RETURN");
                return false;
            }

            Inventory inventory = player.getInventory();
            int currentSlot = inventory.getSelectedSlot();
            ItemStack held = inventory.getItem(currentSlot);

            boolean holdingSpear = isSpear(held);
            boolean holdingMace = isMace(held);

            int targetSlot = findSwapTargetSlot(inventory, holdingSpear, holdingMace);
            if (targetSlot == -1) {
                if (holdingSpear) {
                    setStatus("NO MACE IN HOTBAR");
                } else if (holdingMace) {
                    setStatus("NO SPEAR IN HOTBAR");
                } else {
                    setStatus("HOLD A SPEAR OR MACE");
                }
                return false;
            }

            if (targetSlot == currentSlot) {
                return false;
            }

            // Update local selection immediately and queue the slot packet before
            // vanilla continues and sends its entity-attack packet.
            inventory.setSelectedSlot(targetSlot);
            if (client.getConnection() != null) {
                client.getConnection().send(new ServerboundSetCarriedItemPacket(targetSlot));
            }

            String targetName = isMace(inventory.getItem(targetSlot)) ? "MACE" : "SPEAR";
            setStatus("SWAPPED TO " + targetName);

            if (autoReturn) {
                pendingReturnSlot = currentSlot;
                pendingSwappedSlot = targetSlot;
                returnDelayTicks = AUTO_RETURN_DELAY_TICKS;
            }
            return false;
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) {
                clearPendingReturn();
                return;
            }

            while (toggleKey.consumeClick()) {
                enabled = !enabled;
                setStatus(enabled ? "SWAP ENABLED" : "SWAP DISABLED");
            }
            while (modeKey.consumeClick()) {
                mode = mode.next();
                setStatus("MODE: " + mode.label.toUpperCase());
            }
            while (autoReturnKey.consumeClick()) {
                autoReturn = !autoReturn;
                setStatus(autoReturn ? "AUTO-RETURN ENABLED" : "AUTO-RETURN DISABLED");
                if (!autoReturn) {
                    clearPendingReturn();
                }
            }
            while (hudToggleKey.consumeClick()) {
                hudVisible = !hudVisible;
            }

            if (pendingReturnSlot != -1) {
                // Do not override a manual hotbar selection made by the player.
                if (client.player.getInventory().getSelectedSlot() != pendingSwappedSlot) {
                    clearPendingReturn();
                    setStatus("AUTO-RETURN CANCELLED");
                } else if (returnDelayTicks > 0) {
                    returnDelayTicks--;
                } else {
                    int slotToRestore = pendingReturnSlot;
                    client.player.getInventory().setSelectedSlot(slotToRestore);
                    if (client.getConnection() != null) {
                        client.getConnection().send(new ServerboundSetCarriedItemPacket(slotToRestore));
                    }
                    clearPendingReturn();
                    setStatus("RETURNED TO ORIGINAL WEAPON");
                }
            }

            if (lastStatusTicks > 0) {
                lastStatusTicks--;
            }
        });
    }

    private static void clearPendingReturn() {
        pendingReturnSlot = -1;
        pendingSwappedSlot = -1;
        returnDelayTicks = 0;
    }

    private static void setStatus(String message) {
        lastStatus = message;
        lastStatusTicks = 50;
    }

    private static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        if (!hudVisible || client.player == null) {
            return;
        }

        int x = 8;
        int y = 8;
        int width = 220;
        int height = 78;
        graphics.fill(x, y, x + width, y + height, 0x99080B14);
        graphics.fill(x, y, x + 3, y + height, 0xFF9B63FF);
        graphics.text(client.font, "SPEAR-MACE SWAP", x + 10, y + 6, 0xFFFFFFFF, true);
        graphics.fill(x + 10, y + 17, x + width - 8, y + 18, 0x779B63FF);

        int right = x + width - 28;
        graphics.text(client.font, "1-CLICK SWAP", x + 10, y + 22, 0xFFE6E8F0, true);
        graphics.text(client.font, enabled ? "ON" : "OFF", right, y + 22,
                enabled ? 0xFF65E69A : 0xFFFF737D, true);

        graphics.text(client.font, "MODE: " + mode.label, x + 10, y + 33, 0xFFE6E8F0, true);
        graphics.text(client.font, "AUTO-RETURN", x + 10, y + 44, 0xFFE6E8F0, true);
        graphics.text(client.font, autoReturn ? "ON" : "OFF", right, y + 44,
                autoReturn ? 0xFF65E69A : 0xFFFFC66D, true);

        String status = lastStatusTicks > 0 ? lastStatus : "READY";
        graphics.text(client.font, status, x + 10, y + 57, 0xFFBFA1FF, true);
        graphics.text(client.font, "G: ON/OFF   H: MODE   J: RETURN   K: HUD",
                x + 10, y + 68, 0xFF9DA3B5, false);
    }

    private static int findSwapTargetSlot(Inventory inventory, boolean holdingSpear, boolean holdingMace) {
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
