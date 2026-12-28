# Key sizes, touch areas and thumb strain

State: 2026-12-28. Every claim and its limits: [evidence](layout-research-evidence.md).

**VERIFIED**: read on the linked page (often the abstract only) or in this code. **ASSUMED**: derived or a judgement. **UNVERIFIED**: second-hand, third-party or not found.

## Result

- Keep ten columns with ä, ö, ü, ß on long press. ASSUMED: no study compares this with eleven columns.
- Type with two thumbs: [faster][k17], [less muscle load][h11]. VERIFIED. Keep the full width. ASSUMED.
- Keep touch areas gapless. Learn in the decoder where each key is really hit; do not move the touch areas. ASSUMED, from [Azenkot and Zhai, second-hand][k23] and [Henze][k21].
- Heavy texting goes with [symptoms][h1]; cause is not shown. VERIFIED. No measure proven to prevent thumb disorders was found. UNVERIFIED.
- Whether swiping or tapping spares the thumb is unknown. Offer both. UNVERIFIED: no comparison found.

## This keyboard today

Portrait, default settings, on a 6.7-inch phone 448 dp wide at 489 ppi (ASSUMED example; sizes derived from the code):

- ASSUMED: keyboard 70 mm wide, four rows 39 mm (249 dp) high: a minimum height (61.8 % of the width) raises the default, then 90 % applies.
- ASSUMED: key with its gap 7.0 × 9.4 mm, visible key 6.2 × 8.0 mm (gaps 4.9 and 8.8 dp).
- VERIFIED: Android asks for targets of [48 dp][t11], here 7.5 mm.
- VERIFIED in the code: touch areas include the gaps, and the pressed key is the one under the finger. Long press after 200 ms ([AOSP: 300 ms][t14]).
- VERIFIED in the code: the decoder expects taps below the key centre in the middle and lower letter rows (ASSUMED: 0.4 and 0.8 mm).
- ASSUMED: about 0.45 mm at the very bottom hits no key.

## Measures

The trade-offs are judgements (ASSUMED) unless linked.

| Measure | Recommended | Evidence | Trade-off: speed, errors, strain |
| --- | --- | --- | --- |
| Columns | 10, umlauts on long press | ASSUMED; [7 mm wide keys erred least][k27] | Each umlaut costs a hold (about 1.5 % of letters); 11 columns make every key 9 % narrower |
| Key width, with gap | At least 7 mm, so full width | ASSUMED; [7 mm beat 4 mm, 40 people][k27] | Wide keys are harder to reach with one thumb |
| Row pitch, gap included | 7.5 to 9.5 mm, user's choice | ASSUMED; from [48 dp][t11], [9.2 to 9.6 mm thumb targets][k26], [adjustable height][t13] | Taller: less text visible, longer travel |
| Touch area | No dead gaps, edge keys to the edge | ASSUMED; [AOSP does this][t1] | At the edges it can collide with [Back and Home gestures][t5] |
| Touch offset | In the decoder, per key, learned | ASSUMED; [a shift cut errors 9.1 %][k21]; [Gboard tests per-user offsets][k24] | A badly learned offset adds errors |
| Bottom margin | By comfort; today 1.8 mm, above the gesture bar | UNVERIFIED: no phone study found | Higher: less screen |
| Thumbs and reach | Two thumbs; with one, keep frequent actions out of its [bottom corner][h6] | VERIFIED in small studies; the corner advice ASSUMED | Two thumbs: [more neck flexion][h14] |
| Long press delay | 200 to 300 ms | ASSUMED; no load study found | Shorter: faster, more unwanted popups |
| Flick instead of long press | As an extra, not the only way | ASSUMED; [tapping needs less force than most gestures][s4] | Saves the hold, may cost force and slips |
| Swipe typing | Offer it | UNVERIFIED for strain; [suits one hand on the move][s1] | [Errors a major issue, most when gliding][s1] |
| Vibration | By taste | UNVERIFIED: nothing found | Unknown |
| Breaks | When it hurts; no fixed interval | VERIFIED: [little or no effect in workplaces][h17] | Voice input saves taps: [advised][h23], effect UNVERIFIED |

[h1]: <https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=EXT_ID:29549890+OR+EXT_ID:37974168+OR+EXT_ID:41702664+OR+EXT_ID:42079486+OR+%28AUTH:Gustafsson+AND+%22texting%22+AND+%22young+adults%22%29&format=json&resultType=core&pageSize=8>
[h6]: <https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=EXT_ID%3A22858316%20OR%20PMCID%3APMC4967054%20OR%20PMCID%3APMC4161376%20OR%20DOI%3A%2210.1016%2Fj.apergo.2023.103988%22%20OR%20TITLE%3A%22curved%20keyboard%20design%20on%20the%20large%20smartphone%22%20OR%20EXT_ID%3A29866313%20OR%20PMCID%3APMC7641204&format=json&resultType=core&pageSize=8>
[h11]: <https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=EXT_ID:22317659%20OR%20EXT_ID:21547792%20OR%20TITLE:%22muscle%20activity%20in%20using%20touchscreen%20smartphone%22%20OR%20TITLE:%22smartphone%20use%20on%20upper%20extremity%20muscle%20activity%22%20OR%20(TITLE:smartphone%20AND%20TITLE:size%20AND%20TITLE:muscle)&format=json&resultType=core&pageSize=8>
[h14]: <https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=PMCID:PMC7641204%20OR%20PMCID:PMC4967054%20OR%20PMCID:PMC7045664%20OR%20(TITLE:%22texting%22%20AND%20AUTH:%22Xie%20Y%22)%20OR%20(TITLE:%22texting%22%20AND%20AUTH:%22Gustafsson%20E%22)&format=json&resultType=core&pageSize=10>
[h17]: <https://www.cochrane.org/evidence/CD012886_work-break-schedules-preventing-musculoskeletal-symptoms-and-disorders-healthy-workers>
[h23]: <https://uknow.uky.edu/uk-healthcare/texting-thumb-real-there-are-ways-find-relief>
[k17]: <https://userinterfaces.aalto.fi/typing37k>
[k21]: <https://www.offis.de/en/offis/publication/observational-and-experimental-investigation-of-typing-behaviour-using-virtual-keyboards-on-mobile-devices.html>
[k23]: <https://www.yorku.ca/mack/hcii2020b.html>
[k24]: <https://arxiv.org/html/2209.11311v1>
[k26]: <https://www.microsoft.com/en-us/research/?p=155150>
[k27]: <https://koreascience.or.kr/article/JAKO201217449890420.pub?orgId=kiie>
[s1]: <https://research-repository.st-andrews.ac.uk/handle/10023/6882?show=full>
[s4]: <https://eutils.ncbi.nlm.nih.gov/entrez/eutils/efetch.fcgi?db=pubmed&id=28314216&rettype=abstract&retmode=text>
[t1]: <https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/refs/heads/main/java/src/com/android/inputmethod/keyboard/Key.java>
[t5]: <https://developer.android.com/develop/ui/views/touch-and-input/gestures/gesturenav>
[t11]: <https://support.google.com/accessibility/android/answer/7101858>
[t13]: <https://www.koreascience.or.kr/article/JAKO201718054544800.page>
[t14]: <https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/refs/heads/main/java/res/values/config-common.xml>
