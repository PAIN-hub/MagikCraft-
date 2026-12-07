# MagikCraft 3D

Stylized Anime / Arcane 3D Action RPG for Android, built with **Godot 4.7 (Mobile Renderer + AgX)** and **Blender 3D `.glb` assets**, compiled automatically via **GitHub Actions**.

## Features
- **CODM BR-Style Camera:** Smooth 3rd-person over-the-shoulder orbit camera with `SpringArm3D` wall avoidance, touch-drag look, dynamic dash FOV, and instant **TPP / FPP** view toggle.
- **Locomotion & Combat:** Virtual touch joystick, Jump, **Instant Blink-Step Dash** (afterimages + arcane rings + i-frames), and **Normal 3-Hit Melee Combos** (zero mana cost).
- **Tap vs. Hold Watch-Only Hand-Sign Casting:** Tap Cast for quick spells, or **Hold Cast** to trigger a cinematic anime close-up where your mage weaves **hand-signs** before unleashing a supercharged spell.
- **9 Spells & Rank Progression:** Start with **Fire** & **Frost** free at Rank 1; grind XP from foes, destructibles, and challenges to rank up, scale magic power, and unlock **Wind**, **Growth**, **Tornado**, **Explosion**, **Time** (stasis & rewind ruins), **Cleave**, and **Singularity**.
- **Artifacts & Staff Styling:** Equip and customize the **Arcane Staff** (*Apprentice Ash*, *Gilded Astral*, *Crimson Void*, *Emerald Sage*), or unlock the **Arcane Runeblade Sword** and **Astral Halberd Spear**.
- **3 Stylized 3D Maps & 4 Challenges:** *Sunlit Arcane Hamlet*, *Shattered Sky Ruins*, and *Obsidian Citadel* — with *Free Arcane Arena*, *Wave Survival*, *Destruction Trial*, and the multi-phase **Boss Malakor** duel (with cinematic intro & slow-mo finisher).

## Building the Android APK
Every push to `main` automatically runs `.github/workflows/build-android.yml`, validates the Godot 4.7 project headlessly, and publishes **`MagikCraft3D-Android-APK`** under the repository's **Actions** tab.
