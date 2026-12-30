# Daylight für Android

**Sprache:** [Deutsch](README.de.md) · [English](README.md)

[![Download Daylight 1.5.1](https://img.shields.io/badge/Download-Daylight%201.5.1-ECC00F?style=for-the-badge&logo=android&logoColor=black)](https://github.com/wabbo-hundeluft/Daylight/releases/latest)

Daylight creates dynamic wallpapers from your own images. Build a wallpaper collection, choose the crop, and let each image change throughout the day. The app works offline.

## Screenshots

| Home | Collection | Active wallpaper |
|:--:|:--:|:--:|
| ![Daylight home screen](docs/screenshots/home.png) | ![Wallpaper collection](docs/screenshots/collection.png) | ![Active wallpaper and next-change timer](docs/screenshots/active-wallpaper.png) |

## Installation und Verwendung

1. Die signierte APK auf ein Gerät mit Android 10 oder neuer übertragen und über die Android-Dateiauswahl installieren. Android kann eine Freigabe für diese Installationsquelle verlangen.
2. In Daylight eine lokale dynamische HEIC- oder HEIF-Datei auswählen. Der Android-Dateidialog kann zusätzlich Dokumentanbieter anzeigen, die selbst eine Verbindung benötigen.
3. Die Vorschauzeit verschieben oder bei einem Erscheinungsbild-Paar zwischen Hell und Dunkel wechseln. Das ändert den aktiven Hintergrund nicht.
4. „Wallpaper festlegen“ antippen.
5. Bei einem Sonnenstandsmotiv einmalig den ungefähren Standort erlauben oder eine nahegelegene Stadt auswählen. Die Vorschau vor der Auswahl verwendet eine Modellposition in der aktuellen Zeitzone.
6. In der Android-Vollbildvorschau das Bild durch Ziehen verschieben und mit zwei Fingern zwischen 1× und 4× zoomen. Dafür muss der Android-Dialog Touch-Ereignisse an das Live-Wallpaper weiterreichen. Andernfalls bleibt der gespeicherte oder mittige Ausschnitt erhalten. Mit „Hintergrund festlegen“ bestätigen. Die angebotenen Ziele bestimmt das Gerät. Beim nächsten Öffnen zeigt Daylight den Dienststatus an.

„Wallpaper wechseln“ öffnet die Sammlung als Liste. Einen Eintrag antippen, um den Tagesverlauf zu prüfen. „Wallpaper importieren“ bleibt unten erreichbar. Um den vorhandenen Ausschnitt zu ändern, das aktuelle Motiv aus der Liste wählen und in Android erneut festlegen.

Daylight bewahrt jeden abgeschlossenen Import als eigenständiges Set im privaten App-Speicher auf. Auch beim Abbrechen der Aktivierung bleibt das Set erhalten. Zum Entfernen eine Zeile gedrückt halten und bestätigen. Das zuletzt festgelegte Set ist geschützt. Der lokale Speicherbedarf wächst mit der Zahl und Größe der Sets. Beim Update übernimmt Daylight das vorhandene Set und die gespeicherte Vorschau. Durch frühere Versionen bereits entfernte Sets müssen neu importiert werden.

Vor 1.5.1 importierte Sets bleiben nutzbar. Für Ausschnitte aus der Originalauflösung die HEIC-Datei einmal neu importieren, da ältere Versionen nur die Vorschaugrößen aufbewahrt haben.

Der Import benötigt freien Speicher für eine dauerhafte private Kopie der Quelldatei und für vorbereitete Vorschaubilder. Ein abgebrochener Wechsel behält das bisherige Set. Die Auswahldatei bleibt beim Dokumentanbieter unverändert.

## GitHub-Updates

Das Repository ist öffentlich. Für automatische Updateprüfungen in der App verbinde einen Fine-grained GitHub-Token mit ausschließlich lesendem Zugriff auf „Contents“ für [wabbo-hundeluft/Daylight](https://github.com/wabbo-hundeluft/Daylight).

1. In Daylight „Updates“ öffnen und „Token auf GitHub erstellen“ wählen.
2. Einen **Fine-grained personal access token** mit Ablaufdatum erstellen. Als Eigentümer wabbo-hundeluft und unter „Only select repositories“ ausschließlich Daylight auswählen. Unter „Repository permissions“ für „Contents“ nur „Read-only“ setzen. Die automatisch gesetzten Leserechte für „Metadata“ belassen. Keine Schreibrechte erteilen.
3. Den Token ausschließlich im Passwortfeld der App einfügen und „GitHub verbinden“ antippen. Die erste Prüfung startet sofort. Die App speichert den Token erst nach erfolgreicher Prüfung verschlüsselt auf dem Gerät. Nicht in Chats, Logs oder Quellcode einfügen.
4. Über „Update verfügbar“ den Release auf GitHub öffnen und die APK herunterladen. Android übernimmt die Installationsbestätigung und prüft bei Updates die Signatur.
5. „GitHub trennen“ beendet die automatische Prüfung und entfernt die lokale Verbindung. Den Token bei Bedarf zusätzlich in den [GitHub-Einstellungen](https://github.com/settings/personal-access-tokens) widerrufen. Bei Ablauf über „GitHub-Zugriff prüfen“ einen neuen Token eintragen.

Daylight verwendet [GitHubs neuesten stabilen Release](https://docs.github.com/en/rest/releases/releases#get-the-latest-release) mit dem Tag vX.Y.Z und einem fertig hochgeladenen Asset Daylight-X.Y.Z.apk. Die Version wird komponentenweise mit der installierten App verglichen. Es gibt keine automatische Installation und keine Benachrichtigung außerhalb der App. Die Prüfung startet erst nach der Einrichtung. Android plant einen wiederkehrenden Job mit Netzbedingung und 24 Stunden Intervall. Energiesparen und fehlendes Netz können ihn verzögern. Bei Rückkehr in die App wird eine fällige Prüfung nachgeholt. Fehler beim Netzabruf blockieren die Wallpaper-Funktionen nicht. Eine manuelle Prüfung ist möglich.

Die neue Berechtigung RECEIVE_BOOT_COMPLETED ermöglicht dem System, den Job nach einem Neustart beizubehalten. ACCESS_NETWORK_STATE dient der Netzbedingung. Die App verwendet keine zusätzlichen dauerhaften Dienste. HTTPS-Anfragen gehen an api.github.com, folgen keinen Weiterleitungen und enthalten keine Bild-, Standort- oder Sammlungsdaten. GitHub erhält unter anderem die IP-Adresse und den Authorization-Header. Der Token wird lokal mit AES-GCM und einem Schlüssel aus dem Android Keystore geschützt.

## Build

JDK 17, Android SDK Platform 35, Build Tools 35.0.0 und Platform Tools installieren. ANDROID_HOME auf den SDK-Ordner setzen. Der Gradle-Wrapper verwendet Gradle 8.11.1. Die erste Auflösung von Compiler, AndroidX und Testabhängigkeiten benötigt Internet. Die installierte App arbeitet unabhängig davon.

```sh
./gradlew testDebugUnitTest assembleDebug
./gradlew assembleRelease
./gradlew connectedDebugAndroidTest
```

Der letzte Befehl benötigt ein angeschlossenes Testgerät. Die Debug-APK liegt in build/outputs/apk/debug. Die generische Release-Konfiguration erzeugt build/outputs/apk/release/Daylight-release-unsigned.apk. Diese mit apksigner und dem eigenen Schlüssel signieren. Die ausgelieferte APK ist bereits signiert. Der private Schlüssel gehört nicht ins Repository. Für ein Update sind derselbe Schlüssel und ein höherer versionCode nötig. Ein Debug-Build mit anderer Signatur kann keine Release-Installation ersetzen.

## Architektur und Datenfluss

| Datei unter src/main/java/app/daylight | Aufgabe |
|---|---|
| Heif.kt | Liest ISO-BMFF-Boxen mit RandomAccessFile. Ermittelt Bild-IDs aus iinf und iref, schließt versteckte Kacheln, Hilfsbilder und Thumbnails aus. Setzt XMP-Extents aus iloc und mdat bzw. idat zusammen. |
| Metadata.kt | Erkennt solar, h24 und apr in XMP-Attributen und Elementen. Liest binäre Property Lists mit begrenzter Rekursion, Referenzanzahl und Länge. Keine externen XML-Entitäten. |
| Schedule.kt | Trennt Zeit, Sonnenstand und Systemdarstellung. Bewahrt optionale ap-Zuordnungen und alte o-Werte. Die Vorschau benutzt denselben Auswahlcode wie die Engine. |
| Storage.kt | Kopiert per Storage Access Framework, bereitet Bilder sequenziell auf und verwaltet die Sammlung und die Datensätze current, preview und pending. Ein bestätigter Ausschnitt wird gemeinsam mit current in den Sammlungseintrag übernommen. Die JPEG-Dateien werden dabei nicht dupliziert. |
| MainActivity.kt | Verbindet ViewModel, Dateiauswahl, Android-Standort und ACTION_CHANGE_LIVE_WALLPAPER. |
| Crop.kt | Berechnet den sichtbaren Bereich beim Zoomen und Verschieben. |
| Collection.kt | Vertikale Sammlung mit festem Import-Button. Lädt die Vorschaubilder sichtbarer Zeilen bedarfsgerecht. |
| Releases.kt, UpdateJob.kt | Prüfen und vergleichen GitHub-Releases. Ein netzgebundener Systemjob und die Vordergrundprüfung teilen dieselbe zeitliche Begrenzung. |
| UpdateKey.kt, UpdateSheet.kt | Lokale Verschlüsselung, Einrichtung, Versionshinweis und Trennen der Verbindung. |
| Active.kt | Sichtbarer Countdown und einmaliger Hinweis zu einer expliziten Hintergrundbeschränkung. |
| PreviewGesture.kt | Übersetzt weitergereichte Android-Touch-Ereignisse in Ausschnitte. Pro abgeschlossener Geste aktualisiert die Engine den vorgemerkten Datensatz. |
| Loading.kt, Motion.kt | Eigene Importillustration, echte Fortschrittsanzeige, Übergänge und Haptik. |
| FrameDecoder.kt | Dekodiert die gewählte Region für Vorschau und Wallpaper mit begrenzter Zielauflösung. |
| DayService.kt | WallpaperService mit separater Engine für die Systemvorschau. Zeichnet auf einem HandlerThread in eine Surface. |
| Design.kt, Screens.kt, Sheets.kt | Compose-Theme, flexible Layouts, Zeitregler, Dialoge, Fehlerbehebung, Offline-Ortswahl. Englisch und Deutsch über die Gerätesprache. |

### Bildpipeline

Die Bildnummer der Apple-Zeitdaten ist der Index in der Folge sichtbarer Vollbilder. Eine HEIF-Kachel ist kein eigener Zeitpunkt. Für jedes referenzierte Bild setzt die App pitm in der temporären Kopie auf die zugehörige Item-ID. Dadurch kann Android über ImageDecoder jeweils ein einzelnes Hauptbild lesen. Die Originaldatei wird nicht umgeschrieben. Ein begrenzter zweiter Pfad nutzt MediaMetadataRetriever.getPrimaryImage. Bei HEVC-Gittern über 18 Megapixel oder mit 4:2:2- bzw. 4:4:4-Unterabtastung versucht Daylight zuerst den [lokalen Kacheldecoder](native/README.md). Dieser liest die Kachelreihenfolge aus dimg, die Speicherbereiche aus iloc und die Codecparameter aus ipco und ipma. Er zeichnet die Kacheln einzeln in die verkleinerte Arbeitskopie. Der Import unterstützt so Quellbilder bis 10.240 Pixel je Achse bei maximal 1.024 Kacheln, 4.194.304 Pixeln und 16 MiB komprimierten Daten pro Kachel. Für gedrehte, gespiegelte, mehrfach segmentierte oder ungekachelte Bilder sowie andere nicht unterstützte Varianten hängt das Ergebnis vom Android-Decoder ab.

Für die Vorschau skaliert der Import auf maximal 1920 bis 3000 Pixel Höhe abhängig vom Display, begrenzt auf die Quellauflösung. Seit 1.2 bleibt das Seitenverhältnis beim Import erhalten. Das Zielbild ist auf etwa 12 Megapixel begrenzt und wird in sRGB als JPEG mit Qualität 94 gespeichert. Die zusätzliche Breite kann mehr lokalen Speicher beanspruchen. Die Android-Vollbildvorschau arbeitet mit einem verkleinerten Übersichtsbild. Änderungen speichern nur Zoom und relativen Mittelpunkt für alle Tagesphasen zusammen. 1× füllt die Fläche vollständig. Die Bildränder begrenzen die Verschiebung. Bei starker Vergrößerung sinkt die sichtbare Detailauflösung. Ein anderes Seitenverhältnis der Android-Surface oder zusätzlicher Launcher-Zoom kann den sichtbaren Bereich verändern. HDR und Farbräume außerhalb sRGB bleiben nicht vollständig erhalten. Beim Abschluss des Imports stellt Daylight die ursprüngliche Hauptbild-ID wieder her und behält die Datei privat als original.heic. Beim Entfernen eines Sets wird auch diese lokale Kopie gelöscht.

Für den aktiven Hintergrund berechnet OriginalFrame.kt aus dem normierten Mittelpunkt, der Vergrößerung und der Android-Surface den Ausschnitt in Originalpixeln. TileGrid.kt dekodiert nur die überlappenden Kacheln der gewählten Tagesphase und zeichnet direkt in eine Bitmap mit höchstens 12 Megapixeln. Das Ziel ist die kleinere Auflösung von sichtbarem Originalbereich und Surface. Nur wenn der Quellausschnitt zu klein ist, streckt der abschließende Zeichenschritt ihn auf Displaygröße. Beim Wechsel der Surface oder Tagesphase wird neu gerechnet. Für andere Formate nutzt die App eine private Dateispeicherabbildung mit geänderter Hauptbild-ID und Androids ImageDecoder. Bei Decodierproblemen oder bei alten Einträgen bleibt die vorbereitete JPEG-Datei als Rückfall verfügbar. Während der interaktiven Gesten nutzt die Systemvorschau das kleinere Bild.

Schutzgrenzen umfassen 1 GiB Eingabedaten, 2 MB XMP, höchstens 96 referenzierte Bilder und 512 Zeitpunkte. Die Limits dienen dem lokalen Speicher- und Ressourcenmanagement. Das Dateiformat ist nicht öffentlich von Apple als vollständiger Standard für dynamische Wallpaper spezifiziert. Unbekannte proprietäre Varianten, DRM, reine Videosequenzen und externe Datenreferenzen werden nicht zugesichert.

### Zeit und Energiesparen

Bei h24 gilt der letzte Zeitpunkt vor oder zur lokalen Uhrzeit, mit Rücksprung zum letzten Eintrag des Vortags. Der Zeitanteil bezieht sich auf die lokale Wanduhr einschließlich Sommerzeit. Bei solar liefert commons-suncalc Höhe und Azimut. Die App ordnet die Höhe der aufsteigenden oder absteigenden Folge zu und berücksichtigt die Extrema. Das ist eine eigene Näherung an das Verhalten von macOS. apr folgt dem Android-Nachtmodus. Ein Slider verändert ausschließlich lokale Vorschauzustände.

Die aktive WallpaperService-Engine arbeitet ereignisgesteuert. Bei h24 plant sie den nächsten lokalen Schaltpunkt sekundengenau und prüft vorherige Zeitzonen-Offsetwechsel. Bei apr reagiert sie auf Theme-Wechsel ganz ohne Zeittakt. Bei solar bestimmt sie einen Prüfzeitpunkt zwischen der nächsten und der 30. Minutengrenze. Grundlage sind der Abstand zum nächstbesten Motiv, die mit dem Breitengrad abnehmende vertikale Winkelgeschwindigkeit und der Abstand zu Horizont und Meridian. Das Verfahren ist eine Näherung. Die erste Version wählte jede Minute neu.

Bei ausgeschaltetem Display oder unsichtbarem Hintergrund werden die geplanten Aufrufe entfernt. Android kann weiterhin eine einmalige Zeichnung für eine neu angelegte Surface anfordern. Bei Rückkehr, Displayaktivierung, Datums-, Uhrzeit-, Zeitzonen- oder Konfigurationswechsel bestimmt die Engine das aktuelle Motiv aus der tatsächlichen Zeit. Sie spielt keine verpassten Bilder nach. Eine Generationsnummer verwirft veraltete Aufträge. Bei Fehlern folgen Wiederholungen mit wachsendem Abstand von 0,5 Sekunden bis höchstens fünf Minuten, solange das Wallpaper sichtbar ist.

Android verwaltet den Prozess. Ein Prozessende ist möglich und beim erneuten Binden liest die Engine das bestätigte Wallpaper aus dem privaten Speicher. Es gibt keinen zusätzlichen Dauerprozess, keinen Wake-Lock, keine Alarme und kein Standort-Tracking. Bei ausdrücklicher Hintergrundbeschränkung bietet die App einmalig den Weg zu den App-Einstellungen an. Sie fordert keine direkte Ausnahmeberechtigung an. Die Zeitanzeige der Vorschau pausiert, sobald die Activity nicht mehr sichtbar ist.

Alle Engines eines Dienstes teilen einen Hintergrundthread für die Bilddekodierung. Ein Cache hält den bereits geparsten Zeitplan bis zur Änderung der gespeicherten Daten. Der JPEG-Ersatzpfad ist auf rund 4,6 Megapixel für die Engine bzw. 2,8 Megapixel für die App-Vorschau begrenzt. Die Engine gibt ihre Bitmap direkt nach der Zeichnung frei. Android kann intern zusätzlichen temporären Speicher verwenden.

Die aktive Seite sucht bis zu 48 Stunden im Voraus den nächsten tatsächlich anderen Bildindex. Zwischenprüfungen, Zeitzonenübergänge und aufeinanderfolgende identische Bilder zählen nicht als Wechsel. Die Berechnung läuft abseits des UI-Threads. Der Countdown aktualisiert sich minutenweise, in der letzten Minute sekundenweise und pausiert bei unsichtbarer App. Sonnenstandsangaben sind Schätzungen. Bei apr entscheidet die Android-Systemdarstellung über den Wechsel.

Die Android-Systemvorschau hält während der Anpassung ein Übersichtsbild mit maximal rund vier Megapixeln bereit. Beim Verschieben zeichnet die Engine einen anderen Ausschnitt daraus. Die aktive Engine erhält keine Touch-Ereignisse und behält kein solches Bild.

### App-Symbol

Das adaptive Launcher-Icon enthält eine deckende schwarze Hintergrundfläche und eine separate weiße Vektorebene. Normales und rundes Symbol verweisen auf dieselbe Ressource. Die tatsächliche Form legt der Launcher fest. Bei ausdrücklich eingeschalteten Themensymbolen darf Android die monochrome Ebene mit Systemfarben darstellen.

### Aktivierung und Datenschutz

Die App unterscheidet current, preview und pending. Metadaten liegen in privaten SharedPreferences, Bilder in getrennten UUID-Verzeichnissen. Das System sieht die vorgemerkten Bilder in der Vorschau. Die aktive Engine verwendet den bestätigten Satz. Dieselbe App-Komponente kann bereits vor einem Wechsel aktiv sein. Die Rückkehr wird daher anhand von Dienststatus, Android-Ergebnis und gegebenenfalls geänderter Wallpaper-ID geprüft. Bei fehlender Bestätigung bleibt die bisherige Auswahl erhalten. Ein von außen ersetztes Wallpaper lässt sich reaktivieren. Android kann je nach Version und Hersteller abweichende Ergebnisse liefern.

Ab Android 14 nutzt die App eine eng gefasste Sichtbarkeitsdeklaration für WallpaperService. Auf älteren Systemen zählt zusätzlich eine gebundene echte Engine. Es gibt keine allgemeine Paketabfrage. Das Android-Backup ist deaktiviert. Der Standort wird nur bei Bedarf grob abgefragt, auf ein Zehntelgrad gerundet und lokal zusammen mit dem Set gespeichert. Bei Reisen bleibt die einmal gewählte Position erhalten, bis das Wallpaper neu eingerichtet wird. Der Fallback durchsucht eine eingebettete Liste von Städten. Es gibt keine Online-Geokodierung.

## Lizenz und Abhängigkeiten

Daylights eigener Quellcode steht unter der [Apache-Lizenz 2.0](LICENSE). Für Bestandteile von Drittanbietern gelten weiterhin deren eigene Lizenzen. Insbesondere unterliegt der mitgelieferte FFmpeg-basierte HEVC-Decoder der LGPL 2.1 oder neuer. Einzelheiten stehen in den [Hinweisen zum nativen Decoder](native/README.md) und unter `src/main/assets`.


- Kotlin 2.1.20, Android Gradle Plugin 8.9.1, AndroidX Activity Compose 1.10.1, Compose UI und Foundation 1.7.8, Material 3 1.3.2, Lifecycle 2.8.7, Coroutines und commons-suncalc 3.11 unter Apache 2.0. Die Material-Komponenten verwenden ein eigenes Farbschema.
- DM Sans unter SIL OFL 1.1. Das Dünenfoto für die Startillustration stammt von [Aleksander Stypczynski](https://unsplash.com/photos/f2DdPls2xHg). Für die zweite Karte verwendet Compose eine Farbmatrix. Keine Apple-Wallpaper sind eingebettet.
- Offline-Orte aus [GeoNames cities15000](https://download.geonames.org/export/dump/), CC BY 4.0. Auswahl der Spalten und Sortierung nach Bevölkerung. Lizenzhinweise liegen unter src/main/assets.
- Testdateien sun.heic und time.heic aus [Timewall](https://github.com/bcyran/timewall/tree/758212999b9198dc7b14ae3d75d9e84c2797a909/tests/examples), MIT, Lizenz in src/test/resources. Nur in Tests enthalten.
- Formatvergleich mit [HeicOfAWallpaper](https://github.com/qligier/HeicOfAWallpaper/wiki/The-format) und [Mojave-Metadaten](https://gist.github.com/ole/6b6b5ef20fbec12e9227075e20c6e6ef). Eigener Parser für das begrenzte Plist-Schema. Kein kopierter Quellcode aus diesen Projekten.
- Testwerkzeuge JUnit 4.13.2, Robolectric 4.14.1 und AndroidX Test. Keine Laufzeitabhängigkeiten der Release-App.

## Qualitätssicherung

Die JVM-Tests prüfen Zeitgrenzen, Metadaten, beschädigte Eingaben und Umschaltung des primären Items. Robolectric rendert die echten Compose-Oberflächen mit nativer Grafik und einem lokalen Testbild in build/screens. Die Tests simulieren keine HEVC-Hardware. CodecTest in src/androidTest führt mit zwei Testdateien den eigentlichen Import über die Plattform aus und prüft unterschiedliche Bildinhalte sowie die unveränderte Quelle.

Vor einem breiten Rollout auf einem Pixel mit Android 14 und einem neueren Pixel prüfen:

- Originale große solar-, h24- und apr-Dateien, Abbruch beim Kopieren und bei der Dekodierung, beschädigte Datei sowie knapper Speicher.
- Erstaktivierung, Wechsel bei bereits aktivem Dienst, Systemabbruch, Prozessende während des Systemdialogs, externe Ablösung und Neustart.
- Start- und Sperrbildschirm, Zeitzone, Sommerzeit und Nachtmodus, verweigerte Standortfreigabe sowie Flugmodus.
- Schriftgröße bis 200 %, TalkBack, Gestennavigation, Querformat, Systemleisten, Speicherprofil und Akkuverbrauch bei ausgeschaltetem Display.
