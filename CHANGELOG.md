# Changelog

## Unreleased

- Fixed: the introduction showed an empty row where it explains holding a suggestion; an example with its bin stands there now. On small phones with large text the card no longer runs off the screen.
- The setup, the introduction and the empty clipboard say in plain words what to do.
- Fixed: with two languages, the second could take the place of the main one.
- Fixed: changing the language no longer switches Shift or caps lock off.
- Fixed: a clip pasted from the clipboard search stuck to the word before.
- Fixed: the clipboard list lost sight of a clip you moved, pinned or unpinned.

## 0.7.0

- New: select a word and tap a suggestion to replace it; brackets and quotes close by themselves; a cleared clipboard can be brought back.
- New: the space bar shows a waiting space and Backspace takes back just that; up to three copied texts side by side; pinned clips sort by dragging. The introduction tells you once after the update.
- New, both off: "Learn where I tap" and "Learn from my slips" (numbers only). Also a debug log without your words and a field to try the keyboard in Settings.
- Autocorrect changes fewer words you meant and learns a new word after two uses, four if it looks like a typo. A correction can be undone after "." and a space.
- Keys: iPhone bottom row and 123/#+= pages, @ or .com in mail and web fields, fewer wrong letters at edges and in landscape.
- Keys: hold the emoji key for clipboard and settings; Cut takes the whole text, Copy ends the selection; the toolbar stays open for arrows and undo.
- Text: ẞ in all capitals, codes and card numbers suggested as asterisks, links not underlined, spell check in all keyboard languages, Emoji 18 once your phone can draw it.
- Gone: floating and split keyboard, the number pad key on the 123 page, the "Arrow key pad" switch that did nothing.
- Fixed: no suggestions after an install or update, lost touches in the typing record, backups without words about to be learned, cut-off large text, an old keyboard on the first setup page.
- Fixed: a dictionary could fail to load right after an install or update, leaving you without suggestions; German was searched twice while you type, which cost battery.

## 0.6.0

- A short introduction shows once, on the keyboard itself. You find it again under Help and about.
- The settings are sorted by what you want to do, with short, plain names. Every page has jump marks at the top.
- One page for your words: own, learned and blocked words and snippets. A deleted word can be brought back.
- Backup every week by itself into a folder you pick. You choose what is saved and what is restored.
- A failed restore changes nothing.
- Fixed: a word you had just allowed again could be blocked again after a restart.
- "Where you hit" shows which keys you often miss, if you record your typing.
- Removed: the collection of swipe data for HeliBoard.

## 0.5.0

- Snippets: type a shortcut like "mfg" and the whole text stands there as a suggestion. Set them up under Text correction > Snippets.
- Select text with the keyboard: tap Shift, then a cursor key. Or switch on the toolbar key "Select text", then every cursor key selects until you copy, delete or type.
- The toolbar can have its own row above the suggestions (Toolbar > Toolbar above the suggestions).
- The smileys stand in a grid of three, the ones you use most first.
- The clipboard history is a list now. Each clip shows its age and has buttons to edit and delete it; a deleted clip can be brought back for six seconds.
- Search the clipboard history, right above the keys.
- Fixed: a deleted clip could come back after a restart, because Android still held it.

## 0.4.0

Ten new things. All but the last can be switched off in the settings.

- Flick up from a letter key to type its capital.
- Flick up from the delete key to join the last two words: "Haus Tür" becomes "Haustür".
- Tap the first letters of a word and swipe the rest.
- Swipe over the suggestions on the way to start the word with a capital.
- Links, mail addresses, phone numbers and postal addresses in a copied text are offered on their own, beside the whole text.
- Trackers like utm_source are left out of copied links when you paste with the keyboard.
- The emoji page shows the emojis you use most first.
- The emoji search stays open, so you can pick several emojis. Closing it inserts them.
- The typed word stays among the suggestions, even if it is correct.
- A copied text is not suggested again once it was pasted, however you pasted it.

## 0.3.2

- Fixed: a quick tap on the space bar could move the cursor instead of typing a space. A swipe now needs a clear movement, at every cursor speed.
- Fixed: swiping on the delete key deleted about twice as many words as the finger passed.
- Fixed: a word you removed from the suggestions could come back after a restart.
- Fixed: restoring a backup that failed deleted your own layouts, a restore removed the swipe library, and learned words from the backup were lost again.
- Fixed: clips in the left column were hard to swipe away.
- Fixed: a very long copied text could make the clipboard history unusable. Texts over 400,000 characters stay out of it now, but can still be pasted.
- Fixed: "Select word" left out digits, for example in "1500m".
- Fixed: copying a long selection could cut it off in some apps.
- Fixed: delete did not go back to the previous box when typing a one-time code.
- Words with a hyphen keep it, and German compounds like "Hausboot" are no longer corrected to two words. "i.e." stays lower case.
- The emoji search always starts empty, and a smiley like :D no longer keeps it open.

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
