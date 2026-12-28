# The layout Cadmus starts with, and why

State: 2026-12-28. This page decides; the facts are in [layout-research.md](layout-research.md) and its evidence page.

The rule: fewer errors before speed, strain never worse than before. Without a clear difference the iPhone's layout wins.

"Own recordings" means recorded typing, evaluated with `tools/usage-report` and `tools/replay`. The figures stay private; this page only says which way they point.

## Decisions

| Point | Default | Reason | Source |
| --- | --- | --- | --- |
| Columns, umlauts | 10, umlauts held | With 11 columns the same touches miss clearly more often. Most umlauts come from the correction, hardly any from a long press | Own recordings; [research](layout-research.md) |
| Key width | Full width in portrait, 12 % free on each side in landscape | At least 7 mm wide on a 448 dp phone. Narrower keys miss more. In landscape the keys are about 11 mm wide, so they can stay | [Kim 2012][k27] |
| Row height, portrait | 90 % setting: 60 dp, about 9.4 mm on a 448 dp phone | Same as the iPhone (56 pt, 9.3 mm). Higher rows save few errors in the recordings and lengthen each reach | [iPhone measured][ios]; own recordings |
| Row height, landscape | **85 %, was 67 %**: 44 dp, about 6.8 mm | It was 34 dp, 5.4 mm. The iPhone has 40 pt, 6.6 mm. Too few recordings in landscape to say more | [iPhone measured][ios] |
| Bottom margin | Portrait 12 dp, landscape none | Touches on the space bar land in its middle, not too low | Own recordings |
| Touch areas, gaps | None between the keys | Was so before | [AOSP][t1] |
| Touch areas, edge | **To the edge of the keyboard, at most half a key outside a key** | The strips above the top row and below the bottom row took no touch. In landscape the hands hold the phone beside the keys, so the rest stays dead | Judgement |
| Touch areas, up and down | As drawn; the gap below a key belongs to it | That alone puts the border between two rows where the fewest touches are lost. Moving it further loses more | Own recordings |
| Touch areas, sideways | **Letters in portrait: a tenth of a key further left than drawn**, about 0.7 mm | Both thumbs land left of the letters. Replayed, more words were typed right; in German fewer were wrong after the correction and fewer corrected falsely. English has too few words to tell. Row of the space bar, symbols and landscape: no recordings that show it, so as drawn. Formally misses the rule for a stage, see Limits | Own recordings; [a shift cut errors in a study][k21] |
| Space bar | Nearly half of the width, as on the iPhone | Touches stay well inside | Own recordings; set with the iPhone's bottom row |
| Shift and delete | Drawn 1.35 letters wide, touch area 1.5 | As on the iPhone, without a gap that takes no touch | Set with the iPhone's bottom row |
| Long press | 200 ms | Taps end long before, so nothing opens by accident. A longer hold would only cost time and strain | Own recordings; [AOSP has 300][t14] |
| Thumbs and joints | Nothing lengthens a reach in portrait. In landscape a row is 1.4 mm higher, still lower than in portrait | No study found shows that a layout prevents pain. So the way taken is fewer touches and holds: umlauts by the correction, swiping as a choice | [Research](layout-research.md); judgement |

## Limits

- One person's recordings, mostly German and portrait. In [Gboard's data][k24] people miss in different directions, so the shift to the left is only a starting value. Learning per key is to replace it; the recordings hold the place that was touched, not the shifted one.
- The shift to the left formally misses the [rule for a stage](replay.md#the-rule-for-a-stage), which asks for fewer word errors in German and in English and for no lost time. German passes on errors. English got slightly worse, on so few words that a single one decides. The time was measured on a busy computer, and the code it times did not change. The shift stays because the gain in German is clear, because it can be undone in one constant, and because learning per key replaces it. If a replay with more English words still shows more errors there, it goes.
- A replay is not typing: fingers get used to a keyboard. Landscape and strain are unmeasured.
- The iPhone's sizes come from a [third-party measurement][ios] of iOS 27, not from Apple.

## Where it is set

- `Defaults.kt`: sizes and long press. All sizes follow the width or height of the screen, none is fixed to one phone.
- `cadmus/TouchAreas.kt`: touch areas. Correction and swiping get the place that was touched.
- `cadmus/NewDefaults.kt`: a stored value that equals the old default gives way once, at the update. Any other value stays.

[ios]: <https://github.com/hookr-dev/YapStack/pull/267>
[k21]: <https://www.offis.de/en/offis/publication/observational-and-experimental-investigation-of-typing-behaviour-using-virtual-keyboards-on-mobile-devices.html>
[k24]: <https://arxiv.org/html/2209.11311v1>
[k27]: <https://koreascience.or.kr/article/JAKO201217449890420.pub?orgId=kiie>
[t1]: <https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/refs/heads/main/java/src/com/android/inputmethod/keyboard/Key.java>
[t14]: <https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/refs/heads/main/java/res/values/config-common.xml>
