# Spear-Mace Attribute Swap (Fabric 26.3)

A lightweight, client-side Fabric mod for **Minecraft 26.3** that performs a **1-click hotbar swap** between a Spear and a Mace when you attack an entity. A compact status HUD shows the current settings.

## Controls (Options -> Controls -> Key Binds)

| Key | Action | Default |
|---|---|---|
| **G** | Toggle 1-Click Swap ON / OFF | ON |
| **H** | Cycle mode: Spear -> Mace, Mace -> Spear, Auto Both | Spear -> Mace |
| **J** | Toggle auto-return to the original hotbar slot | ON |
| **K** | Show / hide the status HUD (does not disable swapping) | SHOW |

All keys can be rebound in Minecraft's Controls menu.

## Status HUD

The HUD appears in the top-left corner. Its dark background is semi-transparent, so the game remains visible behind it. It shows:

- **1-Click Swap:** ON or OFF
- **Mode:** the currently selected swap direction
- **Auto-Return:** ON or OFF

Press **K** to hide or show the status panel. The panel also follows Minecraft's normal F1 HUD visibility setting.

## How to Use In-Game

1. Put a Spear and a Mace anywhere in your **hotbar (slots 1-9)**.
2. Hold your Spear and left-click a mob or player.
3. The mod switches to the Mace for the attack, then returns to the Spear on the next tick when Auto-Return is ON.
4. Press **H** to change the direction or use **Auto Both** to swap in either direction.

## Build

GitHub Actions builds the mod automatically after each push. Open the **Actions** tab, choose the latest successful **Build Fabric Mod (26.3)** run, and download the `spear-mace-swap-26.3-fabric` artifact. Extract the ZIP and put the main mod `.jar` (not the sources jar) into your `.minecraft/mods/` folder with Fabric Loader and Fabric API for Minecraft 26.3.
