const { app, BrowserWindow, shell, ipcMain } = require("electron");
const path = require("path");
require("./src/ipc");
const updater = require("./src/updater");

app.setAppUserModelId("com.ghostclient.launcher");
if (!app.requestSingleInstanceLock()) app.quit();

let win;
app.on("second-instance", () => {
  if (win) { if (win.isMinimized()) win.restore(); win.focus(); }
});

app.whenReady().then(() => {
  win = new BrowserWindow({
    width: 1240, height: 800, minWidth: 980, minHeight: 640, show: false, backgroundColor: "#07070f", frame: false,
    title: "Ghost Client", icon: path.join(__dirname, "build", "icon.png"),
    webPreferences: { preload: path.join(__dirname, "preload.js") }
  });
  win.setMenu(null);
  ipcMain.handle("win:ctl", (e, a) => { const w = BrowserWindow.fromWebContents(e.sender); if (!w) return; if (a === "min") w.minimize(); else if (a === "max") { w.isMaximized() ? w.unmaximize() : w.maximize(); } else if (a === "close") w.close(); });
  win.once("ready-to-show", () => win.show());
  win.webContents.setWindowOpenHandler(({ url }) => { shell.openExternal(url); return { action: "deny" }; });
  win.loadFile("index.html");
  updater.init(win);
});
app.on("window-all-closed", () => app.quit());
