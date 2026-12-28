# PrankControl – Client-only Fabric 1.21.x

Dieses Projekt enthält drei getrennte Komponenten:

1. **Fabric-Client-Mod**: wird ausschließlich im Minecraft-Client installiert. Sie hat keinen `main`-Einstiegspunkt, keine Server-Befehle und keine Minecraft-Server-Payloads.
2. **Relay-Dienst**: ein separater kleiner Node.js-WebSocket-Dienst. Er ist *nicht* der Minecraft-Server und kann auf einem eigenen PC/VPS laufen.
3. **PrankControl Windows-GUI**: listet die zustimmenden, verbundenen Clients auf und sendet nur die erlaubten Anzeige-Aktionen.

## Zustimmung und Sicherheit

- Beim ersten Start fragt die Mod den Spieler ausdrücklich, ob er die Verbindung aktivieren möchte.
- Nach Zustimmung verbindet sie sich bei jedem Spielstart automatisch mit dem angegebenen Relay.
- Taste **P** öffnet die Einstellungen; dort lässt sich die Verbindung deaktivieren.
- Der schwarze Bildschirm ist nur ein Overlay. **ESC beendet ihn jederzeit lokal.**
- Die GUI kann nur `black_screen` und `clear_screen` senden; es gibt keine Shell-Befehle, keinen Datei-Zugriff und keine echte Client-Sperre.
- Die Mod muss **nicht** auf dem Minecraft-Server installiert werden.

## A. GitHub: Fabric-JAR bauen

1. Lade den kompletten Projektinhalt in dein GitHub-Repository hoch. Wichtig: Den Ordner `.github/workflows` mit hochladen.
2. Öffne in GitHub **Actions**.
3. Der Workflow baut getrennte JARs für Minecraft 1.21, 1.21.1, 1.21.2 bis 1.21.11.
4. Öffne einen erfolgreichen Build und lade das jeweilige Artefakt unter **Artifacts** herunter.
5. Spieler installieren nur die zur eigenen Minecraft-Version passende JAR plus Fabric API in ihren Client-Mods-Ordner.

Der Workflow verwendet Loom 1.14.10 und Gradle 9.2.1. Gradle wird in GitHub Actions eingerichtet. Die Mod muss lokal nicht auf dem Minecraft-Server liegen.

## B. Relay-Dienst starten (separat vom Minecraft-Server)

Voraussetzungen: Node.js 22 oder neuer.

1. Öffne einen Terminal im Ordner `relay`.
2. Installiere die Abhängigkeit:

   ```bash
   npm install
   ```

3. Erzeuge ein privates Admin-Token, z. B. in PowerShell:

   ```powershell
   node -e "console.log(require('crypto').randomBytes(32).toString('hex'))"
   ```

4. Setze das Token und starte den Dienst:

   ```powershell
   $env:ADMIN_TOKEN="HIER_DEIN_LANGES_TOKEN"
   npm start
   ```

Der Relay-Dienst lauscht standardmäßig auf Port 8787. Halte den Admin-Token geheim.

### Verbindung über das Internet

Für einen Test auf demselben PC funktionieren `ws://127.0.0.1:8787/client` und `ws://127.0.0.1:8787/admin`.

Für Freunde außerhalb deines Heimnetzes solltest du den Relay-Dienst auf einem eigenen Server/VPS betreiben und **WSS/TLS** verwenden. Beispiel für Caddy steht in `relay/Caddyfile.example`. Dann lauten die Adressen zum Beispiel:

- Client-Mod: `wss://relay.DEINE-DOMAIN/client`
- Windows-GUI: `wss://relay.DEINE-DOMAIN/admin`

Verwende kein unverschlüsseltes `ws://` über das öffentliche Internet, weil sonst Zugangsdaten/Steuerbefehle nicht transportverschlüsselt sind.

## C. Spieler-Client verbinden

1. Spieler installiert die zur Minecraft-Version passende `prankcontrol-...jar` und Fabric API im eigenen `mods`-Ordner.
2. Beim ersten Start erscheint ein Zustimmungsfenster.
3. Spieler trägt die vom Betreiber erhaltene Relay-Adresse ein, z. B. `wss://relay.DEINE-DOMAIN/client`, und klickt **Zustimmen und verbinden**.
4. Danach verbindet sich die Mod automatisch bei Minecraft-Starts, solange sie aktiviert bleibt.
5. Mit **P** kann der Spieler die Einstellungen öffnen und die Verbindung deaktivieren.

## D. Windows-EXE bauen

Voraussetzungen: Windows 10/11 und Python 3.

1. Öffne `desktop` im Explorer.
2. Doppelklicke `build-exe.bat`.
3. Nach erfolgreichem Build liegt die Datei hier:

   ```text
   desktop\dist\PrankControl.exe
   ```

4. Starte die EXE, gib `wss://relay.DEINE-DOMAIN/admin` und denselben Admin-Token ein, dann klicke **Verbinden**.
5. Die GUI listet nur gerade verbundene Mod-Clients, die die Verbindung aktiviert haben.
6. Spieler auswählen und **Black Screen anzeigen** oder **Black Screen beenden** anklicken.

## Build-Fehler aus dem Screenshot

Dein Screenshot zeigte `Missing property 'minecraft_version' for Groovy template expansion. Defined keys [version]`. In diesem Projekt ersetzt `processResources` ausdrücklich sowohl `version` als auch `minecraft_version`. Damit ist genau dieser Platzhalterfehler behoben.

## Hinweise

- Ich konnte in dieser Umgebung keinen vollständigen Gradle-/Windows-Build ausführen. GitHub Actions muss die tatsächliche Kompilierung für jede Version bestätigen.
- Versionen werden einzeln gebaut, nicht in eine einzige Universal-JAR gepackt.
- Die Client-Mod nutzt eine ausgehende WebSocket-Verbindung zum Relay. Der Minecraft-Server selbst benötigt weder Mod noch Plugin.
