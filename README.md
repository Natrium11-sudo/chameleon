# Chameleon

Native Android-App (Kotlin, Jetpack Compose, Material 3, dunkles Design) für den **Chameleon Ultra** und **Chameleon Lite**. Die App deckt die Funktionen der Open-Source-App „Chameleon Ultra GUI“ ab, ist aber eigenständig geschrieben. Alle Texte sind deutsch und liegen in `app/src/main/res/values/strings.xml`.

> Dieses Projekt ist keine offizielle Software von Lab401 / Chameleon. Die Protokollfakten (Befehl-IDs, Status, Nutzlast-Formate) stammen aus der Community-Dokumentation und der offenen Firmware. Der Code ist eine eigene Implementierung, Lizenz siehe [LICENSE](LICENSE).

## Funktionen

- **Verbindung**: USB-OTG (eigener CDC-ACM-Treiber) und Bluetooth LE (Nordic UART Service, eigene GATT-Implementierung). Geräte-Scan für USB und BLE, Verbinden, Trennen, Verbindungsverlust wird erkannt und angezeigt.
- **Gerät**: Status (USB/BLE, Modell, Firmware-Version, Chip-ID, BLE-Adresse, Batterie), Umschalten zwischen Leser- und Emulationsmodus, Gerät in den DFU-Modus versetzen.
- **Slots**: 8 HF- und 8 LF-Slots gleichzeitig sichtbar. Tippen aktiviert den Slot, Bearbeiten von Name, LED-Farbe (HF/LF getrennt), Tag-Typ, Ein/Aus; Löschen; Neu schreiben aus der Kartenbibliothek.
- **Karten lesen**: HF (Mifare Classic, Ultralight, NTAG, DESFire-Erkennung) und LF (EM410x, HID Prox, Viking, Jablotron, PAC, IO Prox). Erkannte Karten werden in die Bibliothek gespeichert oder direkt in einen Slot geschrieben.
- **Karten schreiben** (Ultra): Mifare-Classic-Blöcke (Block 0 wird ausgelassen, Schlüssel A/B) und Ultralight/NTAG-Seiten.
- **Kartenbibliothek**: Suche, Tags, Detailseite mit Dump und Schlüsseln, in Slot oder auf Karte schreiben, löschen.
- **Schlüssel-Wiederherstellung**: Wörterbuchangriff mit Fortschritt und Stopp-Knopf. Nutzt `MF1_CHECK_KEYS_OF_SECTORS` (Stapelprüfung, wenn die Firmware es kann) oder fällt auf `MF1_CHECK_KEYS_ON_BLOCK` zurück. Mitgeliefert ist die Standard-Schlüsselliste (Proxmark-Standard), eigene Wörterbücher können als JSON gespeichert, importiert/exportiert und gelöscht werden.
- **DFU**: Firmware-Update über USB (SLIP-Rahmen) und BLE (20-Byte-Blöcke) mit Fortschritt und Stopp. Die Firmware wird als lokale ZIP-Datei mit `application.dat` und `application.bin` gewählt.
- **Abbrechen**: Jede lange Operation hat einen Stopp-Knopf und lässt das Gerät danach benutzbar.

### Grenzen

- LF-Karten können gelesen, aber nicht auf Karten geschrieben werden (nur HF14A4-Kennung für Slots).
- Für DESFire werden Typ und Kennung erkannt, keine Dateien oder Schlüssel gelesen/geschrieben.
- Die LED-Farbe eines Slots wird nur lokal gespeichert (`SlotColorStore`), weil die Firmware keinen Befehl dafür hat.
- Die Schlüssel-Wiederherstellung ist ein Wörterbuchangriff; Angriffe wie Nested, Darkside oder Hardnested gibt es nicht.
- Das Firmware-Update lädt nichts aus dem Internet; die ZIP-Datei wird lokal gewählt.

## Struktur

```
settings.gradle.kts, build.gradle.kts   Gradle-Projekt (Module :protocol und :app)
gradle/libs.versions.toml               Versionen (AGP 8.7, Kotlin 2.0, Compose BOM 2024.12)
protocol/                               reines Kotlin-JVM-Modul, ohne Android, ohne Gerät testbar
  src/main/kotlin/de/jonte/chameleon/protocol/
    Commands.kt                         Befehl-IDs, Tag-Typen, Mifare-Hilfsfunktionen
    Frame.kt                            Rahmencodierung und -parser (11 11 …)
    Transport.kt                        Transport-Schnittstelle, FakeTransport, FakeDfuTransport
    ChameleonClient.kt                  Gerätebefehle (Info, Slots, Modi, …)
    Cards.kt                            Karte, Schlüssel, Wörterbuch, Standard-Schlüssel
    CardReader.kt / CardWriter.kt       Karten lesen und schreiben
    KeyRecovery.kt                      Wörterbuchangriff mit Fortschritt und Abbruch
    Dfu.kt                              SLIP, CRC32, DFU-Client, Firmware-ZIP
    Hex.kt                              Hex-Hilfen
  src/test/kotlin/…                     Protokoll- und Ablauf-Tests mit Fake-Gerät (33 Tests)
app/                                    Android-App (Compose, Material 3)
  src/main/java/de/jonte/chameleon/
    MainActivity.kt, AppContainer.kt    Einstieg, Abhängigkeiten, navigation
    ErrorText.kt                        Fehler → deutscher Text
    device/                             DevicePlatform-Schnittstelle, USB-CDC, BLE, DeviceManager
    data/Stores.kt                      Bibliothek, Wörterbücher, Slot-Farben
    viewmodel/                          Device-, Slots-, Library-, Dictionary-, Read-, Recovery-, DfuViewModel
    ui/                                 Theme, Bausteine, Navigation, Bildschirme
  src/main/res/values/strings.xml       alle deutschen Texte
  src/test/java/…                       ViewModel-Tests mit Fake-Transport und Fake-Gerät (11 Tests)
.github/workflows/build.yml             Prüfung bei Push auf main (Tests + assembleDebug)
.github/workflows/release.yml           Release bei Tag vX.Y.Z (Debug-APK als Asset)
```

Plattformteile (USB, BLE) liegen hinter der Schnittstelle `DevicePlatform`. Die Protokoll-Logik ist pures Kotlin im Modul `:protocol`, die ViewModels hängen nur an `DeviceManager`, `ErrorText` und den Speichern und laufen im Test mit gefälschtem Transport ohne Gerät.

## Bauen

Voraussetzungen: JDK 17, Android SDK mit Plattform 35 und Build-Tools 35.0.0 (`ANDROID_HOME` gesetzt).

```
gradle test assembleDebug
```

Es wird Gradle 8.9 benötigt (Android Gradle Plugin 8.7.3). Der Wrapper ist nicht eingecheckt; in CI richtet `gradle/actions/setup-gradle` Gradle 8.9 ein.

Die Debug-APK liegt danach unter `app/build/outputs/apk/debug/app-debug.apk`.

## Release

1. Version steht in `app/build.gradle.kts` als `versionName` (Standard `1.0.0`; im Release-Workflow wird sie aus dem Tag gesetzt).
2. Tag mit reinen Zahlen anlegen und pushen:

   ```
   git tag v1.0.0
   git push origin v1.0.0
   ```

3. Der Workflow „Release“ prüft das Format `vX.Y.Z`, baut Tests und Debug-APK und veröffentlicht ein GitHub-Release mit der Datei `chameleon-<Version>-debug.apk`.

Bei jedem Push auf `main` läuft der Workflow „Build“ (Tests + `assembleDebug`) und legt die APK als Artefakt ab.
