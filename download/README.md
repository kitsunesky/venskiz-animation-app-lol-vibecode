# Venskiz Downloads

This folder holds the distributable builds and HTML5 stage exports for **Venskiz** (original 2D vector animation studio).

## Files

- **`Venskiz.apk`** — Android APK built from `:app:assembleDebug` (ready to install).
- **`venskiz-alpine-bounce.html`** — Self-contained HTML5 `<canvas>` 2D vector animation exported from Venskiz with keyframe tweening, easing, and visual filters (`FROST`, `GLOW`).
- **`index.html`** — Offline download & preview portal for the files in this folder.
- **`Venskiz.exe`** — Native Windows launcher built automatically by GitHub Actions (`.github/workflows/build-downloads.yml`) on `windows-latest` using `desktop-win/VenskizLauncher.cs` with the HTML5 stage embedded directly inside the executable.

## Building `Venskiz.exe` & Refreshing Downloads on GitHub

Push this repository to GitHub on `main` (or trigger **Actions -> Build Downloads -> Run workflow** manually):

1. GitHub builds `Venskiz.apk` on `ubuntu-latest`.
2. GitHub compiles `Venskiz.exe` on `windows-latest` via `.NET Framework 4.x` `csc.exe` (no external dependencies required).
3. GitHub commits the updated binaries into `download/` and attaches `Venskiz.apk`, `Venskiz.exe`, and `venskiz-alpine-bounce.html` to the **`latest`** GitHub Release.
