# Spear-Mace Attribute Swap (Fabric 26.3)

Client-side Fabric mod with same-tick Spear/Mace swapping, a Lunge cooldown-swap shortcut, and a minimal status HUD.

## Controls

| Input | Action |
|---|---|
| G | Toggle 1-click Spear/Mace swap |
| H | Cycle Spear -> Mace, Mace -> Spear, Auto Both |
| J | Toggle normal auto-return |
| K | Show / hide the HUD |
| **Hold Alt + left-click while holding a Spear** | **Lunge cooldown swap** |

## Lunge cooldown swap

While holding a Spear, hold **Alt** and left-click an entity. The mod selects an empty hotbar slot first; if none is available, it uses a food slot (for example bread or porkchop). It sends that selected-slot packet before vanilla processes the attack, then automatically returns to the Spear after one tick so the next Alt-click can be used.

This is a cooldown/attribute-swap technique for the Java spear's Lunge jab. It does not create a dash by itself: the Spear must have the **Lunge** enchantment, the jab must be valid, and normal Lunge conditions (including enough hunger and not being in water or flying with an Elytra) still apply. Server anti-cheat or server-side combat changes may reject or alter swap techniques.

The HUD is intentionally tiny: two lines of white text with no background. Press K to hide/show it. F1 also hides it with the normal game HUD.

## Standard Spear/Mace swap

Put both a Spear and Mace in the hotbar. In Auto Both mode, left-click an entity while holding either weapon. The mod changes to the matching weapon before vanilla sends the attack.

## Build

GitHub Actions builds the mod automatically after each push. Open the Actions tab, select the latest successful **Build Fabric Mod (26.3)** run, and download the `spear-mace-swap-26.3-fabric` artifact. Extract the ZIP and put the main mod `.jar` (not the sources jar) into `.minecraft/mods` alongside Fabric Loader and Fabric API for Minecraft 26.3.
