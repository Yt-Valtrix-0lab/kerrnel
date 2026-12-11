# KernelSU-Next (manager rebuild)

A from-scratch rebuild of the KernelSU-Next root manager app — **all features are real**,
no demo mode.

Package: `com.rifsxd.ksunext` · bundles the real `libksud.so` from KernelSU-Next.

## Build (GitHub Actions)

1. Upload this project's files to a new GitHub repository (keep this structure).
2. The workflow at `.github/workflows/build.yml` builds automatically on push.
3. Open **Actions → Build APK** → download the **KernelSU-Next** artifact.

## Features (all real)

- **Home** — live root detection (`su -c id`), Requirements checker (boot state,
  bootloader lock, debuggable build, su, ksud — read from real system properties),
  real device info, LOG console with real command output
- **Superuser** — root test button, real installed-apps list (tap a row to open the app)
- **Modules** — module list read live from `/data/adb/ksu/modules` (when root is active),
  real enable/disable via the `disable` flag, real install via `ksud module install`
  (file picker), **Module Repo** fetched live from GitHub, **Root Templates** fetched
  live from kernelsu.org, WebUI module scan
- **Settings** — verbose logging, clear data, GitHub link, check for updates, about

Root-dependent features stay honestly disabled until KernelSU is actually active
on the device.

## ROOTNOVA integration

ROOTNOVA's Root Manager list recognizes this package (`com.rifsxd.ksunext`) and finds
`libksud.so` in it — selecting **KernelSU-Next** in ROOTNOVA and tapping **Open manager**
launches this app.

## Credits

- KernelSU-Next by **rifsxd** and contributors (GPL-2.0) — https://github.com/KernelSU-Next/KernelSU-Next
