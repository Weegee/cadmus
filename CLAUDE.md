# Cadmus

Android keyboard, public fork of HeliBoard 4.3-beta2 (GPL-3.0). Version format: SemVer. House HIG parts: mobile, docs.

- Lean: German and English, Android 12 and later, 64-bit ARM. What is not used is deleted. Fixes from HeliBoard are picked by hand, there are no upstream merges. New code goes to `helium314/keyboard/cadmus/`.
- No internet permission, ever. Typed words never leave the phone and never go into logs, issues, tests or this repository.
- The closed swipe library is never bundled. No code from FUTO Keyboard, Gboard or a reverse-engineered library.
- The bottom row is the iPhone's: only 123 and emoji, where iOS has them, change the view. No comma or period key in text fields.
