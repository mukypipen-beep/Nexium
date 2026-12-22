# Nexium 26.2 — clean Fabric template

This is an isolated, minimal client-side Fabric mod project for Minecraft 26.2.
It does not modify the existing Nexium project at the repository root.

## Requirements
- JDK 25
- Git
- Internet access for Gradle dependency resolution

## Build
From the repository root, run:

```powershell
.gradlew.bat -p .\projects\nexium-26.2-template build
```

The JAR will be created in `projects/nexium-26.2-template/build/libs/`.

## Initial state
- Minecraft: 26.2
- Fabric Loader: 0.19.3
- Fabric API: 0.161.0+26.2
- Fabric Loom: 1.17-SNAPSHOT
- Java: 25
- Mod ID: `nexium_template`

No gameplay features have been added yet. This folder is intentionally separate from the existing mod.
