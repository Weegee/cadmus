# Learning where the taps land

State: built, **off from the start**, as it misses the [rule for a stage](replay.md#the-rule-for-a-stage). The switch is **Writing > Learn where I tap**.

## What it learns

Per key: how far from its middle the taps meant for it land, and how much they scatter. Offsets count in widths and heights of the common key, so size and height of the keyboard do not matter. Portrait and landscape are kept apart.

| Taken as proof | Not taken |
| --- | --- |
| Words left as typed | Swiped words, snippets, resumed words |
| Corrections still standing when the next word or field comes | Corrections taken back |
| A deleted letter and the neighbouring one typed instead | Keys that are no neighbours |

Never in password fields, in incognito mode, or where an app forbids learning. It does not need the typing record. Only numbers are stored, in `cadmus_touch.json`; the backup takes them with the settings.

## What it changes

- **The choice of the key** (`TouchAreas`): the area of a key moves towards its taps and grows or shrinks by up to 15 % with their scatter. The inner half of every key is always its own. Of the space bar only the height is learned; its width stays.
- **The correction** (`ProximityInfo`): the sweet spot of a letter moves the same way, when the keyboard is next built.
- Without anything learned both are exactly as before. The shift of `LETTERS_LEFT` is the starting value, not added on top.

## Guards

| Guard | Value |
| --- | --- |
| Furthest a key area moves | a quarter key |
| Taps to move half the way | 10 |
| Taps a key remembers; older ones fade | 100 |
| Taps that count after a change of layout | 5 per key |
| Layouts kept | 12, the one learned on longest ago goes first |

A layout is told apart by its letters in their rows and the size of its keys. A new one starts from the one learned on last in the same orientation; going back finds the old values.

## Measured

`replay.py --learn` lets this checkout learn from the older words first. Against the same code without learning (2026-12-28, one person's record):

- German: clearly more words typed right, but after the correction one word more was wrong and the share of false corrections was a little higher.
- English: fewer errors, on too few words to tell.
- Time per key: not slower.
- With the learning in the choice of the key only, German word errors got worse; moving the sweet spots too takes that back.

So the stage is off from the start. Try again with a longer record. The replay cannot use deleted letters, which the phone does learn from. Behaviour on a phone is untested.

## Sources

The idea of a model per key with an anchor follows Gboard's published work (see [recording](recording.md)) and what forks of HeliBoard describe. No code of another project was copied.
