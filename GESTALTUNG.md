# Daylight 1.3 · Gestaltung und Interaktion

## Recherche und Übertragung

Die Grundlage bilden öffentliche Produktbilder und Veröffentlichungen von Airbnb. Die offiziellen Marketingansichten zeigen iPhones. Ein vollständiges internes Android-Designhandbuch mit verbindlichen Messwerten lag nicht vor. Die folgenden Farbwerte, Maße und Bewegungsparameter sind Entscheidungen für Daylight.

| Beobachtung und Quelle | Umsetzung |
|---|---|
| Die [Sommerausgabe 2025](https://news.airbnb.com/product-releases/airbnb-2025-summer-release) ordnet mehrere Angebote über kleine, erkennbare Objekte. [Design Compass](https://designcompass.org/en/2025/07/04/airbnb-new-design-system/) dokumentiert den öffentlichen Einblick in Karten, Schrift, Icons und Farbe. | Illustrierte Sonne und Mond kennzeichnen die Tagesphasen auf den Bildkarten, am Regler und bei der Hell-Dunkel-Wahl. Für Zurück und Status genügen einfache Linien. |
| In der [Sommerausgabe 2026](https://news.airbnb.com/product-releases/airbnb-2026-summer-release) zeigen [Startseite](https://news-assets.withairbnb.com/wp-content/uploads/sites/21/2026/05/en-US-Homepage.png) und [Hotelansicht](https://news-assets.withairbnb.com/wp-content/uploads/sites/21/2026/05/en-US-StaysHotel_5a1e6b.png) großformatige Fotos, runde Bedienelemente, weiche Schatten, dunkle Titel und eine hervorgehobene Aktion am unteren Rand. | Das Bild ist die zentrale Bedienfläche. Der 56 dp hohe Hauptbutton trägt einen Verlauf von #DF104B bis #CA0062. Ein neutraler Zweitbutton nimmt sich zurück. Die Navigation hat mindestens 48 dp große Trefferflächen. DM Sans bleibt lokal eingebettet. |
| [Airbnb Engineering](https://medium.com/airbnb-engineering/motion-engineering-at-scale-5ffabfc878) beschreibt fließende Zustandswechsel zur Orientierung. Das [Gespräch mit Android-Entwicklern von Airbnb](https://www.youtube.com/watch?v=jXpGFIt7AgQ) behandelt die Grenzen zwischen Bewegung, Plattform und Energieverbrauch. | Eine gemeinsame Compose-Transition für Seiten, direkte Gesten für das Motiv und zeitlich begrenzte Federn für die Bedienelemente. Die laufende Szene gehört ausschließlich zum Import. |
| [Androids Haptik-API](https://developer.android.com/reference/android/view/HapticFeedbackConstants) bietet feine Impulse für Regler. | Eine Stunde oder eine halbe Zoomstufe bilden eine Grenze. Auf API 34 und höher wird SEGMENT_FREQUENT_TICK angefordert, auf älteren Geräten CLOCK_TICK. Mindestens 95 ms trennen zwei Reglerimpulse. Schaltflächen verwenden VIRTUAL_KEY_RELEASE. Das Gerät entscheidet über die Wiedergabe. |

## Bewegung

- Beim Start fächern sich die zwei Bilder in 550 ms auf. Beim Import liegen hinter der mittleren Landschaft zwei geneigte Fotokarten. Himmel und Dünen wechseln ihre Farben, die Sterne leuchten auf, Sonne und Mond beschreiben versetzte Bahnen. Ein Zyklus dauert 6,2 Sekunden und hat keinen Einfluss auf die Importdauer.
- Der Text wechselt vom Einlesen zur Anzahl fertig komprimierter Einzelbilder. Der Balken folgt diesem Anteil in 260 ms. Es gibt keine künstliche Mindestwartezeit. Bei ausgeschalteten Animationen bleibt der Stand lesbar.
- Die Seiten blenden über 230 ms ein und gleiten über 310 ms um ein Zweiunddreißigstel ihrer Höhe. Ein Druck verkleinert die Schaltfläche auf 96,5 Prozent. Eine gedämpfte Feder führt sie zurück.
- Beim Verschieben und Zoomen folgt die Vorschau der Geste direkt. Zurücksetzen interpoliert 300 ms und lässt sich durch eine neue Geste unterbrechen. Ein Bildwechsel in der Vorschau blendet über 230 ms. Die Wallpaper-Engine behält ihre bedarfsabhängige Einzelbildausgabe.
- Das dunkle Farbschema und das adaptive Schwarz-Weiß-Logo bleiben erhalten. Die App enthält keine Airbnb-Markenzeichen, Airbnb-Bilder oder proprietären Schriften.

## Grenzen von Android

[WallpaperService.Engine](https://developer.android.com/reference/android/service/wallpaper/WallpaperService.Engine) empfängt Touch-Ereignisse nur, wenn der Systemdialog sie durchreicht. Daylight aktiviert die Gesten ausschließlich für die Vorschau. Die Systemschaltflächen, die Beschriftung „Hintergrund festlegen“ und die endgültige Bestätigung bleiben unter Kontrolle von Android. Die eingebettete App-Vorschau bietet zusätzlich einen Zoomregler und Zurücksetzen.

Die [Hintergrundbeschränkung](https://developer.android.com/reference/android/app/ActivityManager#isBackgroundRestricted()) wird bei sichtbarer aktiver Seite geprüft. Der Hinweis erscheint nur bei expliziter Einschränkung ohne bestehende Ausnahme und einmal je App-Datenbestand. Der Nutzer kann die bisherigen Einstellungen behalten.
