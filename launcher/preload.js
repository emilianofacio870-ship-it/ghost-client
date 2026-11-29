const { contextBridge, ipcRenderer } = require("electron");
contextBridge.exposeInMainWorld("api", {
  invoke: (ch, args) => ipcRenderer.invoke(ch, args),
  on: (ch, cb) => ipcRenderer.on(ch, (_e, m) => cb(m))
});
