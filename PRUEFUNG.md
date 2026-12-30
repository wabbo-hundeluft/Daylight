# Prüfprotokoll Daylight 1.5.1

Alle 38 automatisierten Tests liefen in der Cloud ohne Fehler oder übersprungene Fälle. Der Release-Build einschließlich Lint und der Build der Gerätetests waren erfolgreich. Die APK verwendet das Signaturzertifikat von 1.5.0. Die nativen Bibliotheken für alle vier Android-Architekturen und die Ausrichtung der APK für 16-KB-Speicherseiten wurden geprüft.

Der Importtest nutzt die privat bereitgestellte Block.heic mit 6000 × 4584 Pixeln und eine daraus erzeugte Testdatei mit 10.240 × 5.760 Pixeln. Für beide Formate prüft der Test acht unterschiedliche Tagesphasen, den unveränderten Inhalt der gespeicherten HEIC-Kopie und die Ausgabe in Bildschirmauflösung. Ein Test mit gelöschter JPEG-Vorschau prüft den gezoomten Ausschnitt direkt aus den Originalkacheln. Die privaten Dateien sind außerhalb des Quellpakets und der APK.

Die Ausführung des Android-Wallpaper-Dienstes mit dem nativen Decoder, die Übergabe aus der Systemvorschau und die Messung von Laufzeit, Speicherbedarf und Akkuverbrauch auf Pixel-Hardware stehen noch aus.

# Prüfprotokoll Daylight 1.5.0

Die Release-APK mit versionCode 8 verwendet das Signaturzertifikat von 1.4.2. Der Release-Build und der Build der Gerätetests waren erfolgreich.

Alle 36 JVM- und Robolectric-Tests bestanden. Die Update-Tests verwenden lokale Beispieldaten. Sie prüfen Versionsvergleich, Release-Auswahl, Zeitabstände, Netzbedingung, Jobplanung und das Entfernen der Verbindung. Die gerenderten Ansichten zeigen einen simulierten Updatehinweis auf Deutsch im dunklen Modus und auf Englisch im hellen Modus.

Für den Gerätetest steht noch aus, die Verbindung zu einem privaten GitHub-Release einzurichten, den Android Keystore zu prüfen und nach Neustart und Energiesparmodus die tatsächliche Ausführung des Jobs zu beobachten. Anschließend eine neuere, gleich signierte APK über den Release-Link installieren und prüfen, dass der Hinweis verschwindet und die Sammlung erhalten bleibt.

# Prüfprotokoll Daylight 1.4

Paket app.daylight, versionCode 5, minSdk 29, targetSdk 35. Das Update trägt dasselbe Zertifikat wie 1.3. Prüfsumme der APK im Prüfarchiv.

## Cloud-Prüfung

Release-Build und Release-Lint erfolgreich. Die APK wurde mit apksigner und zipalign geprüft. Die 32 automatisierten Tests liefen ohne Fehler oder übersprungene Fälle. Das Archiv enthält die XML-Ergebnisse und die neu gerenderten Ansichten. Die Abbildungen nutzen ein Testmotiv in mehreren Ausschnitten.

- Robolectric auf API 34 mit nativer Grafik zeigt die helle englische und die dunkle deutsche Oberfläche. Der Test betätigt den Zeitregler, kontrolliert die Haptikanforderung und prüft, dass der Ausschnitt unverändert bleibt.
- Der Test öffnet die Sammlung über „Wallpaper wechseln“, prüft vier Zeilen und den neutralen Import-Button. Er wählt ein Motiv aus und kehrt zurück. Die Speicherprüfung schützt das aktuelle Set beim Entfernen anderer Einträge.
- Eine Sequenz von 116 Frames zeigt die Importanimation mit simuliertem Fortschritt. Der Test mit deaktivierten Animationen ergibt zwei identische Importansichten bei gleichem Fortschritt. Das Video ist keine Messung der tatsächlichen Bildrate.
- Die Android-Vollbildvorschau nutzt weiterhin die Gestenlogik von 1.3. Synthetische Touch-Ereignisse prüfen Verschieben, Zwei-Finger-Zoom, Verwerfen und Bestätigen. Der App-Editor und dessen Zoomregler wurden entfernt.
- Format-, Geometrie-, Decoder-, Zeitplan-, Countdown-, Symbol- und Akkulogiktests liefen erneut. Die Instrumentierungstests wurden gebaut.

## Grenzen

Kein Android-Gerät war in der Cloud verbunden. Weiterhin offen sind Installation und Update auf dem Gerät, tatsächliche Gestenweitergabe durch den Systemdialog, HEIC-Hardwaredecoder, subjektive Haptik und Langzeitakkuverbrauch. Die folgenden Protokolle beschreiben frühere Versionen.

---

# Prüfprotokoll Daylight 1.3

Paket app.daylight, versionCode 4, minSdk 29, targetSdk 35. Lokaler Release-Build, Lint für das Release, APK-Signatur, 16-KiB-Zipalign und Archivintegrität geprüft. Der Signaturschlüssel ist derselbe wie bei 1.2. Die Datei Daylight-1.3.apk.sha256 im Prüfarchiv enthält die Prüfsumme.

## Cloud-Prüfung

32 Tests erfolgreich, keine übersprungen. Die XML-Berichte enthalten die einzelnen Testfälle.

- Robolectric unter API 34 mit nativer Grafik rendert die Compose-Oberfläche hell auf Englisch und dunkel auf Deutsch. Der Test zeichnet während des Ladens fortlaufend weitere Frames. Geprüft wurden Vorschau, Ziehen, Zoomregler, Aktivierungsschaltfläche, Hell-Dunkel-Paar, aktive Ansicht, Sammlungsraster und die Auswahl einer Kachel.
- Ein Test mit abgeschalteten Animationen liefert zwei identische Importansichten bei unverändertem Fortschritt. Der animierte Test verfolgt die Farben im Himmel über einen Zyklus. Die MP4 zeigt 116 gerenderte Frames im Abstand von 64 ms mit simulierten Importfortschritten. Die Videobildrate ist keine Messung der Gerätedarstellung.
- Die UI-Tests bestätigen die Anforderung von Haptik für den Regler und die Schaltfläche. Ein eigener Test prüft die zeitliche Sperre. Physische Stärke und Wiedergabe hängen vom Gerät und seinen Einstellungen ab.
- Die Systemvorschau wurde mit synthetischen Android-Touch-Ereignissen für einen Finger und zwei Finger geprüft. Die Speicherprüfung deckt Bestätigen, Verwerfen und veraltete Eingaben ab. Sie ersetzt nicht die Ausführung des externen Systemdialogs.
- Der Sammlungstest behält das zuvor aktive Set beim Wechsel, schützt das aktuelle Set und prüft das Entfernen eines anderen Sets. Die Fotos in den UI-Tests stammen aus demselben lokalen Testmotiv mit verschiedenen Ausschnitten.
- Zählertests prüfen Sekunden und Minuten, wiederholte Bildindizes, beide Zeitumstellungen in Berlin, Vergleich mit minütlicher Sonnenstandsauswahl und Polartag. Der Akkutest prüft alle acht Kombinationen der drei Bedingungen für den Hinweis.
- Die bisherigen Format-, Zeitplan-, Decoder-, Geometrie- und Symboltests sind enthalten. Die Instrumentierungstests wurden gebaut. Es gab kein verbundenes Android-Gerät.

## Ausstehende Pixel-Prüfung

Auf dem konkreten Telefon bleiben Installation und Update, HEIC-Hardwaredecoder, tatsächliche Gestenweitergabe durch den Android-Wallpaper-Dialog, Vibrationsgefühl, Systemoptionen für den Akku, Langzeitverbrauch, Frametimes und Neustartverhalten zu prüfen. Die folgenden älteren Messungen sind historisch.

---

# Prüfprotokoll Daylight 1.2

Paket app.daylight, versionCode 3, minSdk 29, targetSdk 35. Release-Build, APK-Signatur v3 und ZIP-Integrität erfolgreich geprüft. Zertifikat wie in 1.0.

SHA-256 der APK `c538056ccf39c609ded74814995e89fb5ea9c72a8f4107052d687e3607ce53c6`

## Cloud-Tests

25 von 25 Tests bestanden, keine übersprungen. Gradle testDebugUnitTest, assembleDebugAndroidTest und assembleRelease erfolgreich. Die XML-Berichte dokumentieren die Einzeltests.

- 50.000 simulierte Kombinationen aus Verschieben, Zoom und Bildformat blieben innerhalb der Bildgrenzen. Weitere Prüfungen decken den Zoom-Anker, Randpositionen und die dekodierten Farben links und rechts ab.
- Die Speicherlogik las Altdaten ohne Ausschnitt, behielt beim Abbruch das bisherige Motiv und lud nach Bestätigung die geänderten Werte. 10.000 wiederholte Zugriffe nutzten das bereits gelesene Objekt.
- Robolectric mit nativer Grafik unter API 34 renderte die Compose-Ansichten in 360 × 800 und 412 × 915. Screenshots zeigen die Vorschau, den Editor vor und nach der Anpassung sowie das aktive Motiv. Vier Masken des adaptiven Symbols wurden auf schwarze Ränder und weißen Vordergrund geprüft. Android kann thematische Symbole einfärben.

## Leistungswerte und Grenzen

| Simulation | Minutenprüfungen in 1.0 | Geplante Prüfungen in 1.2 |
|---|---:|---:|
| Sonnenstand mit 16 Bildern | 34.560 | 4.326 |
| Sonnenstand mit 48 Bildern | 34.560 | 13.192 |
| Normaler Tag mit zwei festen Wechseln | 1.440 | 2 |

Die Sonnenstandsentscheidung stimmte an den geprüften Minutengrenzen mit dem minütlichen Vergleich überein. Für feste Wechsel wurden 28.830 Minuten einschließlich Zeitumstellungen geprüft. Die Zahlen messen die Häufigkeit der Zeitplanprüfung. Sie erlauben keine direkte Aussage über die Akkulaufzeit.

Beim Testbild mit 2040 × 3000 Pixeln belegte die dekodierte Bitmap für 1080 × 2400 Pixel 10.368.000 statt 24.480.000 Byte bei vollständiger Dekodierung. Das entspricht rund 58 % weniger Speicher für diese Bitmap. Temporäre Decoderpuffer und der übrige Prozess sind darin nicht enthalten.

Ein Android-Gerät stand in der Cloud nicht zur Verfügung. Die Instrumentierungstests wurden gebaut. Offen bleiben ihre Ausführung, HEIC-Hardwaredekodierung, Systemdialog und Launcher-Zoom, echte Mehrfingergesten, Wiederanlauf nach Prozessende und Langzeitmessungen auf einem Pixel.

---

# Archiv der Prüfung von Daylight 1.0

## Eingabedateien

Der Kotlin-Parser las fünf HEIF-Container. Als unabhängige Kontrolle wurde die jeweilige Bild-ID mit einem zweiten Decoder geprüft. Für die großen Dateien wurde die temporäre Kopie für jeden Zeitindex mit Container.pointAt umgestellt, anschließend mit libheif geöffnet und der primäre Bildinhalt dekodiert. Die IDs stimmten überein. Stichproben der Helligkeitskanäle ergaben 34 unterschiedliche Prüfsummen für die drei größeren Dateien.

| Datei | Zuordnung | Ergebnis |
|---|---|---|
| Timewall time.heic | h24 und ap | Zwei unterschiedliche 512 × 512 Bilder, Wechsel um 12 und 0 Uhr |
| Timewall sun.heic | solar und ap | Zwei unterschiedliche 512 × 512 Bilder, Sonnenposition für London |
| [Appearance.heic](https://github.com/LAYTAT/macOS-Wallpapers/blob/HEAD/Appearance.heic) | apr | 2 Bilder mit 6016 × 6016 Pixeln, IDs 145 und 291 |
| [Solar Gradients.heic](https://github.com/LAYTAT/macOS-Wallpapers/blob/HEAD/Solar%20Gradients.heic) | solar | 16 Bilder mit 5120 × 2880 Pixeln aus 977 Item-Einträgen |
| [proof-of-concept.heic](https://github.com/mirkoschubert/dynamic-wallpapers/blob/HEAD/wallpapers/proof-of-concept/proof-of-concept.heic) | solar und ap | 16 Bilder mit 2880 × 1800 Pixeln |

Die letzten drei Dateien wurden nur für die lokale Prüfung geladen. Die Zuordnung der Bild-IDs und die Lesbarkeit wurden auf Linux geprüft. Die Android-App enthält weder libheif noch diese Dateien. Der Test ersetzt keine Ausführung von ImageDecoder auf Android.

## Grenzen der Prüfung

- Android-Build und JVM-Tests laufen in der Cloud mit JDK 17. Robolectric verwendet native Android-Grafik auf dem Host. Betriebssystemleisten, Displayausschnitt und Herstellerdialoge können dort anders aussehen oder fehlen.
- Der Test für die Transaktion prüft den Wechsel der privaten Referenzen bei Bestätigung und Ablehnung. Das tatsächliche Ergebnis eines Android-Systemdialogs hängt vom Gerät ab.
- Die volle Plattformprüfung benötigt ein Android-Gerät mit Live-Wallpaper-Unterstützung. In der Build-Umgebung meldete adb devices kein Gerät. Hardwarebeschleunigte Android-Virtualisierung stand nicht zur Verfügung.
- Die Sonnenstandsauswahl ist eine nachvollziehbare Annäherung. Es gibt keinen Vergleich aller Tageszeiten mit dem proprietären macOS-Algorithmus. Das alte Feld o wird erhalten, aber nicht als eigenständiger Zeitplan interpretiert.
- Verbrauch von Arbeitsspeicher, Abwärme, Bildwechsel bei Standby und Akkuverbrauch sind noch nicht auf einem Pixel gemessen.

## Release-Artefakt

- Paket app.daylight, Version 1.0, minSdk 29, targetSdk 35.
- assembleRelease einschließlich lintVitalRelease und assembleDebugAndroidTest erfolgreich gebaut.
- apksigner verify bestätigt APK Signature Scheme v3. zipalign -P 16 -c 4 und die ZIP-Integritätsprüfung bestehen. Die ARM64-Bibliothek von AndroidX Graphics Path hat 16-KiB-ausgerichtete LOAD-Segmente.
- Das ausgelieferte Paket enthält die Startillustration, Offline-Ortsdaten, DM Sans, Lizenzhinweise und keine HEIC-Testdateien. Es fordert ACCESS_COARSE_LOCATION an. INTERNET, ACCESS_FINE_LOCATION und ACCESS_BACKGROUND_LOCATION fehlen wie vorgesehen.
- Zertifikat SHA-256 `4dd05c606e0f308482323755d367bfc628cce2bb3147922e65442be14151ea13`
- APK SHA-256 `b1586dc6118959645a191a5f88f0bac0fb6efb4d7f2766d07997c38b956cd6e1`

## Automatisierte Ergebnisse

11 von 11 JVM- und Robolectric-Tests bestanden. Der abschließende Testlauf wurde mit Gradle im Offline-Modus ausgeführt. Die Testdateien für die zwei virtuellen Geräte verwenden getrennte JVMs, damit Androids Frame-Taktung zwischen den Konfigurationen unabhängig bleibt. Die Tests prüfen unter anderem, dass die Bildfläche beim Übergang vom Start zur Vorschau tatsächlich gefüllt wird.

Visuell verglichen wurden Start, Vorschau und aktiver Zustand bei 412 × 915 dp auf Englisch in Light Mode sowie bei 360 × 800 dp auf Deutsch in Dark Mode. Die sechs Testaufnahmen verwenden die gebündelte Dünenfotografie als kontrolliertes Bildmaterial. Sie sind keine Aufnahmen eines physischen Android-Geräts.

Die letzte Live-Abfrage des [freigegebenen Kite-Frames](https://kite.new/p/fi4s59q5fvvwc47m?page=530922ae-8cdc-449e-ba01-e75b64a0f9b4&node=1e9d59ef-b034-46f8-82c1-d888b6a149bf) wurde durch das Wochenkontingent abgelehnt. Referenz waren die zuvor über KiteDesign MCP ausgelesenen Layer, Tokens und Renderings. Die Startillustration verwendet anstelle der Apple-Motive ein lizenziertes Dünenfoto mit einer zweiten, abgedunkelten Darstellung.
