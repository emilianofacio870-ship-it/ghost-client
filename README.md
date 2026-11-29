# GHOST CLIENT

```
ghost-client/
├─ launcher/   App de escritorio (Electron): login, versiones, perfiles, mods, JUGAR, auto-update
├─ mod/        Mod dentro del juego (Fabric 1.21.4): HUD, módulos, editor, perfiles
└─ .github/workflows/release.yml   Compila el mod y los instaladores automáticamente
```

## Publicar instaladores (recomendado, no necesitas Windows ni Mac)
1. Crea un repo en GitHub y sube esta carpeta.
2. En `launcher/package.json` cambia `"owner": "TU_USUARIO"` por tu usuario de GitHub.
3. `git tag v1.2.0 && git push --tags`
4. GitHub Actions compila todo. En **Releases** aparecen:
   - Windows 10/11: `Ghost Client Setup 1.2.0.exe` (instala solo, acceso directo en escritorio, desinstalador)
   - macOS: `.dmg`   ·   Linux: `.AppImage` y `.deb`
5. Comparte el enlace. Los usuarios reciben las actualizaciones solos: sube un tag nuevo (v1.2.1...) y la app lo detecta.

## Página web de descarga (como Feather)
`docs/index.html` es la página. Para publicarla gratis:
1. En `docs/index.html` cambia `TU_USUARIO/ghost-client` por tu usuario/repositorio.
2. GitHub > tu repo > **Settings > Pages** > Branch: `main`, carpeta `/docs` > Save.
3. Tu página queda en `https://TU_USUARIO.github.io/ghost-client/`. El botón descarga siempre el último instalador.

## Probar en local
```
cd mod && gradle build            # genera mod/build/libs/ghostclient-2.0.0.jar
cp mod/build/libs/ghostclient-2.0.0.jar launcher/resources/mod/ghostclient-1.21.4.jar
cd launcher && npm install && npm start
npm run dist:win                  # instalador (ejecútalo en Windows)
```

## Qué hace el usuario final
Instalar -> abrir -> bienvenida -> login Microsoft -> elegir versión -> JUGAR.
La app descarga sola: Java correcto, Minecraft, Fabric, Fabric API y el mod Ghost Client.

## Actualizar el mod sin sacar nueva versión del launcher (opcional)
Pon en `launcher/app-config.json` la URL de un `components.json` alojado por ti:
```json
{ "mods": { "1.21.4": { "version": "2.1.0", "url": "https://.../ghostclient-1.21.4.jar", "sha1": "..." } } }
```
El launcher lo descarga, verifica el checksum y lo usa. Así también añades jars de otras versiones de Minecraft.

## Limitaciones actuales
- Ghost Client (mod) solo existe para 1.21.4. En otras versiones el juego inicia sin él (con Fabric/Forge y tus mods de Modrinth).
- Sin certificado de firma, Windows muestra SmartScreen ("Windows protegió tu PC") y macOS bloquea la app.
- Para que otras personas inicien sesión Microsoft, ver nota de la cuenta de Azure abajo.

## Login Microsoft para uso público
Para distribuir públicamente debes registrar tu propia aplicación en Azure y solicitar a Mojang acceso a la API de Minecraft. Hasta tener esa aprobación el login puede fallar para otros usuarios.
