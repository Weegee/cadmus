# Cadmus

A slim Android keyboard for German and English that learns how you type. Everything stays on your phone: the app has no internet permission.

- Ten wide columns, umlauts on long press and by correction
- Bottom row and number pages as on the iPhone; hold the emoji key for clipboard and settings
- Colours follow Android (Material You), light and dark
- [Clipboard history](docs/clipboard.md), number pad, emoji search, cursor control on the space bar
- A [waiting space](docs/pending-space.md) lights up the space bar, and Backspace takes it back
- [Snippets](docs/snippets.md) behind a shortcut, [text selection](docs/select-text.md) with the cursor keys
- [Your words](docs/words.md) on one page, a [weekly backup](docs/backup.md), and a page that shows [which keys you miss](docs/hit-map.md)
- Optional recording of your typing, only on your phone, so the next versions can learn from it
- [Touch areas that learn where you tap](docs/hit-map.md#let-the-keyboard-adapt) and a [correction that learns your slips](docs/hit-map.md#let-the-correction-learn-your-slips), both off from the start
- A [debug log](docs/debug-log.md) without your words, on from the start, that you can switch off

## Install

1. Add `https://github.com/Weegee/cadmus` in [Obtainium](https://github.com/ImranR98/Obtainium), or download the APK from the [releases](https://github.com/Weegee/cadmus/releases). It needs a 64-bit ARM phone.
2. Open Cadmus and follow the three steps.

Check the signature with `apksigner verify --print-certs`; the SHA-256 of the certificate is in [tools/release-cert-sha256.txt](tools/release-cert-sha256.txt).

## State

Usable every day. Cadmus learns the words you type; learning from the recording comes next, step by step and measured against HeliBoard.

## Credits

Cadmus is a fork of [HeliBoard](https://github.com/HeliBorg/HeliBoard) 4.3-beta2, which builds on OpenBoard and the Android Open Source Project. Most of the code is theirs. Please report problems of Cadmus here, not to HeliBoard.

The emoji names come from the [dictionaries](https://codeberg.org/Helium314/aosp-dictionaries) of Helium314: Unicode CLDR (Unicode License v3) and Signal (AGPL-3.0).

License: GPL-3.0, see [LICENSE](LICENSE). Parts are under [Apache 2.0](LICENSE-Apache-2.0) and [CC BY-SA 4.0](LICENSE-CC-BY-SA-4.0).

[Deutsch](README.de.md)
