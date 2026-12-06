# CloakCraft — Fabric 1.21.11 Custom Capes & Elytras Mod

A strictly **client-side** Minecraft Java Edition **Fabric mod** for **Minecraft 1.21.11** (**Fabric Loader 0.20.1**, **Official Mojang mappings**). Works on singleplayer worlds and any multiplayer server without server-side installation.

> No website is included — this is a pure Java/Gradle Fabric mod project.

## Features

- **Custom Cape & Elytra Upload (`PNG` & `GIF`)**:
  - Standard `64×32` and HD `2:1` PNG capes and elytras (up to `4096×2048` 4K).
  - Animated vertical-strip PNGs (standard `width × (width/2 × frames)` format with optional `.mcmeta` frame timing).
  - Animated GIFs with full disposal-mode frame compositing and native delay timings.
  - Auto-padding for legacy/OptiFine cape dimensions (`22×17`, `46×22`) and raw `10×16` portrait cape art.
  - Automatic elytra wing UV generation when an uploaded cape PNG leaves the right-side wing region blank, so mirroring always looks complete.
- **Built-In MoreCosmetics-Style Animated Library**:
  - Ships with **8 multi-frame (`64×384`, 12 frames each)** pixel-art animated capes bundled offline inside the mod jar (*Aurora Borealis*, *Crimson Ember*, *Void Nebula*, *Sakura Drift*, *Ocean Pulse*, *Cyber Matrix*, *Solar Crown*, *Frost Shimmer*) — each sculpted with matching cape **and** elytra wing UVs.
  - Drop additional animated strips or GIFs into `config/cloakcraft/library/` to expand the library offline.
- **Wear Custom Cape & Custom Elytra Together**:
  - **Together (Both):** Renders your custom cape and custom elytra simultaneously with a configurable depth offset (`0.000`–`0.150`) to eliminate Z-fighting.
  - **Smart Swap (Glide):** Shows your cape while walking and reveals your elytra wings the moment you glide.
  - **Vanilla Replace:** Hides your cape while wearing an elytra while still applying your custom elytra or mirrored cape.
- **Independent or Mirrored Elytra Textures**:
  - Equip separate custom textures for your cape and your elytra, or toggle **Mirror Cape → Elytra** (with synchronized animation playback).
- **Native In-Game Wardrobe & Live 3D Preview**:
  - Open anytime by pressing **`M`** (remappable in Controls), via **Mod Menu (v17.0.0+)**, or from **Options → Skin Customization → Custom Capes & Elytras...**
  - Drag to rotate your player **360°**, toggle front/back flip, preview with/without elytra (even without one equipped in survival), preview idle vs. gliding pose, and pause/resume animations.
  - Upload using the async native OS file picker (`+ Upload PNG/GIF`), **drag & drop** files directly onto the Minecraft window, or click **Folder** to drop files into `config/cloakcraft/`.

## Target Versions

| Component | Version |
| :--- | :--- |
| Minecraft | `1.21.11` |
| Fabric Loader | `0.20.1` |
| Fabric API | `0.141.7+1.21.11` |
| Fabric Loom | `1.14.10` |
| Mappings | Official Mojang Mappings |
| Java | `21` |
| Gradle | `9.2.1` |
| Mod Menu *(optional)* | `17.0.0` |

## Building the `.jar`

### Option A — Local Build (JDK 21 + Gradle 9.2.1)

```bash
gradle build
```

*(If you prefer the Gradle wrapper, run `gradle wrapper --gradle-version 9.2.1` once, then `./gradlew build` on Linux/macOS or `gradlew.bat build` on Windows.)*

Your compiled mod JAR will be output to:

```
build/libs/cloakcraft-1.0.0+mc1.21.11.jar
```

Drop that `.jar` (alongside **Fabric API** for `1.21.11`, and optionally **Mod Menu** `17.0.0`) into your `.minecraft/mods/` folder.

### Option B — Automatic Cloud Build (GitHub Actions)

1. Push this project to a GitHub repository.
2. Open the **Actions** tab and wait for **Build CloakCraft (Fabric 1.21.11)** to finish (or click **Run workflow**).
3. Download the **`cloakcraft-fabric-1.21.11`** artifact and place the `.jar` in `.minecraft/mods/`.

### Option C — IntelliJ IDEA

1. Install JDK 21 (e.g. Eclipse Temurin 21).
2. Open `build.gradle` as a project in IntelliJ IDEA.
3. Wait for Gradle import to finish, then run the **`build`** task (or **`runClient`** to test straight from the IDE).

## Local Storage Folders (Created Automatically)

- `config/cloakcraft/config.json` — Saved settings, wear mode, active cape/elytra IDs, and favorites
- `config/cloakcraft/capes/` — Your uploaded static & animated cape `.png` / `.gif` files (plus optional `.png.mcmeta`)
- `config/cloakcraft/elytras/` — Your uploaded independent elytra `.png` / `.gif` files
- `config/cloakcraft/library/` — Optional extra user-supplied animated library textures

## License

MIT License — see `LICENSE`.
