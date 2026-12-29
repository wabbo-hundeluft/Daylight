# Daylight 1.4 · Gestaltung und Interaktion

## Eine Hauptaktion pro Ansicht

Die Startseite mit aktivem Set lässt Platz für Bild, Titel und Wechselzeit. Die einzige Schaltfläche „Wallpaper wechseln“ führt in die Sammlung. Dort stehen die Motive in einer vertikalen Liste mit einem schlichten Haken beim aktuellen Motiv. Der feste Button importiert eine Datei. Im ersten Startbild ist der Import ebenfalls die Hauptaktion. Während des Imports gibt es nur „Import abbrechen“.

Die App-Vorschau zeigt den Tagesverlauf oder die Systemdarstellung. „Wallpaper festlegen“ führt zur Vollbildansicht des Systems, bei Sonnenstandsmotiven gegebenenfalls über die Ortswahl. Der Zoom gehört ausschließlich zur Android-Vorschau.

Jede Hauptschaltfläche hat 12 dp Eckenradius und mindestens 56 dp Höhe. Ein feiner Lichtsaum an der Oberkante, ein dezenter Schatten und ein vertikaler Graphitverlauf modellieren die Oberfläche. Die Nebenaktionen in Dialogen sind Textschaltflächen. Die animierten Karten erhalten 56 dp Abstand zur Überschrift.

## Recherche und Übertragung

Die Grundlage bilden öffentliche Produktbilder und Veröffentlichungen von Airbnb. Die offiziellen Marketingansichten zeigen iPhones. Ein vollständiges internes Android-Designhandbuch mit verbindlichen Messwerten lag nicht vor. Die folgenden Farbwerte, Maße und Bewegungsparameter sind Entscheidungen für Daylight.

| Beobachtung und Quelle | Umsetzung |
|---|---|
| Die [Sommerausgabe 2025](https://news.airbnb.com/product-releases/airbnb-2025-summer-release) ordnet mehrere Angebote über kleine, erkennbare Objekte. [Design Compass](https://designcompass.org/en/2025/07/04/airbnb-new-design-system/) dokumentiert den öffentlichen Einblick in Karten, Schrift, Icons und Farbe. | Illustrierte Sonne und Mond erscheinen in der Importanimation. Schlichte Konturen markieren die beiden Enden der Zeitachse. |
| In der [Sommerausgabe 2026](https://news.airbnb.com/product-releases/airbnb-2026-summer-release) zeigen [Startseite](https://news-assets.withairbnb.com/wp-content/uploads/sites/21/2026/05/en-US-Homepage.png) und [Hotelansicht](https://news-assets.withairbnb.com/wp-content/uploads/sites/21/2026/05/en-US-StaysHotel_5a1e6b.png) großformatige Fotos, runde Bedienelemente, weiche Schatten, dunkle Titel und eine hervorgehobene Aktion am unteren Rand. | Das Bild steht im Mittelpunkt. Der Hauptbutton trägt einen Verlauf von #323232 bis #111111 im hellen und #414141 bis #282828 im dunklen Modus. Die Navigation hat mindestens 48 dp große Trefferflächen. DM Sans bleibt lokal eingebettet. |
| [Airbnb Engineering](https://medium.com/airbnb-engineering/motion-engineering-at-scale-5ffabfc878) beschreibt fließende Zustandswechsel zur Orientierung. Das [Gespräch mit Android-Entwicklern von Airbnb](https://www.youtube.com/watch?v=jXpGFIt7AgQ) behandelt die Grenzen zwischen Bewegung, Plattform und Energieverbrauch. | Eine gemeinsame Compose-Transition für Seiten, direkte Gesten für das Motiv und zeitlich begrenzte Federn für die Bedienelemente. Die laufende Szene gehört ausschließlich zum Import. |
| [Androids Haptik-API](https://developer.android.com/reference/android/view/HapticFeedbackConstants) bietet feine Impulse für Regler. | Die Zeitachse gibt beim Überschreiten einer Stundengrenze einen Impuls. Auf API 34 und höher wird SEGMENT_FREQUENT_TICK angefordert, auf älteren Geräten CLOCK_TICK. Mindestens 95 ms trennen zwei Reglerimpulse. Schaltflächen verwenden VIRTUAL_KEY_RELEASE. Das Gerät entscheidet über die Wiedergabe. |

## Bewegung

- Beim Start fächern sich die zwei Bilder in 550 ms auf. Beim Import liegen hinter der mittleren Landschaft zwei geneigte Fotokarten. Himmel und Dünen wechseln ihre Farben, die Sterne leuchten auf, Sonne und Mond beschreiben versetzte Bahnen. Ein Zyklus dauert 6,2 Sekunden und hat keinen Einfluss auf die Importdauer.
- Der Text wechselt vom Einlesen zur Anzahl fertig komprimierter Einzelbilder. Es gibt keine künstliche Mindestwartezeit. Bei ausgeschalteten Animationen bleibt der Stand lesbar.
- Die Seiten blenden über 230 ms ein und gleiten über 310 ms um ein Zweiunddreißigstel ihrer Höhe. Ein Druck verkleinert die Schaltfläche auf 98,5 Prozent. Eine gedämpfte Feder führt sie zurück.
- Beim Verschieben und Zoomen folgt die Android-Vorschau der Geste direkt. Ein Bildwechsel in der Vorschau blendet über 230 ms. Die Wallpaper-Engine behält ihre bedarfsabhängige Einzelbildausgabe.
- Das dunkle Farbschema und das adaptive Schwarz-Weiß-Logo bleiben erhalten. Die App enthält keine Airbnb-Markenzeichen, Airbnb-Bilder oder proprietären Schriften.

## Grenzen von Android

[WallpaperService.Engine](https://developer.android.com/reference/android/service/wallpaper/WallpaperService.Engine) empfängt Touch-Ereignisse nur, wenn der Systemdialog sie durchreicht. Daylight aktiviert die Gesten ausschließlich für die Vorschau. Die Systemschaltflächen, die Beschriftung „Hintergrund festlegen“ und die endgültige Bestätigung bleiben unter Kontrolle von Android. Ohne Gestenweitergabe gibt es in 1.4 auf diesem Gerät keinen manuellen Zoom.

Die [Hintergrundbeschränkung](https://developer.android.com/reference/android/app/ActivityManager#isBackgroundRestricted()) wird bei sichtbarer aktiver Seite geprüft. Der Hinweis erscheint nur bei expliziter Einschränkung ohne bestehende Ausnahme und einmal je App-Datenbestand. Der Nutzer kann die bisherigen Einstellungen behalten.
