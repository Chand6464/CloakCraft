# CloakCraft

**Upload and wear custom static, HD, and animated capes & elytras right inside Minecraft — no website, no account linking, and zero server installation required.**

CloakCraft is a lightweight, **100% client-side** Fabric mod. It gives you a sleek in-game wardrobe with a live 360° 3D player preview, built-in cape library, cape-to-elytra mirroring, simultaneous cape + elytra rendering, and automatic support for full official Minecraft cape PNGs with **no cropping needed**.

> **Client-Side Only:** Works in singleplayer and on any multiplayer server (vanilla, Realms, Hypixel, SMPs, etc.). Only you see your custom cosmetics.

---

## Features

### Zero-Crop Official Minecraft Capes
- Drop in any full official Minecraft **`64×32`** (or HD **`2:1`**) cape PNG and CloakCraft automatically detects **both** the cape and the elytra wing textures inside the sheet.
- Automatically equips both together and lists the texture under both **My Capes** and **My Elytras** — no manual cropping required.

### Upload Static, HD & Animated Textures
- **Standard & HD PNGs:** Supports `64×32` and HD `2:1` textures all the way up to **4K (`4096×2048`)**.
- **Animated PNG Strips:** Supports vertical sprite strips (`width × (width/2 × frames)`) with optional sibling `.png.mcmeta` frame timing files.
- **Animated GIFs:** Full GIF decoding with native frame delays and proper frame compositing.
- **Legacy Auto-Padding:** Automatically pads older/OptiFine cape sizes (`22×17`, `46×22`) and raw `10×16` cape art.
- **Auto Wing UV Fill:** If a custom cape PNG has an empty elytra area, CloakCraft generates matching wing textures so mirroring always looks complete.
- **Crisp or Smooth Filtering:** Switch between sharp pixel-art (*Nearest*) and smooth HD (*Linear*) filtering anytime.

### Wear Custom Cape & Elytra Together
Choose from three wear modes with an adjustable **Cape Depth Offset** slider (`0.000`–`0.150`) to eliminate Z-fighting:
- **Together (Both):** Wear your custom cape and custom elytra at the same time.
- **Smart Swap (Glide):** Show your cape while walking and automatically reveal your elytra wings the moment you glide.
- **Vanilla Replace:** Classic Minecraft behavior — hides your cape while wearing an elytra while keeping your custom or mirrored elytra texture.

### Independent or Mirrored Elytras
- Equip a completely separate custom PNG/GIF for your elytra, **or** toggle **Mirror Cape → Elytra** to match your wings to your cape (with synchronized animation playback).

### 9 Built-In Library Capes
Play right out of the box with **9 built-in classic & themed capes** (each with matching official elytra wing textures on `1.21.11`–`26.4.1`):
- *15th Anniversary* · *Aurora Cape* · *Avalanche* · *Cold Shoulder* · *Hero*
- *Pounce Cape* · *Winter Wings* · *Purple Heart* · *Snow Golem*

You can also expand the library by dropping your own static or animated PNG/GIF files into `config/cloakcraft/library/`.

### Sleek In-Game Wardrobe & Live 3D Preview
- **Live 360° 3D Player Preview:** Drag to orbit your character, flip front/back, toggle elytra visibility (even without an elytra equipped in survival), preview idle vs. gliding pose, and pause/resume animations.
- **Easy Uploads:** Click **`+ Upload PNG/GIF`** for your native OS file picker, **drag & drop** files straight onto the Minecraft window, or click **Folder** to manage files manually.
- **Organize Fast:** Search bar, favorites (`★ Saved`), quick **Cape / Wing / Both** hover buttons, double-click to equip both, and two-click safe delete.

---

## How to Use

1. Open the wardrobe in any of three ways:
   - Press **`M`** in-game *(remappable under Controls → CloakCraft)*.
   - Click the **CloakCraft** config button in **Mod Menu**.
   - Go to **Options → Skin Customization → Custom Capes & Elytras...**
2. Click **`+ Upload PNG/GIF`** or **drag & drop** your `.png` / `.gif` file right onto the window.
3. Click any card to equip it — hover a card for quick **Cape / Wing / Both** buttons, or switch to the **Library** tab for the 9 bundled capes.
4. Open the **Settings** tab to customize wear mode, cape depth offset, animation FPS, mirroring, and texture filtering.

*(Optional: bind a key to **Toggle CloakCraft** in Controls to quickly switch custom cosmetics on or off in-game.)*

---

## Installation & Requirements

### Modern Minecraft (`1.21.11` – `26.4.1`)
1. Install **Fabric Loader** (`0.20.1` recommended).
2. Download and install **[Fabric API](https://modrinth.com/mod/fabric-api)** *(required)* matching your Minecraft version.
3. Optionally install **[Mod Menu](https://modrinth.com/mod/modmenu)** for quick title-screen access.
4. Drop the matching **CloakCraft** `.jar` into your `.minecraft/mods/` folder.

### Minecraft `1.8.9` *(Cape-Only Editions)*
Choose the JAR matching your `1.8.9` mod loader *(both are cape-only since Minecraft 1.8.9 has no elytra)*:
- **OrnitheMC (`OneClient Prism 1.8.9`, Modrinth Ornithe packs):**
  1. Install **[OrnitheMC](https://ornithemc.net/)** (Fabric Loader `0.18.0+` — already included in *OneClient Prism 1.8.9*).
  2. Download and install **[Ornithe Standard Libraries](https://modrinth.com/mod/osl)** *(required)*.
  3. Optionally install **[Mod Menu Ornithe](https://modrinth.com/mod/modmenu-ornithe)**.
  4. Drop `cloakcraft-1.1.0+mc1.8.9-ornithe.jar` into your `mods/` folder.
- **Legacy Fabric:**
  1. Install **Fabric Loader** via **[Legacy Fabric](https://legacyfabric.net/)**.
  2. Download and install **[Legacy Fabric API](https://modrinth.com/mod/legacy-fabric-api)** *(required)*.
  3. Drop `cloakcraft-1.1.0+mc1.8.9.jar` into your `.minecraft/mods/` folder.

### Supported Minecraft Versions

| Minecraft Version | Mod File | Dependencies | Java Required |
| :--- | :--- | :--- | :--- |
| **1.8.9 (Ornithe)** *(Cape-Only)* | `cloakcraft-1.1.0+mc1.8.9-ornithe.jar` | Fabric Loader `0.18.0+` (Ornithe) + Ornithe Standard Libraries | Java 8+ |
| **1.8.9 (Legacy Fabric)** *(Cape-Only)* | `cloakcraft-1.1.0+mc1.8.9.jar` | Legacy Fabric Loader `0.16.0+` + Legacy Fabric API | Java 8+ |
| **1.21.11** | `cloakcraft-1.1.0+mc1.21.11.jar` | Fabric Loader `0.18.4+` + Fabric API | Java 21 |
| **26.1 – 26.1.2** | `cloakcraft-1.1.0+mc26.1.jar` | Fabric Loader `0.18.4+` + Fabric API | Java 25 |
| **26.2** | `cloakcraft-1.1.0+mc26.2.jar` | Fabric Loader `0.19.3+` + Fabric API | Java 25 |
| **26.3** | `cloakcraft-1.1.0+mc26.3.jar` | Fabric Loader `0.19.5+` + Fabric API | Java 25 |
| **26.4** | `cloakcraft-1.1.0+mc26.4.jar` | Fabric Loader `0.20.0+` + Fabric API | Java 25 |
| **26.4.1** | `cloakcraft-1.1.0+mc26.4.1.jar` | Fabric Loader `0.20.0+` + Fabric API | Java 25 |

---

## FAQ

**Can other players see my cape or elytra on multiplayer servers?**
No — CloakCraft is strictly client-side so it works privately on every server without requiring server plugins or accounts.

**Where are my uploaded files stored?**
Everything is saved locally inside your Minecraft folder:
- `config/cloakcraft/capes/` — Uploaded capes & combined cape+elytra sheets
- `config/cloakcraft/elytras/` — Uploaded custom elytras *(1.21.11 – 26.x)*
- `config/cloakcraft/library/` — Extra custom library textures
- `config/cloakcraft/config.json` — Saved settings, wear mode, active selections, and favorites

**Is it compatible with cape physics mods like Wavey Capes?**
Yes — CloakCraft overrides your local player skin's cape and elytra assets cleanly rather than replacing the whole player renderer.

**Can I customize animation speed for PNG strips?**
Yes! Either adjust the **Anim Speed** slider in Settings or place a standard `<filename>.png.mcmeta` file beside your strip PNG (CloakCraft copies it automatically on import).

---

<details>
<summary><strong>Building from Source (Developers)</strong></summary>

Source code is hosted on [GitHub](https://github.com/Chand6464/CloakCraft). Every push to `main` runs a GitHub Actions matrix that builds all eight version JARs into the `cloakcraft-all-versions` artifact.

```bash
# Minecraft 1.8.9 Legacy Fabric (JDK 21 compiling to Java 8 + Gradle 9.4.0)
gradle -Ptarget=1.8.9 build

# Minecraft 1.8.9 Ornithe Gen2 (JDK 25 compiling to Java 8 + Gradle 9.9.0)
gradle -Ptarget=1.8.9-ornithe build

# Minecraft 1.21.11 (JDK 21 + Gradle 9.2.1)
gradle build

# Minecraft 26.1 – 26.4.1 (JDK 25 + Gradle 9.9.0)
gradle -Ptarget=26.1 build
gradle -Ptarget=26.2 build
gradle -Ptarget=26.3 build
gradle -Ptarget=26.4 build
gradle -Ptarget=26.4.1 build
```

</details>

---

**License:** [MIT](LICENSE) · **Source:** [GitHub](https://github.com/Chand6464/CloakCraft)
