# RbxFPS

Small Android app that writes a FFlag override for Roblox's FPS cap to `ClientAppSettings.json`.
Works through [**Shizuku**](https://github.com/RikkaApps/Shizuku) or **Root**.

## Usage
1. Install the APK.
2. Pick [**Shizuku**](https://github.com/RikkaApps/Shizuku) or **Root**. Root also writes the file inside Roblox's own data.
3. Choose an FPS, tap **Apply**. Roblox is force-closed so it re-reads the file.
4. **Status** shows the files. **Remove** reverts.
5. **Mark Roblox as game** sets Android's game category hint so Samsung Game Booster lists Roblox.

## Notes
- Roblox only honours FFlags on its own allowlist and can lock the FPS cap from its servers.
  This may stop working without notice.
- Modifying the Roblox client can conflict with Roblox's Terms of Use. Use at your own risk.
  This project is not affiliated with Roblox.
