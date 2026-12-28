# Changelog

## Unreleased

- New: select a word and tap a suggestion to replace it. Clearing the clipboard history in the clipboard view can be undone.
- The language key stays on the 123 page, the spell checker knows all your keyboard languages, and the dead "Arrow key pad" switch is gone.
- The 123 and #+= pages are arranged as on the iPhone, an apostrophe there returns to the letters, and mail and web address fields show keys such as @ or .com. The number pad key is gone from the 123 page; clipboard and settings are on the emoji key (hold it).
- Cut without a selection takes the whole text, Copy ends the selection, words in all capitals keep ß as ẞ, and a copied one-time code or card number is suggested as asterisks (a tap still pastes it).
- Fixed: your typing record no longer loses touches when fingers overlap, when you type fast or swipe the next word, and it knows how long the space bar was held.
- A new word is learned after typing it twice (four times if it looks like a typo), also with two languages, though not from a capital at a sentence start. Possible typos are marked at the top of Learned.
- New under Writing, both off from the start: "Learn where I tap" moves the touch areas, "Learn from my slips" weighs confused letters in the correction and stops what you keep taking back. Numbers only, no words.
- The 123 and #+= pages are arranged as on the iPhone and lost the number pad key; mail and web address fields show keys such as @ or .com. Clipboard and settings: hold the emoji key.
- The bottom row is the iPhone's (123, emoji, space, enter), and the 123 and #+= pages are arranged as on the iPhone. Mail and web address fields show keys such as @ or .com.
- Clipboard and settings are on the emoji key: hold it. The floating and the split keyboard are gone.
- Brackets and quotes close by themselves (switch it off under Writing). Caps lock ends once a message is sent. An emoji from the suggestions goes next to the word.
- The toolbar stays open while you use arrows, undo and redo, switched-on keys are coloured, and closing the number pad or D-pad returns to the letters.
- Fixed: your typing record no longer loses touches when fingers overlap or you swipe the next word, and it knows how long the space bar was held.
- A copied one-time code or card number shows as asterisks in the suggestion. The settings search asks for the language of the settings.
- Fewer wrong letters: higher keys in landscape (a height you set stays), edge touches hit a key, and in portrait the letters react a little further left.
- New: a debug log, on from the start, records speed and faults, never what you type. It is under Help and about.
- New: `tools/replay` compares your recorded typing in Cadmus and HeliBoard 4.2, `tools/usage-report` turns it into numbers without words.
- Fixed: the typing record no longer loses touches when fingers overlap or you swipe the next word, keeps period and comma, and knows how long the space bar was held.
- A copied one-time code or card number shows as asterisks in the suggestion. The settings have a field to try the keyboard in, and their search field uses your language.
- Fewer wrong letters: higher keys in landscape, touches at the edge hit a key, and letters in portrait react a little further left.
- New: a debug log that records speed and faults, never what you type (Help and about), and tools to compare your recorded typing without showing words.
- Fixed: single letters and links are not underlined, a space follows punctuation without suggestions, words starting with digits are suggested earlier, - and + offer a minus sign.
- Fixed: your typing record no longer loses touches when you type fast or fingers overlap, and knows how long the space bar was held.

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
