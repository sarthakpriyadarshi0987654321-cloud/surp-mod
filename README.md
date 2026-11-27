# Spear-Mace Attribute Swap (Fabric 26.3)

A lightweight, client-side Fabric mod for **Minecraft 26.3** that performs a **1-click same-tick attribute swap** between a **Spear** and a **Mace** when you attack an entity.

## Controls (Rebindable in Options -> Controls -> Key Binds)

| Key | Action | Default |
|---|---|---|
| **G** | Toggle 1-Click Swap ON / OFF | ON |
| **H** | Cycle Mode (`Spear -> Mace`, `Mace -> Spear`, `Auto Both`) | `Spear -> Mace` |
| **J** | Toggle Auto-Return back to original slot after 1 tick | ON |

## How to Use In-Game

1. Put any **Spear** (Wooden, Stone, Copper, Iron, Golden, Diamond, or Netherite) and a **Mace** anywhere in your **hotbar (slots 1-9)**.
2. Hold your **Spear** and **Left-Click** a mob or player once.
3. The mod switches to your **Mace** in the same tick as the attack packet, then automatically returns to your **Spear** on the next tick.

## How to Compile the `.jar` for Free (No Local Setup Needed)

Because this project includes a GitHub Actions workflow (`.github/workflows/build.yml`), GitHub can build the `.jar` in the cloud without slowing down your PC:

1. Create a free repository on [GitHub](https://github.com/new) and upload all files from this ZIP (keeping the folder structure, including `.github/workflows/build.yml`).
2. Open the **Actions** tab in your repository and click the running **Build Fabric Mod (26.3)** workflow.
3. Once it turns green (~1-2 minutes), download the **`spear-mace-swap-26.3-fabric`** artifact at the bottom of the run page.
4. Unzip it and drop `spear-mace-swap-1.0.0+26.3.jar` (not the `-sources` jar) into your `.minecraft/mods/` folder alongside **Fabric Loader 0.19.5+** and **Fabric API 26.3**.

### Building Locally (Optional)

If you have **JDK 25** and **Gradle 9.7+** installed:
```bash
gradle build
```
Your compiled mod will be in `build/libs/spear-mace-swap-1.0.0+26.3.jar`.
