const fs = require("fs");
const path = require("path");
const crypto = require("crypto");
const { paths } = require("./util");

let data;
const file = () => path.join(paths.base(), "ghost.json");

function load() {
  if (data) return data;
  try { data = JSON.parse(fs.readFileSync(file(), "utf8")); } catch { data = {}; }
  data.accounts ??= [];
  data.profiles ??= [];
  data.history ??= [];
  data.loaderIds ??= {};
  data.active ??= null;
  data.activeProfile ??= null;
  if (!data.profiles.length) {
    const p = newProfile({ name: "Principal", version: "1.21.4", loader: "fabric" });
    data.profiles.push(p);
    data.activeProfile = p.id;
  }
  if (!data.profiles.find(p => p.id === data.activeProfile)) data.activeProfile = data.profiles[0].id;
  return data;
}

function save() {
  fs.mkdirSync(paths.base(), { recursive: true });
  const tmp = file() + ".tmp";
  fs.writeFileSync(tmp, JSON.stringify(data, null, 2));
  fs.renameSync(tmp, file()); // escritura atómica: evita config corrupta
}

function newProfile(o) {
  const id = crypto.randomUUID().slice(0, 8);
  return {
    id, name: o.name || "Perfil", version: o.version, loader: o.loader || "vanilla",
    ram: o.ram || 4, javaPath: o.javaPath || "", jvmArgs: o.jvmArgs || "",
    width: o.width || 1280, height: o.height || 720, fullscreen: !!o.fullscreen,
    ghostClient: o.ghostClient !== false,
    dir: path.join(paths.instances(), id)
  };
}

module.exports = { load, save, newProfile };
