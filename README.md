# Spear-Mace Attribute Swap (Fabric 26.3)

Client-side Fabric mod with Spear/Mace attribute swapping, an Alt-click Spear Lunge cooldown sequence, and a minimal white-text HUD.

## Controls

| Input | Action |
|---|---|
| G | Toggle normal 1-click Spear/Mace swap |
| H | Cycle Spear -> Mace, Mace -> Spear, Auto Both |
| J | Toggle normal weapon auto-return |
| K | Show / hide the minimal HUD |
| **Alt + left-click while holding a Spear** | **Run the Lunge cooldown sequence** |

## Alt + left-click Lunge sequence

Start with the Spear selected. Put an empty hotbar slot or a food item (for example bread or porkchop) in another hotbar slot.

1. Alt + left-click while holding the Spear.
2. The mod switches to the empty/food slot and waits for its faster attack cooldown to charge.
3. It briefly selects the Spear and invokes Minecraft's native spear jab.
4. It switches back to the empty/food slot in the same tick to refill the cooldown quickly.
5. Once recharged, it restores the Spear and leaves it selected.

So the action starts and finishes with the Spear selected. You only need one Alt + left-click; the mod handles the swaps and waiting. The Spear must have the Lunge enchantment, and normal Lunge conditions still apply. Server anti-cheat or custom combat rules may block attribute-swap techniques.

## Standard Spear/Mace swap

Put both a Spear and a Mace in the hotbar. In Auto Both mode, left-click an entity while holding either weapon. The mod changes to the matching weapon before vanilla sends the attack.

## HUD

The HUD is two tiny lines of white text with no background. It shows swap/mode/return state and the current Lunge status. Press K to hide/show it. F1 also hides it with the normal game HUD.

## Build

GitHub Actions builds the mod automatically after each push. Open the Actions tab, select the latest successful **Build Fabric Mod (26.3)** run, and download the `spear-mace-swap-26.3-fabric` artifact. Extract the ZIP and put the main mod `.jar` (not the sources jar) into `.minecraft/mods` alongside Fabric Loader and Fabric API for Minecraft 26.3.
