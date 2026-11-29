const { app, BrowserWindow, shell } = require("electron");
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
    width: 1200, height: 780, minWidth: 980, minHeight: 640, show: false, backgroundColor: "#07070f",
    title: "Ghost Client", icon: path.join(__dirname, "build", "icon.png"),
    webPreferences: { preload: path.join(__dirname, "preload.js") }
  });
  win.setMenu(null);
  win.once("ready-to-show", () => win.show());
  win.webContents.setWindowOpenHandler(({ url }) => { shell.openExternal(url); return { action: "deny" }; });
  win.loadFile("index.html");
  updater.init(win);
});
app.on("window-all-closed", () => app.quit());
