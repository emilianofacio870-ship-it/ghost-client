# Servidor de cosméticos de Ghost Client

Permite que los usuarios de Ghost Client se vean entre sí sus cosméticos (los jugadores sin Ghost Client no ven nada) y que aparezca el fantasma junto a su nombre en la lista Tab.

## Cómo funciona (seguridad)
1. El cliente pide un `serverId`, hace `joinServer` con su sesión de Minecraft y el servidor lo comprueba con Mojang (`hasJoined`). Nadie puede hacerse pasar por otro jugador.
2. Cada `serverId` se usa una sola vez y caduca en 60 s.
3. Todo lo que se guarda se limpia (ids, colores, rangos). Límite de peticiones y de tamaño.
4. No se guardan contraseñas, tokens de Minecraft ni IPs; solo UUID, nombre y cosméticos equipados.

## Desplegar gratis (Render)
1. Sube esta carpeta (`server`) a tu repositorio de GitHub.
2. En render.com: **New > Web Service**, elige tu repositorio, **Root Directory: `server`**, Runtime **Docker**, plan Free.
3. Variable de entorno: `TRUST_PROXY=1`.
4. Cuando termine tendrás una URL como `https://ghost-cosmetics.onrender.com`. Ponla en `launcher/app-config.json` → `"cosmeticsServer"`.

(Sirve cualquier hosting con Node 18+: Railway, Fly.io, un VPS...). Probar en local: `node test.js`.
En el plan gratis de Render el servidor se duerme tras 15 min sin uso; el primer jugador tarda ~30 s en conectarse.
