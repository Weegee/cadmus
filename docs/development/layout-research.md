# Key sizes, touch areas and thumb strain

State: 2026-12-28. Limits of each claim: [evidence](layout-research-evidence.md). What Cadmus made of it: [decision](layout-decision.md).

**VERIFIED**: read by the research tool on the linked page (often the abstract only, not re-read by hand) or in this code. **ASSUMED**: derived or a judgement. **UNVERIFIED**: second-hand or not found.

## Result

- Keep ten columns, umlauts on long press. ASSUMED: no comparison found.
- Type with two thumbs: [faster][k17], [less muscle load][h11]. VERIFIED.
- Keep touch areas gapless; learn in the decoder where each key is really hit. ASSUMED.
- Heavy texting goes with [symptoms][h1]. VERIFIED. No proof of cause or of prevention found. UNVERIFIED.
- Whether swiping or tapping spares the thumb is unknown. Offer both. UNVERIFIED.

## The keyboard before the decision

Portrait, default settings, example phone 448 dp wide at 489 ppi.

- ASSUMED, from the code: four rows 39 mm high (a minimum height raises the default). Key with gap 7.0 × 9.4 mm, visible 6.2 × 8.0 mm.
- VERIFIED in the code: touch areas include the gaps; the decoder expects taps below the centre in two letter rows; long press after 200 ms.
- ASSUMED: 0.45 mm at the very bottom hits no key.

## Measures

The trade-offs are judgements (ASSUMED) unless linked.

| Measure | Recommended | Evidence | Trade-off: speed, errors, strain |
| --- | --- | --- | --- |
| Columns | 10, umlauts held | ASSUMED; [7 mm keys erred least][k27] | Umlauts need a hold; 11 columns make keys 9 % narrower |
| Key width, with gap | At least 7 mm: full width | ASSUMED; [7 mm beat 4 mm][k27] | Harder to reach with one thumb |
| Row pitch, with gap | 7.5 to 9.5 mm, user's choice | ASSUMED; [48 dp][t11], [9.2 to 9.6 mm targets][k26], [adjustable height][t13] | Taller: less text visible, longer travel |
| Touch area | No dead gaps, to the edges | ASSUMED; [as in AOSP][t1] | Can collide with [Back and Home][t5] |
| Touch offset | Per key, learned | ASSUMED; [a shift cut errors 9.1 %][k21], [per user][k24] | Learned badly, it adds errors |
| Bottom margin | By comfort; today 1.8 mm | UNVERIFIED: no phone study found | Higher: less screen |
| Thumbs and reach | Two; with one, frequent actions out of the [bottom corner][h6] | VERIFIED studies, ASSUMED advice | Two: [more neck flexion][h14] |
| Long press | 200 to 300 ms ([AOSP: 300][t14]) | ASSUMED; no load study found | Shorter: faster, more unwanted popups |
| Flick | Extra to long press | ASSUMED; [tapping needs less force than most gestures][s4] | No hold, maybe more force and slips |
| Swipe typing | Offer it | UNVERIFIED for strain; [suits one hand on the move][s1] | [Errors a major issue, most when gliding][s1] |
| Breaks | When it hurts, no fixed interval | VERIFIED: [little or no effect at work][h17] | Voice input saves taps: [advised][h23], effect UNVERIFIED |

[h1]: <https://pubmed.ncbi.nlm.nih.gov/27633215/>
[h6]: <https://pubmed.ncbi.nlm.nih.gov/22858316/>
[h11]: <https://pubmed.ncbi.nlm.nih.gov/26180311/>
[h14]: <https://pubmed.ncbi.nlm.nih.gov/29409630/>
[h17]: <https://www.cochrane.org/evidence/CD012886_work-break-schedules-preventing-musculoskeletal-symptoms-and-disorders-healthy-workers>
[h23]: <https://uknow.uky.edu/uk-healthcare/texting-thumb-real-there-are-ways-find-relief>
[k17]: <https://userinterfaces.aalto.fi/typing37k>
[k21]: <https://www.offis.de/en/offis/publication/observational-and-experimental-investigation-of-typing-behaviour-using-virtual-keyboards-on-mobile-devices.html>
[k24]: <https://arxiv.org/html/2209.11311v1>
[k26]: <https://www.microsoft.com/en-us/research/?p=155150>
[k27]: <https://koreascience.or.kr/article/JAKO201217449890420.pub?orgId=kiie>
[s1]: <https://research-repository.st-andrews.ac.uk/handle/10023/6882?show=full>
[s4]: <https://pubmed.ncbi.nlm.nih.gov/28314216/>
[t1]: <https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/refs/heads/main/java/src/com/android/inputmethod/keyboard/Key.java>
[t5]: <https://developer.android.com/develop/ui/views/touch-and-input/gestures/gesturenav>
[t11]: <https://support.google.com/accessibility/android/answer/7101858>
[t13]: <https://www.koreascience.or.kr/article/JAKO201718054544800.page>
[t14]: <https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/refs/heads/main/java/res/values/config-common.xml>
