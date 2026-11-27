# Spear-Mace Attribute Swap (Fabric 26.3)

Client-side Fabric mod with one-click Spear/Mace swapping, an Alt-click Lunge cooldown swap, and a minimal white-text HUD.

## Controls

| Input | Action |
|---|---|
| G | Toggle normal 1-click Spear/Mace swap |
| H | Cycle Spear -> Mace, Mace -> Spear, Auto Both |
| J | Toggle normal weapon auto-return |
| K | Show / hide the minimal HUD |
| **Alt + left-click while holding a Spear** | **Lunge cooldown swap; starts and ends with the Spear selected** |

## Lunge cooldown swap

Keep the Spear selected and put an empty hotbar slot or a fast-cooldown item in another hotbar slot. Good options include bread, cooked porkchop, golden carrot, wind charge, or ender pearl. Avoid swords, axes, maces, pickaxes, or other weapons with slow attack speed.

When you press **Alt + left-click** while holding the Spear, the mod:
1. Temporarily selects the empty/food/utility slot so the attack cooldown is charged using its faster/default attack speed.
2. Waits until the cooldown is fully charged.
3. Selects the Spear and invokes Minecraft's native spear jab/Lunge action.
4. Leaves the Spear selected.

You start with the Spear and finish with the Spear. The action is queued from one Alt + left-click; you do not need to manually switch slots or keep Alt held while it charges. The Spear must have the Lunge enchantment and the player must meet the normal Lunge conditions (enough hunger, not in water, not riding, and not gliding with an Elytra). Server-side anti-cheat or custom combat rules may block inventory-swap techniques.

## Standard Spear/Mace swap

Put both a Spear and a Mace in the hotbar. In Auto Both mode, left-click an entity while holding either weapon. The mod changes to the matching weapon before vanilla processes the attack.

## HUD

The HUD is two tiny lines of white text with no background. It shows swap/mode/return state and the last Lunge status. Press K to hide/show it. F1 also hides it with the normal game HUD.

## Build

GitHub Actions builds the mod automatically after each push. Open the Actions tab, select the latest successful **Build Fabric Mod (26.3)** run, and download the `spear-mace-swap-26.3-fabric` artifact. Extract the ZIP and put the main mod `.jar` (not the sources jar) into `.minecraft/mods` alongside Fabric Loader and Fabric API for Minecraft 26.3.
