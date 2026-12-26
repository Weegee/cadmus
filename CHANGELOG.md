# Changelog

## 0.3.1

- Fixed: the emoji page stayed split after the split keyboard was switched off.

## 0.3.0

- Based on HeliBoard 4.3-beta2 now: it starts faster and learns new words more carefully.
- The held delete key removes whole words after about a second. Shift and delete removes the character after the cursor. Both can be switched off under Advanced.
- New settings under Advanced: the cursor speed on the space bar, and an own long press delay for period and comma.
- Words with digits and words from your personal dictionary are never corrected.
- Fixed: held delete could duplicate text, and a selection made backwards was not deleted.
- Fixed: pasting replaced the word at the cursor, and picking a suggestion could swallow the space before it.
- Fixed: the cursor stopped inside emojis and could crash the keyboard at the start of a text.
- Fixed: a crash before the first unlock after a restart, and a toolbar that stayed locked after unlocking.

## 0.2.0

- Cadmus needs Android 12 or later now.
- Gone, because nobody uses it here: one-handed mode, physical keyboards, all rules for languages other than German and English, and the collecting of swipes for HeliBoard's research.
- A backup from HeliBoard older than 4.2 is refused with a message. Update HeliBoard first, then create a new backup.
- Your own layouts, themes, words and settings stay as they are.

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
