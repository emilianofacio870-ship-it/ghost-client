const { app, ipcMain } = require("electron");
let autoUpdater = null;

function init(win) {
  ipcMain.handle("update:install", () => { if (autoUpdater) autoUpdater.quitAndInstall(); });
  ipcMain.handle("update:check", async () => {
    if (!autoUpdater) return "dev";
    await autoUpdater.checkForUpdates();
    return "ok";
  });
  if (!app.isPackaged) return; // solo en la app instalada

  ({ autoUpdater } = require("electron-updater"));
  autoUpdater.autoDownload = true;
  autoUpdater.autoInstallOnAppQuit = true;
  const send = (state, extra = {}) => win.webContents.send("update", { state, ...extra });
  autoUpdater.on("update-available", i => send("available", { version: i.version }));
  autoUpdater.on("download-progress", p => send("progress", { pct: Math.round(p.percent) }));
  autoUpdater.on("update-downloaded", i => send("downloaded", { version: i.version }));
  autoUpdater.on("update-not-available", () => send("latest"));
  autoUpdater.on("error", e => send("error", { message: String(e && e.message || e) }));
  const check = () => autoUpdater.checkForUpdates().catch(() => {});
  setTimeout(check, 5000);
  setInterval(check, 4 * 3600 * 1000);
}

module.exports = { init };
