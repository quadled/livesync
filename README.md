# LiveSync (Quadled)

Deutsche, nativ in Kotlin geschriebene Alternative zu Samsungs LiveBridge. Spiegelt Benachrichtigungen beliebiger Apps als Live Updates in die One UI 7+ **Now Bar** - und zwar so, dass Tippen auf die Capsule die **richtige App am richtigen Ort** oeffnet, und Wegwischen bzw. Oeffnen die Capsule auch wirklich verschwinden laesst.

## Features

- Benachrichtigungen beliebiger (Whitelist-)Apps als Live Update in der Now Bar
- **Korrektes Klick-Routing:** Original-contentIntent wird benutzt, die Capsule wird nach dem Klick automatisch entfernt
- **Sync beim Wegwischen:** Entfernt der User die Original-Notification, verschwindet auch die Capsule
- Eigene Capsules: **Taschenlampe** (Klick toggelt, Capsule bleibt), **Netzwerk-Geschwindigkeit** (live Download/Upload)
- **OTP-Codes** aus Benachrichtigungen werden automatisch in die Zwischenablage kopiert
- **Quick Settings Tile** zum schnellen Ein-/Ausschalten
- Keep-Alive-Service gegen System-Kills
- UI komplett in Jetpack Compose, komplett deutsch
- Dynamic Color (Material You)

## Voraussetzungen

- Android 16 (SDK 36) oder neuer - fuer `POST_PROMOTED_NOTIFICATIONS`
- Samsung One UI 7+ wenn man die Now Bar wirklich sehen will (auf anderen Android-16-Geraeten laeuft die App, zeigt die Capsules aber als Promoted Ongoing Notifications an)

## Oeffnen in Android Studio

1. Android Studio (Koala oder neuer, mindestens AGP 8.7)
2. `Open...` → Ordner `LiveSync` auswaehlen
3. Gradle Sync durchlaufen lassen (laedt Dependencies)
4. Run ▶ auf ein Gerät mit Android 16

## Nach der Installation

1. App oeffnen
2. Berechtigung "Benachrichtigungszugriff" freigeben (Button im Hauptscreen)
3. Unter **Apps auswaehlen** die Apps aktivieren die in die Now Bar gespiegelt werden sollen
4. Optional unter **Eigene Capsules** Taschenlampe/Netzwerk/OTP einschalten

## Projektstruktur

```
app/src/main/
├── AndroidManifest.xml
├── java/de/quadled/nowbar/livesync/
│   ├── LiveSyncApp.kt                    # Application, Notification-Channels
│   ├── MainActivity.kt                   # Entry-Point, Permission-Check
│   ├── core/
│   │   ├── AppPreferences.kt             # SharedPrefs-Wrapper
│   │   └── LiveUpdateManager.kt          # Baut die Spiegel-Capsules
│   ├── service/
│   │   ├── LiveSyncNotificationListener  # Haupt-Listener (Spiegeln & Sync-Fix)
│   │   ├── KeepAliveService              # Foreground-Service gegen System-Kills
│   │   ├── LiveSyncTileService           # Quick Settings Tile
│   │   ├── FlashlightService             # Taschenlampen-Capsule
│   │   └── NetworkSpeedService           # Netzwerk-Speed-Capsule
│   ├── receiver/
│   │   ├── CapsuleClickReceiver          # Klick → Original-Intent + Cancel
│   │   ├── CapsuleDeleteReceiver         # User-Wegwisch → Cleanup
│   │   ├── FlashlightToggleReceiver      # Taschenlampe toggeln
│   │   └── OtpCopyReceiver               # OTP-Auto-Copy
│   └── ui/
│       ├── theme/Theme.kt                # Material 3 + Dynamic Color
│       ├── AppNavHost.kt                 # Navigation
│       ├── HomeScreen.kt                 # Hauptbildschirm
│       ├── AppListScreen.kt              # App-Whitelist
│       └── CapsulesScreen.kt             # Eigene Capsules
└── res/
    ├── values/strings.xml                # Deutsch (Standard)
    ├── drawable/                         # Icons
    └── mipmap-anydpi-v26/                # App-Icon
```

## Haupt-Unterschiede zu LiveBridge

| Punkt                              | LiveBridge                 | LiveSync                                |
|------------------------------------|----------------------------|-----------------------------------------|
| Sprache                            | Englisch/Koreanisch        | Deutsch                                 |
| Framework                          | Flutter + Dart             | Kotlin nativ + Jetpack Compose          |
| Klick auf Capsule                  | Oeffnet oft LiveBridge/nix | Oeffnet Original-App am richtigen Ort   |
| Capsule nach Original-Dismiss      | Bleibt haengen             | Verschwindet mit                        |
| Capsule nach Klick                 | Bleibt haengen             | Verschwindet nach Original-Oeffnung     |
| Package Name Hack                  | `com.locnall.KimGiSa`      | eigenes Package `de.quadled.*`          |

## TODO / Ideen

- Pro-App eigenes Capsule-Template (Spotify mit Cover, WhatsApp mit Profilbild)
- Backup/Restore der Whitelist
- Reichere OTP-Heuristik (Sprache automatisch erkennen)
- Lock-Screen Konfiguration
