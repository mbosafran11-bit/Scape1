# SCape Mod — Minecraft 26.2 (Fabric)

Zero-overhead, client-side custom cape manager for **Minecraft 26.2** on **Fabric Loader** (Java 25).

## Features
- **Client-Side Only & Zero FPS Impact**: No network packets, no background polling, and 0 per-frame heap allocations during gameplay. Only the equipped cape texture is held in GPU memory.
- **Automatic Format Detection & LabyMod → Elytra Conversion**:
  - **LabyMod (`laby.net` 22:17 format, e.g. `352×272`, `176×136`, `22×17`)**: Automatically converts the cape into a unified `64×32` scaled sheet with matching Elytra wings generated from your cape design.
  - **SkinMC (`64×32` / HD 2:1)**: Preserves native cape and Elytra wings pixel-for-pixel.
  - **Original Minecraft (`64×32` / HD 2:1)**: Supports official cape layouts and synthesizes Elytra wings if missing.
  - **Custom PNGs**: Automatically wraps portrait or square images onto the cape and Elytra.
- **Clean In-Game UI**:
  - Click the transparent **SCape** cape icon button on the **Title Screen** (next to Minecraft Realms), **Pause Menu**, or **Skin Customization** screen — rendered cleanly with no black background box.
  - Preview your **Cape** (animated), **Auto-Converted Elytra**, or **Unified Texture Sheet**, and **Add**, **Equip**, **Unequip**, or **Remove** capes directly in-game via file picker or drag-and-drop.

## Compile on GitHub (Automatic)
1. Push this folder (`scape-mod`) to a GitHub repository.
2. Open the **Actions** tab on GitHub — the included `.github/workflows/build.yml` workflow automatically sets up **Java 25** and **Gradle 9.5.1** and compiles `build/libs/scape-mod-1.0.0+26.2.jar`.
3. Download the compiled `.jar` from the workflow **Artifacts** (or create a tag like `v1.0.0` to publish a GitHub Release automatically).

## Local Build
Requires **JDK 25** and **Gradle 9.5.1+**:
```bash
gradle build
```
Output JAR will be in `build/libs/`.
