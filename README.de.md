# Cadmus

Eine schlanke Android-Tastatur für Deutsch und Englisch, die lernt, wie du tippst. Alles bleibt auf deinem Telefon: Die App hat keine Internetberechtigung.

- Zehn breite Spalten, Umlaute durch langes Drücken und durch die Korrektur
- Unterste Reihe und Zahlenseiten wie beim iPhone; Emoji-Taste halten für Zwischenablage und Einstellungen
- Farben wie in Android eingestellt (Material You), hell und dunkel
- [Verlauf der Zwischenablage](docs/clipboard.md), Ziffernblock, Emoji-Suche, Cursor über die Leertaste
- Ein [vorgemerktes Leerzeichen](docs/pending-space.md) lässt die Leertaste leuchten, die Löschtaste nimmt es zurück
- [Textbausteine](docs/snippets.md) hinter einem Kürzel, [Text markieren](docs/select-text.md) mit den Cursortasten
- [Deine Wörter](docs/words.md) auf einer Seite, eine [Sicherung jede Woche](docs/backup.md) und eine Seite, die zeigt, [welche Tasten du verfehlst](docs/hit-map.md)
- Auf Wunsch eine Aufzeichnung deines Tippens, nur auf deinem Telefon, aus der die nächsten Versionen lernen
- [Trefferflächen, die lernen, wo du tippst](docs/hit-map.md#let-the-keyboard-adapt), und eine [Korrektur, die deine Vertipper lernt](docs/hit-map.md#let-the-correction-learn-your-slips), beides ab Werk aus
- Ein [Debug-Log](docs/debug-log.md) ohne deine Wörter, ab Werk an und abschaltbar

## Installieren

1. `https://github.com/Weegee/cadmus` in [Obtainium](https://github.com/ImranR98/Obtainium) hinzufügen oder die APK aus den [Releases](https://github.com/Weegee/cadmus/releases) laden. Nötig ist ein Telefon mit 64-Bit-ARM.
2. Cadmus öffnen und den drei Schritten folgen.

## Stand

Im Alltag benutzbar. Cadmus lernt die Wörter, die du tippst; das Lernen aus der Aufzeichnung folgt schrittweise und wird an HeliBoard gemessen.

## Herkunft

Cadmus ist ein Fork von [HeliBoard](https://github.com/HeliBorg/HeliBoard) 4.3-beta2, das auf OpenBoard und dem Android Open Source Project aufbaut. Der größte Teil des Codes stammt von dort. Probleme mit Cadmus bitte hier melden, nicht bei HeliBoard.

Die Namen der Emojis stammen aus den [Wörterbüchern](https://codeberg.org/Helium314/aosp-dictionaries) von Helium314: Unicode CLDR (Unicode License v3) und Signal (AGPL-3.0).

Lizenz: GPL-3.0, siehe [LICENSE](LICENSE). Teile stehen unter [Apache 2.0](LICENSE-Apache-2.0) und [CC BY-SA 4.0](LICENSE-CC-BY-SA-4.0).
