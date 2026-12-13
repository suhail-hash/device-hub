# Device-Hub

Kleiner Device-Hub auf Basis von MQTT: Simulierte Geräte halten eine dauerhafte Verbindung zum Broker, senden regelmäßig Messwerte und ihren Status und können vom Backend Befehle empfangen (Messintervall ändern). Eine Weboberfläche zeigt alle Geräte live an.

```mermaid
flowchart LR
    S["Simulatoren<br/>sensor-1..3"] <-->|MQTT| B["Mosquitto<br/>(Broker)"]
    B <-->|MQTT| BE["Backend<br/>(Quarkus)"]
    BE -->|REST + SSE| UI["Browser"]
    UI -->|POST Befehl| BE
```

## Schnellstart (Docker)

Voraussetzung: Docker (mit Docker Compose).

```bash
docker compose up -d --build
```

Danach im Browser öffnen: **http://localhost:8080**

Es starten der Broker, das Backend und drei simulierte Geräte (`sensor-1` bis `sensor-3`).

| Aktion | Befehl |
|---|---|
| Logs ansehen | `docker compose logs -f backend` (oder `sensor-1`, `mosquitto` …) |
| Alles stoppen | `docker compose down` |
| Alles inkl. Images und Volume entfernen | `docker compose down --rmi local -v` |

## Demo-Szenarien

| Szenario | Befehl | Erwartung in der Oberfläche |
|---|---|---|
| Intervall ändern | Wert eintragen, „Set“ klicken | Letzter Befehl: *applied*, Intervall aktualisiert |
| Gerät fährt sauber herunter | `docker compose stop sensor-2` | sofort *offline* (Gerät meldet sich selbst ab) |
| Gerät stürzt ab | `docker compose kill sensor-3` | *offline* über den Last Will des Brokers |
| Gerät „verliert die Verbindung“ | `docker compose pause sensor-3` | nach ca. 15 s *offline* (Keepalive abgelaufen, Last Will) |
| Gerät wieder da | `docker compose unpause sensor-3` / `docker compose start sensor-2` | automatische Wiederverbindung, wieder *online* |
| Backend-Neustart | `docker compose restart backend` | Tabelle wird ausgegraut, danach automatisch wieder live |
| Broker-Neustart | `docker compose restart mosquitto` | Geräte verbinden sich neu, Befehle funktionieren weiter |

## Lokal ohne Docker starten

Voraussetzung: Java 25. Maven ist nicht nötig (Maven Wrapper `mvnw` liegt bei).

```bash
# 1. Nur den Broker per Docker starten
docker compose up -d mosquitto

# 2. Backend im Dev-Modus (Live-Reload) – im Ordner device-hub-backend
./mvnw quarkus:dev

# 3. Ein Gerät starten – im Ordner device-hub-simulator (pro Gerät ein Terminal, eindeutige ID)
DEVICE_ID=sensor-1 ./mvnw compile exec:java
```

In PowerShell: `$env:DEVICE_ID="sensor-1"; ./mvnw compile exec:java`

## Aufbau

```
device-hub/
  docker-compose.yml       Broker, Backend, drei Geräte
  mosquitto/               Broker-Konfiguration
  device-hub-backend/      Quarkus-Backend + Weboberfläche (src/main/resources/META-INF/resources)
  device-hub-simulator/    Gerätesimulator (Java, Eclipse Paho)
```

Das Backend ist nach Entity-Control-Boundary aufgebaut: `boundary` (MQTT-Gateway, REST-Ressource, DTOs), `control` (DeviceRegistry), `entity` (Device, LastCommand).

## MQTT-Topics

| Topic | Von → An | QoS | Retained |
|---|---|---|---|
| `devices/<id>/measurement` | Gerät → Backend | 0 | nein |
| `devices/<id>/status` | Gerät (bzw. Broker per Last Will) → Backend | 1 | ja |
| `devices/<id>/command` | Backend → Gerät | 1 | nein |
| `devices/<id>/ack` | Gerät → Backend | 1 | nein |

## REST-API

| Methode | Pfad | Beschreibung |
|---|---|---|
| GET | `/devices` | aktueller Stand aller Geräte |
| GET | `/devices/stream` | Live-Updates als Server-Sent Events |
| POST | `/devices/{id}/interval` | Body `{"intervalSeconds": 10}` → `202` mit `commandId`; `400` ungültiger Wert, `404` unbekanntes Gerät, `409` Gerät offline |

## Designentscheidungen

- **MQTT statt WebSocket:** Geräte verbinden sich nach außen zum Broker (funktioniert auch hinter NAT/Firewall). Der Broker übernimmt Routing, Keepalive, Last Will und Zustellgarantien; das Backend hält keine Geräteverbindungen selbst.
- **Online/Offline:** Der Status wird als *retained* Nachricht gespeichert, sodass ein neu gestartetes Backend sofort alle Geräte kennt. Bricht ein Gerät ohne Abmeldung weg, veröffentlicht der Broker dessen Last Will (`offline`).
- **QoS:** Messwerte mit QoS 0 (der nächste kommt in wenigen Sekunden), Status, Befehle und Acks mit QoS 1 (selten, aber wichtig).
- **Befehle mit Bestätigung:** Jeder Befehl hat eine `commandId`. Das Gerät antwortet mit einem Ack (`applied`/`rejected`); das Backend ordnet es über die ID zu. Zustand: *pending → applied / rejected / failed* (failed, wenn das Gerät vorher offline geht). Befehle an Offline-Geräte werden direkt abgelehnt.
- **Server-Sent Events für die Oberfläche:** Der Browser empfängt nur Updates; der Befehl ist ein normaler POST. Bei Verbindungsverlust wird die Tabelle als veraltet markiert und nach der Wiederverbindung neu geladen.
- **Thread-Sicherheit:** Nachrichten verschiedener Kanäle laufen parallel; die Methoden der `DeviceRegistry` sind `synchronized`, damit keine Updates verloren gehen.

## Bekannte Einschränkungen

- Der Zustand liegt nur im Arbeitsspeicher. Nach einem Neustart des Backends sind Messwerte und „zuletzt gesehen“ leer, bis die Geräte wieder etwas senden. Für einen echten Betrieb würde ich die Daten in einer Datenbank speichern.
- Geräte werden aktuell nicht verifiziert: Jeder Client kann sich ohne Zugangsdaten mit dem Broker verbinden und sich als beliebiges Gerät ausgeben. In Produktion bräuchte jedes Gerät eigene Zugangsdaten bzw. ein Zertifikat, und die Verbindung sollte über TLS laufen.
- Wenn ein Gerät online ist, auf einen Befehl aber nie antwortet, bleibt der Befehl dauerhaft auf „pending“. Hier fehlt noch ein Timeout.
- Starten zwei Geräte mit derselben ID, werfen sie sich gegenseitig vom Broker. Im echten Einsatz wäre die ID fest an das Gerät gebunden, z. B. über die Seriennummer.
- Der letzte Status eines ausgemusterten Geräts bleibt im Broker gespeichert, bis man ihn manuell löscht.

## Einsatz von KI

Konzepte (MQTT, Docker, SSE) und Architektur habe ich mit Claude erarbeitet; den Code haben wir Schritt für Schritt gemeinsam geschrieben, getestet und besprochen.
