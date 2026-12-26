# Changelog

## 0.1.2

- The emoji search finds German and English words at the same time, for example "Hund" and "dog". Both dictionaries come with the app.
- The app is called Cadmus everywhere; "Based on HeliBoard" in the about page leads to the original.
- Gone: the request to send swipes to the HeliBoard project, and the page for it.

## 0.1.1

- The comma is back, left of the space bar.
- The recording for learning now also keeps swipes, deleted letters, later corrections and rejected words. When it is full, the older half goes. Number and phone fields are never recorded. [Format](docs/development/recording.md)
- New icon: a keyboard, light and dark.
- New defaults: German and English together in QWERTZ, strong correction, 200 ms for long press, cursor keys, undo and number pad in the toolbar, clipboard always at hand. Settings you changed stay as they are.
- Fixed: an update from 0.1.0 no longer converts your settings as if they came from a very old version.
- Fixed: a crash when the language was switched while no text field was open.
- Fixed: a crash when vibration was switched on. It now always vibrates the way Android does; the setting for the duration is gone.
- The app itself speaks German and English only, which makes it smaller.
- The app is called Cadmus everywhere, also in the list of keyboards and in the spell checker.

## 0.1.0

First version, based on HeliBoard 4.2.

- Ten columns, rounded keys in the colours of Android, no arrow or number pad key beside the space bar.
- German and English dictionaries only, 64-bit ARM only.
- Optional recording of touches and finished words, kept on the phone, with export and delete.
- Gone: one-handed mode, contacts, vibration and start at boot.
