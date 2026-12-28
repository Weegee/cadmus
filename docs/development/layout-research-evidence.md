# Evidence for [key sizes, touch areas and thumb strain](layout-research.md)

State: 2026-12-28. **VERIFIED**: read on the linked page (often the abstract only, not re-read by hand) or in this code. **ASSUMED**: derived or a judgement. **UNVERIFIED**: second-hand, third-party or not found. "Not found" means the searches found nothing, not that nothing exists.

## Umlauts: eleven columns or long press

- VERIFIED: ä, ö and ü are about 1.5 % of German letters ([text sample][k29], [Wikipedia table][k7]).
- ASSUMED: an eleventh column makes every key 9 % narrower (7.0 to 6.3 mm on the example phone).
- VERIFIED: keys 7 mm wide had the fewest errors, also at 4 mm height; 40 people ([Kim 2012][k27]).
- UNVERIFIED: no study of errors or speed compares dedicated umlaut keys with long press.
- UNVERIFIED: how well any keyboard restores umlauts from a, o, u was not found. One report says iOS 13 no longer always turned "fur" into "für" ([press article][k13]).

German defaults elsewhere:

- UNVERIFIED, Gboard: third parties disagree, umlaut keys ([guide][k8]) or long press ([developer][k32]).
- UNVERIFIED, iOS: umlaut keys ([third-party][k38]). Apple's [help page][t16] names no German default.
- UNVERIFIED, SwiftKey: unknown; [Microsoft][t17] only describes long press.
- UNVERIFIED, Samsung: umlaut keys ([third-party guide][k9]).

## Sizes

- VERIFIED: minimum targets are [48 dp with 8 dp between them (Android)][t11], [44 pt, at least 28 pt (Apple)][t10], [24 CSS px (WCAG 2.2 AA)][t9]. ASSUMED: none is meant for keyboard keys.
- VERIFIED: for one-handed thumb targets, not keys, 9.2 to 9.6 mm were recommended; error rates did not differ significantly between sizes ([Parhi 2006][k26]).
- VERIFIED: a user-adjustable height gave fewer errors than the default on Korean QWERTY, no speed difference; 35 people, says nothing about a particular height ([2017 study][t13]).
- VERIFIED: keys at the periphery took longer, errors did not differ significantly (p = 0.32); 33 users ([Kang][k28]).
- UNVERIFIED: no phone study of key height alone, keyboard height or bottom margin was found.

## Touch areas

- VERIFIED, this code: a key's touch area spans the key and its gaps ([Key.java](../../app/src/main/java/helium314/keyboard/keyboard/Key.java)). Edge keys reach the keyboard's side padding ([KeyboardBuilder.kt](../../app/src/main/java/helium314/keyboard/keyboard/internal/KeyboardBuilder.kt)), which is zero by default in portrait ([Defaults.kt](../../app/src/main/java/helium314/keyboard/latin/settings/Defaults.kt)).
- VERIFIED, this code: the pressed key is chosen without a shift: vertical correction 0 dp ([config-common.xml](../../app/src/main/res/values/config-common.xml)).
- VERIFIED, this code: the decoder does expect taps lower, by 4 % of the row pitch in the second letter row and 9 % in the third ([touch-position-correction.xml](../../app/src/main/res/values/touch-position-correction.xml), loaded in [KeyboardParams.java](../../app/src/main/java/helium314/keyboard/keyboard/internal/KeyboardParams.java)).
- VERIFIED, this code: the default height of 205.6 dp is raised to at least 61.8 % of the screen width ([ResourceUtils.java](../../app/src/main/java/helium314/keyboard/latin/utils/ResourceUtils.java), [config.xml](../../app/src/main/res/values/config.xml)), then scaled to 90 % in portrait.
- ASSUMED, derived, not tried on a phone: the bottom row reaches one vertical gap into the bottom padding, leaving about 3 dp (0.45 mm) that hit nothing.
- VERIFIED: AOSP's LatinIME also includes the gaps in the touch area ([Key.java][t1]).
- UNVERIFIED: whether iOS or Gboard touch areas are gapless or reach further. An [Apple patent][t3] describes hidden, adjustable hit regions.
- VERIFIED: touches usually land below the aimed point ([2024 paper][k22]). No size in mm was found.
- VERIFIED: offsets differ by key, posture and person ([2024 paper][k22]).
- UNVERIFIED, second-hand: hits lie consistently below the target, further sideways at the edges ([Azenkot and Zhai][k23]).
- VERIFIED: in Gboard data users miss in different directions, and the scatter as a whole centres near zero ([paper][k24]).
- VERIFIED, abstract: shifting touch points cut errors by 9.1 % and raised speed by 2.2 % ([Henze 2012][k21]). A second search could not read these figures on [another page of the paper][t7]. The [Gboard paper][k24] quotes 7.7 % and 2.6 %.
- VERIFIED: Gboard maps touches to keys with a spatial model; a 2022 paper tests offsets of the key centres per user ([paper][k24]). Whether that shipped is not known.
- VERIFIED: the side Back gesture can collide with controls at the edge; apps can exclude regions from Back (`setSystemGestureExclusionRects`), but cannot opt out of the Home gesture ([Android][t5]). For keyboard keys there are only user reports ([example][t22]).

## Thumb, tendons, joints

Association and dose:

- VERIFIED: more texting, more new hand symptoms after a year (OR 2.0, mostly short-term); 7,092 young adults, self-report ([cohort][h1]).
- VERIFIED: a review reports odds ratios of 1.5 to 2.3 for De Quervain with more texting ([review][h3]); a study of problematic phone use in 491 people found [no rising gradient][h2].
- UNVERIFIED: no proof of cause and no safe number of hours or messages was found.
- VERIFIED: for repetitive manual work, not phones, a [meta-analysis][h4] found causation unproven.
- UNVERIFIED: no controlled study with an effect size on pain at the thumb base (CMC joint) was read.

Load (small laboratory studies; transfer to typing on a keyboard is ASSUMED):

- VERIFIED: with 3 mm buttons instead of 9 mm, a thumb-side muscle worked harder, tapping was slower and fatigue came after 78 s instead of 129 s; 20 older adults ([study][h7]).
- VERIFIED: bending and stretching the thumb loaded one thumb muscle more than sideways movement (same [study][h7]).
- VERIFIED: the thumb performed worst when strongly bent near its base, the lower corner on its side; 10 people ([motion capture][h6]).
- VERIFIED: one-handed use loaded thumb and shoulder muscles more than two-handed ([Lee][h11]); two hands went with more neck flexion ([37 people][h14]).
- VERIFIED: over 74 % of 37,000 volunteers typed with two thumbs and were faster ([Palin][k17]).

Gestures, holding, vibration:

- VERIFIED: tapping needed less fingertip force than the other gestures tested, except sliding right; 13 people, index finger and thumb, not keyboard swiping ([Asakawa 2017][s4]).
- VERIFIED: phone typing by tap or gesture reached 28 to 39 WPM with 1.0 to 3.6 % character errors, not split by method; gesture typing suited one hand on the move ([Reyal 2015][s1]).
- UNVERIFIED: nothing found on swipe against tap typing for finger travel, muscle activity or discomfort.
- UNVERIFIED: nothing found on the load of a long press, or on vibration changing touch force.

Prevention:

- VERIFIED: extra work breaks had little or no effect on pain or discomfort, low certainty ([Cochrane 2025][h17]); an older review saw less neck and arm discomfort in two studies, very low certainty ([Cochrane 2018][h18]).
- VERIFIED: 12 weeks of exercise and posture training improved arm symptom scores in 100 students; thumb pain not reported ([trial][h20]).
- VERIFIED: discomfort rose over 30 minutes of phone gaming; the authors advise under 20 minutes; 12 people, no typing ([study][h19]).
- VERIFIED: word suggestions save taps but did not make typing faster ([lab][h21], [15,000 users][h22]).
- VERIFIED as advice, not as a tested effect: voice input ([hand surgeon][h23], [review][h15]).
- UNVERIFIED: nothing found on autocorrection and strain.

## Time cost of a long press

- VERIFIED: AOSP waits 300 ms by default, adjustable from 100 to 700 ms ([config][t14]). This keyboard uses 200 ms ([Defaults.kt](../../app/src/main/java/helium314/keyboard/latin/settings/Defaults.kt)).
- UNVERIFIED: no measured cost against a dedicated key, and no official Gboard or iOS keyboard default.

[h1]: <https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=EXT_ID:29549890+OR+EXT_ID:37974168+OR+EXT_ID:41702664+OR+EXT_ID:42079486+OR+%28AUTH:Gustafsson+AND+%22texting%22+AND+%22young+adults%22%29&format=json&resultType=core&pageSize=8>
[h2]: <https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=EXT_ID:42443531+OR+EXT_ID:42087099+OR+EXT_ID:41885377+OR+EXT_ID:27743608+OR+EXT_ID:33667881&format=json&resultType=core&pageSize=5>
[h3]: <https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=%28TITLE:%22Ultrasonographic%22+AND+TITLE:%22texting%22%29+OR+%28TITLE:%22thumb%22+AND+TITLE:%22mobile+phone%22+AND+TITLE:%22ultraso%22%29+OR+EXT_ID:25170777+OR+DOI:%2210.1142/S2424835520300029%22+OR+PMCID:PMC13229606+OR+DOI:%2210.1007/s00264-026-06950-9%22&format=json&resultType=core&pageSize=8>
[h4]: <https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=%28AUTH:%22Inal+EE%22+AND+smartphone%29+OR+EXT_ID:24018448+OR+%28TITLE:%22de+Quervain%22+AND+TITLE:%22work-related%22+AND+TITLE:%22meta-analysis%22%29+OR+%28TITLE:guideline+AND+%28TITLE:%22de+Quervain%22+OR+TITLE:%22thumb+base%22%29%29&format=json&resultType=core&pageSize=7>
[h6]: <https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=EXT_ID%3A22858316%20OR%20PMCID%3APMC4967054%20OR%20PMCID%3APMC4161376%20OR%20DOI%3A%2210.1016%2Fj.apergo.2023.103988%22%20OR%20TITLE%3A%22curved%20keyboard%20design%20on%20the%20large%20smartphone%22%20OR%20EXT_ID%3A29866313%20OR%20PMCID%3APMC7641204&format=json&resultType=core&pageSize=8>
[h7]: <https://www.ebi.ac.uk/europepmc/webservices/rest/PMC4967054/fullTextXML>
[h11]: <https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=EXT_ID:22317659%20OR%20EXT_ID:21547792%20OR%20TITLE:%22muscle%20activity%20in%20using%20touchscreen%20smartphone%22%20OR%20TITLE:%22smartphone%20use%20on%20upper%20extremity%20muscle%20activity%22%20OR%20(TITLE:smartphone%20AND%20TITLE:size%20AND%20TITLE:muscle)&format=json&resultType=core&pageSize=8>
[h14]: <https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=PMCID:PMC7641204%20OR%20PMCID:PMC4967054%20OR%20PMCID:PMC7045664%20OR%20(TITLE:%22texting%22%20AND%20AUTH:%22Xie%20Y%22)%20OR%20(TITLE:%22texting%22%20AND%20AUTH:%22Gustafsson%20E%22)&format=json&resultType=core&pageSize=10>
[h15]: <https://www.mdpi.com/2306-5354/12/11/1145>
[h17]: <https://www.cochrane.org/evidence/CD012886_work-break-schedules-preventing-musculoskeletal-symptoms-and-disorders-healthy-workers>
[h18]: <https://www.ebi.ac.uk/europepmc/webservices/rest/search?query=PMCID%3APMC7045664%20OR%20PMCID%3APMC11064880%20OR%20EXT_ID%3A29866313%20OR%20PMCID%3APMC6517177&format=json&resultType=core&pageSize=4>
[h19]: <https://pmc.ncbi.nlm.nih.gov/articles/PMC7045664>
[h20]: <https://pmc.ncbi.nlm.nih.gov/articles/PMC6385141>
[h21]: <https://research.google/pubs/pub45731>
[h22]: <https://api.crossref.org/works?query=Typing+Behavior+is+About+More+than+Speed+word+suggestions+Lehmann&rows=1&select=title,abstract,DOI,issued>
[h23]: <https://uknow.uky.edu/uk-healthcare/texting-thumb-real-there-are-ways-find-relief>
[k7]: <https://de.wikipedia.org/wiki/Buchstabenh%C3%A4ufigkeit>
[k8]: <https://www.techbone.de/android/tastatur-umlaute-deaktivieren-oder-aktivieren>
[k9]: <https://www.techbone.de/samsung/umlaute-auf-tastatur-deaktivieren-oder-anzeigen>
[k13]: <https://www.iphone-ticker.de/autokorrektur-unter-ios-13-fehlende-umlaute-sind-ein-feature-148375/>
[k17]: <https://userinterfaces.aalto.fi/typing37k>
[k21]: <https://www.offis.de/en/offis/publication/observational-and-experimental-investigation-of-typing-behaviour-using-virtual-keyboards-on-mobile-devices.html>
[k22]: <https://arxiv.org/html/2410.02264v1>
[k23]: <https://www.yorku.ca/mack/hcii2020b.html>
[k24]: <https://arxiv.org/html/2209.11311v1>
[k26]: <https://www.microsoft.com/en-us/research/?p=155150>
[k27]: <https://koreascience.or.kr/article/JAKO201217449890420.pub?orgId=kiie>
[k28]: <https://pdfs.semanticscholar.org/79c8/3573dcf1131309eab450dbf78befb7ce7637.pdf>
[k29]: <https://www.sttmedia.com/characterfrequency-german>
[k32]: <https://github.com/VibeVoice/VibeVoiceBoard/pull/26>
[k38]: <https://www.giga.de/smartphones/iphone-3gs-apple/tipps/ipad-iphone-tastatur-umlaute-anzeigen-und-ausblenden/>
[s1]: <https://research-repository.st-andrews.ac.uk/handle/10023/6882?show=full>
[s4]: <https://eutils.ncbi.nlm.nih.gov/entrez/eutils/efetch.fcgi?db=pubmed&id=28314216&rettype=abstract&retmode=text>
[t1]: <https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/refs/heads/main/java/src/com/android/inputmethod/keyboard/Key.java>
[t3]: <https://patents.google.com/patent/US8232973B2/en>
[t5]: <https://developer.android.com/develop/ui/views/touch-and-input/gestures/gesturenav>
[t7]: <https://www.offis.de/offis/publikation/observational-and-experimental-investigation-of-typing-behaviour-using-virtual-keyboards-on-mobile-devices.html>
[t9]: <https://www.w3.org/TR/WCAG22/>
[t10]: <https://developer.apple.com/tutorials/data/design/human-interface-guidelines/accessibility.json>
[t11]: <https://support.google.com/accessibility/android/answer/7101858>
[t13]: <https://www.koreascience.or.kr/article/JAKO201718054544800.page>
[t14]: <https://android.googlesource.com/platform/packages/inputmethods/LatinIME/+/refs/heads/main/java/res/values/config-common.xml>
[t16]: <https://support.apple.com/guide/iphone/type-with-the-onscreen-keyboard-iph3c50f96e/ios>
[t17]: <https://support.microsoft.com/en-US/swiftkey-keyboard/how-do-i-insert-accented-characters-in-microsoft-swiftkey-keyboard>
[t22]: <https://community.samsung.com/us/conversations/Galaxy-S25/S25-Ultra-Going-home-when-typing/us_3157147>
