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

import java.lang.reflect.Method;

/**
 * Client-side Spear <-> Mace swap helper for Minecraft 26.3.
 *
 * Alt + left-click starts with the spear selected, charges on a fast slot,
 * performs the spear's native jab using the attribute-swap packet order,
 * recharges on the fast slot, and finishes with the spear selected.
 */
public class SpearMaceSwapClient implements ClientModInitializer {

    public static final String MOD_ID = "spearmaceswap";
    private static final int AUTO_RETURN_DELAY_TICKS = 3;
    private static final int MIN_QUICK_SLOT_TICKS = 2;
    private static final int MAX_LUNGE_WAIT_TICKS = 100;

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

    private enum LungePhase {
        CHARGE_BEFORE_JAB,
        CHARGE_AFTER_JAB
    }

    private static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(MOD_ID, "main")
    );

    private static KeyMapping toggleKey;
    private static KeyMapping modeKey;
    private static KeyMapping autoReturnKey;
    private static KeyMapping hudToggleKey;
    private static KeyMapping lungeKey;

    private static boolean enabled = true;
    private static boolean autoReturn = true;
    private static boolean hudVisible = true;
    private static SwapMode mode = SwapMode.AUTO_BOTH;

    private static int pendingReturnSlot = -1;
    private static int pendingSwappedSlot = -1;
    private static int returnDelayTicks = 0;

    private static boolean pendingLunge = false;
    private static LungePhase lungePhase = LungePhase.CHARGE_BEFORE_JAB;
    private static int lungeSpearSlot = -1;
    private static int lungeQuickSlot = -1;
    private static int lungeWaitTicks = 0;

    private static String lastStatus = "READY";
    private static int lastStatusTicks = 0;
    private static Method nativeStartAttackMethod;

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
        // Default is Left Alt, but players can rebind this in Options -> Controls.
        lungeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.spearmaceswap.lunge", InputConstants.KEY_LALT, KEY_CATEGORY
        ));

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "status_hud"),
                SpearMaceSwapClient::renderHud
        );

        ClientPreAttackCallback.EVENT.register((client, player, clickCount) -> {
            // Suppress normal attacks while the automated two-stage Lunge is running.
            if (pendingLunge) {
                return true;
            }

            if (!enabled || clickCount == 0) {
                return false;
            }

            Inventory inventory = player.getInventory();
            int currentSlot = inventory.getSelectedSlot();
            ItemStack held = inventory.getItem(currentSlot);

            // Alt + left-click while holding a spear. The player starts and ends
            // with the spear selected; the quick slot is only used during cooldown.
            if (isSpear(held) && lungeKey.isDown()) {
                if (pendingReturnSlot != -1) {
                    setStatus("WAIT FOR WEAPON RETURN");
                    return true;
                }

                int quickSlot = findQuickCooldownSlot(inventory, currentSlot);
                if (quickSlot == -1) {
                    setStatus("NEED EMPTY SLOT OR FOOD IN HOTBAR");
                    return true;
                }

                pendingLunge = true;
                lungePhase = LungePhase.CHARGE_BEFORE_JAB;
                lungeSpearSlot = currentSlot;
                lungeQuickSlot = quickSlot;
                lungeWaitTicks = 0;

                selectHotbarSlot(client, quickSlot);
                setStatus("LUNGE: CHARGING ON QUICK SLOT");
                return true;
            }

            if (pendingReturnSlot != -1) {
                setStatus("WAITING FOR WEAPON RETURN");
                return true;
            }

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

            selectHotbarSlot(client, targetSlot);
            setStatus("SWAPPED TO " + (isMace(inventory.getItem(targetSlot)) ? "MACE" : "SPEAR"));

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
                clearPendingLunge();
                return;
            }

            while (toggleKey.consumeClick()) {
                enabled = !enabled;
                setStatus(enabled ? "SWAP ENABLED" : "SWAP DISABLED");
                if (!enabled) {
                    cancelLunge(client, "LUNGE CANCELLED");
                }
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

            tickLunge(client);
            tickNormalReturn(client);

            if (lastStatusTicks > 0) {
                lastStatusTicks--;
            }
        });
    }

    private static void tickLunge(Minecraft client) {
        if (!pendingLunge || client.player == null) {
            return;
        }

        Inventory inventory = client.player.getInventory();

        // Respect manual hotbar scrolling instead of fighting the player's input.
        if (inventory.getSelectedSlot() != lungeQuickSlot) {
            clearPendingLunge();
            setStatus("LUNGE CANCELLED - SLOT CHANGED");
            return;
        }

        lungeWaitTicks++;
        if (lungeWaitTicks >= MAX_LUNGE_WAIT_TICKS) {
            selectHotbarSlot(client, lungeSpearSlot);
            clearPendingLunge();
            setStatus("LUNGE TIMEOUT - TRY AGAIN");
            return;
        }

        if (lungeWaitTicks < MIN_QUICK_SLOT_TICKS
                || client.player.getAttackStrengthScale(0.0F) < 1.0F) {
            return;
        }

        if (lungePhase == LungePhase.CHARGE_BEFORE_JAB) {
            // This is the critical same-tick packet sequence:
            // quick slot already active on the server -> select spear -> native jab
            // -> immediately select quick slot again to refill cooldown quickly.
            selectHotbarSlot(client, lungeSpearSlot);

            if (!invokeNativeStartAttack(client)) {
                // Native attack was temporarily blocked (for example by miss-time).
                // Return to the quick item and retry after its cooldown condition.
                selectHotbarSlot(client, lungeQuickSlot);
                lungeWaitTicks = 0;
                return;
            }

            selectHotbarSlot(client, lungeQuickSlot);
            lungePhase = LungePhase.CHARGE_AFTER_JAB;
            lungeWaitTicks = 0;
            setStatus("LUNGE JAB FIRED - RECHARGING");
            return;
        }

        // The quick slot has recharged. End with the spear selected and ready
        // for the next Alt-click cycle.
        selectHotbarSlot(client, lungeSpearSlot);
        clearPendingLunge();
        setStatus("READY - SPEAR SELECTED");
    }

    private static boolean invokeNativeStartAttack(Minecraft client) {
        try {
            if (nativeStartAttackMethod == null) {
                for (String name : new String[]{"startAttack", "method_1536", "doAttack"}) {
                    try {
                        nativeStartAttackMethod = Minecraft.class.getDeclaredMethod(name);
                        nativeStartAttackMethod.setAccessible(true);
                        break;
                    } catch (NoSuchMethodException ignored) {
                        // Try the next name for mappings used by this runtime.
                    }
                }
            }

            if (nativeStartAttackMethod == null) {
                setStatus("LUNGE ERROR - ATTACK METHOD NOT FOUND");
                return false;
            }

            Object result = nativeStartAttackMethod.invoke(client);
            return !(result instanceof Boolean value) || value;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            setStatus("LUNGE ERROR - SEE LOG");
            return false;
        }
    }

    private static void tickNormalReturn(Minecraft client) {
        if (pendingReturnSlot == -1 || pendingLunge) {
            return;
        }

        if (client.player.getInventory().getSelectedSlot() != pendingSwappedSlot) {
            clearPendingReturn();
            setStatus("AUTO-RETURN CANCELLED");
        } else if (returnDelayTicks > 0) {
            returnDelayTicks--;
        } else {
            int slotToRestore = pendingReturnSlot;
            selectHotbarSlot(client, slotToRestore);
            clearPendingReturn();
            setStatus("RETURNED TO ORIGINAL WEAPON");
        }
    }

    private static void cancelLunge(Minecraft client, String message) {
        if (!pendingLunge) {
            return;
        }
        if (client.player != null
                && client.player.getInventory().getSelectedSlot() == lungeQuickSlot) {
            selectHotbarSlot(client, lungeSpearSlot);
        }
        clearPendingLunge();
        setStatus(message);
    }

    private static void selectHotbarSlot(Minecraft client, int slot) {
        if (client.player == null || slot < 0 || slot > 8) {
            return;
        }
        client.player.getInventory().setSelectedSlot(slot);
        if (client.getConnection() != null) {
            client.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
        }
    }

    private static void clearPendingReturn() {
        pendingReturnSlot = -1;
        pendingSwappedSlot = -1;
        returnDelayTicks = 0;
    }

    private static void clearPendingLunge() {
        pendingLunge = false;
        lungePhase = LungePhase.CHARGE_BEFORE_JAB;
        lungeSpearSlot = -1;
        lungeQuickSlot = -1;
        lungeWaitTicks = 0;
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

        String firstLine = "SWAP " + (enabled ? "ON" : "OFF")
                + " | " + mode.label.toUpperCase()
                + " | RETURN " + (autoReturn ? "ON" : "OFF");
        String secondLine = lastStatusTicks > 0
                ? lastStatus
                : "LUNGE KEY + LMB | K HUD";
        graphics.text(client.font, firstLine, 8, 8, 0xFFFFFFFF, true);
        graphics.text(client.font, secondLine, 8, 19, 0xFFFFFFFF, true);
    }

    private static int findQuickCooldownSlot(Inventory inventory, int currentSlot) {
        // Empty hand first.
        for (int slot = 0; slot < 9; slot++) {
            if (slot != currentSlot && inventory.getItem(slot).isEmpty()) {
                return slot;
            }
        }

        // Food is next: it has no slow weapon attack-speed modifier.
        for (int slot = 0; slot < 9; slot++) {
            if (slot != currentSlot && isQuickCooldownItem(inventory.getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private static boolean isQuickCooldownItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }

        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return switch (path) {
            case "apple", "golden_apple", "enchanted_golden_apple",
                    "bread", "porkchop", "cooked_porkchop",
                    "beef", "cooked_beef", "chicken", "cooked_chicken",
                    "mutton", "cooked_mutton", "rabbit", "cooked_rabbit",
                    "cod", "cooked_cod", "salmon", "cooked_salmon",
                    "tropical_fish", "pufferfish", "potato", "baked_potato",
                    "poisonous_potato", "carrot", "golden_carrot",
                    "beetroot", "beetroot_soup", "mushroom_stew",
                    "rabbit_stew", "suspicious_stew", "melon_slice",
                    "sweet_berries", "glow_berries", "dried_kelp",
                    "chorus_fruit", "rotten_flesh", "spider_eye",
                    "honey_bottle" -> true;
            default -> false;
        };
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
