package com.opsurvivalx.spearmaceswap;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Client-side Fabric mod for Minecraft 26.3 that automates Spear <-> Mace attribute swapping in 1 click.
 *
 * How it works:
 * When you left-click an entity while holding a Spear (or Mace, depending on mode),
 * AttackEntityCallback runs right before MultiPlayerGameMode#attack sends
 * ServerboundSetCarriedItemPacket and ServerboundInteractPacket in the same tick.
 * Switching the hotbar slot here lets the server retain the first weapon's AttributeMap
 * (reach / attack speed) while applying the swapped weapon's enchantments and smash bonus.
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

    private static boolean enabled = true;
    private static boolean autoReturn = true;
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

        // 1-click same-tick attribute swap when left-clicking an entity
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

        // Handle keybind toggles and 1-tick auto-return back to original weapon
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) {
                pendingReturnSlot = -1;
                returnDelayTicks = 0;
                return;
            }

            while (toggleKey.consumeClick()) {
                enabled = !enabled;
                showStatus(client, "Attribute Swap: " + (enabled ? "ON (" + mode.label + ")" : "OFF"),
                        enabled ? ChatFormatting.GREEN : ChatFormatting.RED);
            }

            while (modeKey.consumeClick()) {
                mode = mode.next();
                showStatus(client, "Swap Mode: " + mode.label, ChatFormatting.AQUA);
            }

            while (autoReturnKey.consumeClick()) {
                autoReturn = !autoReturn;
                showStatus(client, "Auto-Return Slot: " + (autoReturn ? "ON" : "OFF"),
                        autoReturn ? ChatFormatting.YELLOW : ChatFormatting.GRAY);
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

    private static void showStatus(Minecraft client, String message, ChatFormatting color) {
        client.player.displayClientMessage(Component.literal(message).withStyle(color), true);
    }
}
