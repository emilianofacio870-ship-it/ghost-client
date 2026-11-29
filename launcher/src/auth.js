const { Auth } = require("msmc");
const store = require("./store");

async function add() {
  const xbox = await new Auth("select_account").launch("electron");
  const mc = await xbox.getMinecraft();
  const s = store.load();
  const acc = { id: mc.profile.id, name: mc.profile.name, token: xbox.save() };
  const i = s.accounts.findIndex(a => a.id === acc.id);
  if (i >= 0) s.accounts[i] = acc; else s.accounts.push(acc);
  s.active = acc.id;
  store.save();
  return acc.name;
}

async function getMclc(acc) {
  const xbox = await new Auth("select_account").refresh(acc.token);
  const mc = await xbox.getMinecraft();
  acc.token = xbox.save();
  store.save();
  return mc.mclc();
}

module.exports = { add, getMclc };
