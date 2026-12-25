# YWM Keyboard handoff: continue cold, seamlessly

Last updated: 2026-12-25, after 0.6.9.19 delivery.

## Governing document

`CONTINUATION.md` in this repo is god for this project. The user said so
explicitly on 2026-12-24. This HANDOFF.md is a detailed expansion for a
new Muse picking the project up cold when another Muse hits its limit.
If HANDOFF.md and CONTINUATION.md ever disagree, CONTINUATION.md wins
and HANDOFF.md gets fixed in the same commit. If either disagrees with
verified reality (repo code, CI, APK bytes, device verdict), reality
wins and both files get fixed in the same commit.

## Maintenance rule, binding

Update this file and CONTINUATION.md with EVERY new discovery, change,
edit, build, delivery, user correction, and device verdict. No build is
done until the docs match it. Add a dated entry to the changelog at the
bottom of this file each time. Never record passwords, tokens, private
keys, keystore files, or credential values here or anywhere in this
repo. This repo is public. Signing material is kept outside the repo
and is only ever referred to generically.

## What this project is and why it exists

YWM Keyboard, package `com.muse.ywmkeyboard`, label exactly
"YWM Keyboard". Public fork `abdelnasser-tech/ywmkeyboard` of
wasi-master/wmkeyboard (MIT, Kotlin and Compose), renamed from
wmkeyboard on 2026-12-24. Branch `main` is the delivery branch.

Goal, user stated: 1:1 parity with the user's Yandex Keyboard 134.3
setup on his Galaxy S25 Ultra (SM-S938U, America/Chicago), plus an
exact copy of the Samsung Keyboard (Honeyboard 5.9.50.57) suggestion
bar animation as the default and preferred animation, with the Yandex
fade kept as an option. Daily upstream sync. No proprietary Yandex or
Samsung code or assets in the repo, ever: original code from observed
behavior and measured numbers only. Decompiles stay out of the repo.

Yandex parity facts that define the target: height multiplier portrait
1.5, night background pure black, text white, accent pure red, editor
panel 44dp, suggest panel 48dp, editor order to-start, select-all, up,
left, select, right, down, copy, paste, to-end. Long-press 250ms in
his Yandex setup, including toolbar hold.

## Current state at handoff

- Current delivered version: 0.6.9.19, versionCode base 71, manifest
  versionCode 712. Previous 0.6.9.18, versionCode base 70, manifest
  versionCode 702. Previous 0.6.9.17 main `aa90e2e0` SHA-256
  `c5a0e785daf1365317b5e7e908e68a984f1d1857f375a23fb6c173b8f17094c6`.
- Signer certificate SHA-256, verified identical certificate bytes in
  every delivered APK 0.6.9.8 through 0.6.9.17:
  `3cafd552f5740735a78d41a0494553f8f9f4b43d3485578530469612f14666f5`.
  Builds install over each other, no uninstall. A different signer is
  not an update, ever.
- No build is in progress at handoff. Next version is 0.6.9.20,
  versionCode base 72, manifest 722, unless the user directs otherwise.
  Assemble succeeded run 51842341299 job 160275871843 on main 26049af8 after one compile-fix push for autofill hints. APK 179278932 bytes SHA-256 a26d8bb6d5a08151ee1bb02fedee9786b145a30561c5473a7c3b36be3934f61e, signer certificate bytes identical to recorded cert, label YWM Keyboard, package com.muse.ywmkeyboard, versionCode 712, arm64-v8a only.
- Device verdicts still owed are listed under Remaining work. Nothing
  in that list may be claimed fixed until the user reports it on device.

## Architecture and key files

Upstream WM Keyboard structure: `:app` (IME service, Compose UI,
settings), `:core:settings` (settings repository and migrations),
core suggestion and prediction engines, native dictionaries. About
1 GB and 15,300 files, almost all upstream. Clone sparse and blobless,
never full.

Fork-critical files, know these first:

- `CONTINUATION.md`: governing truth, hard rules, measured numbers.
- `app/.../ime/KeyboardScreen.kt`: strip tools, DraggableTool hold
  behavior, PinnedToolCell, paste hold-to-clipboard threshold firing.
- `app/.../ime/WMKeyboardService.kt`: keyboard start, migration call
  sites, suggestion strip wiring.
- `app/.../SamsungMorph.kt` and `StripFade.kt`: Samsung suggestion
  morph and Yandex fade. Samsung exactness lives here.
- `app/.../YandexTheme.kt` and `app/.../app/ThemeScreens.kt`: Yandex
  preset. Preset edits alone never fix existing installs.
- `core/settings/.../SettingsRepository.kt`: stored settings and every
  one-time flagged migration. Stored values win over presets.
- Suggestion engine files (SuggestionEngine, Inflections,
  OneEditWords): plural generation, one-edit typo recall, valid-word
  protection, language separation.
- `ClipboardFields.kt`: saved clip cards, shortcut tag chip, Add
  shortcut affordance, editor Shortcut field.
- Accessibility service and its XML config: screen reading, gesture
  passthrough, explore-by-touch kill-switch. Touch safety lives here.
- `gradle.properties`: `wmkb.versionCode` and `wmkb.versionName`, the
  single version source. Manifest versionCode appends the arm64 digit,
  so base 69 ships as 692.
- `release-notes/<version>.md`: real notes per delivered build. Never
  copy upstream notes as fork notes. That was a real defect, fixed.

## Build, CI, signing, verification, delivery

- CI delivery job is "Assemble standard intl debug", which despite the
  name builds the signed release artifact `apk-standard-intl-release`
  via `assembleIntlRelease -Pwmkb.abi=arm64-v8a`. Judge delivery by
  that job, not by overall run color.
- Inherited red jobs, upstream also red: unit tests, docs build, dex
  method limits. Fork-side reds to keep fixing: prediction evals,
  settings links. A red overall run with green assemble still delivers.
- Maven Central rate-limited CI with HTTP 429 on 2026-12-24. Fix in
  tree: Google Maven Central mirror first in both
  `settings.gradle.kts` and `build-logic/settings.gradle.kts`, Central
  stays fallback. Do not remove the mirror.
- Signing happens in CI through repo secrets. Signing material is kept
  outside the repo. Never commit it, never paste it, never describe
  its values.
- Before every delivery verify from the APK itself: label
  YWM Keyboard, package `com.muse.ywmkeyboard`, versionName,
  versionCode, native-code arm64-v8a only, byte size, SHA-256, signer
  certificate identical to the recorded fingerprint above. A naive
  signing-block parse extracts the signature, not the certificate;
  that mistake was made once and corrected. Parse the certificate.
- DELIVER THE VERIFIED APK THE MOMENT ITS ASSEMBLE JOB FINISHES.
  Never wait for a builder round, integration report, or anything
  else. On 2026-12-24 the finished 0.6.9.9 APK sat undelivered about
  an hour. Never again. Report build failures immediately too.
- Never ship a build missing a user-requested item without saying so
  in the delivery message, by name. On 2026-12-24, 0.6.9.9 shipped
  without the paste long-hold fix and nobody flagged it. Never again.
- APK filename is `YWM-Keyboard-<version>-arm64-v8a.apk`, real `.apk`
  extension, version bumped every delivered build. Release signed
  only, never debug builds, arm64-v8a only.
- Builder rounds: exactly 10 builders when the user orders a round,
  disjoint assignments, check in every 10 minutes, kill or reassign
  the least productive when new work arrives, never exceed 10. One
  integrator pushes so main is not churned by competing commits.
- It is the user's app. Update it directly. Do not stall on
  cloned-repo approval framing. He said this twice on 2026-12-24.
- Never use em dashes in replies, drafts, or release notes.
- Background notifications are fully silent. Deliver in chat.

## User standing rules for this project

- CONTINUATION.md is god. Keep it updated after every build, delivery,
  correction, and device verdict.
- Long-press Paste opens the clipboard at the hold threshold while the
  finger is still down, never on release. Threshold is 250ms. Tap
  still pastes latest. Release after the panel opens does nothing.
  Only the Paste to Clipboard pairing fires on threshold; every other
  bound hold keeps the lift behavior.
- Samsung suggestion animation must be exact and smooth at actual
  120Hz behavior, not only parameter matched. Speed and
  transformations both. Call it implemented, not matched, until his
  device video verdict. Never claim a proven 100 percent copy without
  that video.
- Clipboard shortcut expansion is also offered in the suggestion bar
  while typing the trigger, like Yandex: exact trigger any case, and
  two-letter prefix preview, clip preview pill in the strip, tap
  inserts, space still expands, autocorrect stands down at the exact
  trigger. Saved cards show the shortcut tag chip, and cards without a
  shortcut show a visible Add shortcut affordance. A buried unlabeled
  icon is not acceptable; that was a real defect.
- Suggestions only from the current typing language, both directions.
  English typing must never offer Arabic, Arabic typing must never
  offer English. Language switching itself stays intact.
- Never autocorrect a valid dictionary word. Never autocorrect when
  the exact typed word is itself a suggestion. Real typos still
  correct on space. Named cases: Transformations stays,
  wjat to what, forgog to forgot, nofication to notification,
  shorycuts to shortcuts.
- Word of the day home card and keyboard chip are unwanted. Off in
  his setup by preset plus migration. Re-enabling manually sticks.
- Provide reverse permission grants, not only grant. Every Granted row
  in Permissions gets a revoke or turn-off path. Runtime permissions
  revoke in-app where Android allows; special access deep-links to
  the exact system turn-off screen; Granted state refreshes on return.
- Strip shows grid, suggestions, emoji only. Clipboard, AI reply, and
  Translate strip buttons stay removed, including on existing
  installs, via migration, not preset alone.
- No grey circles around the menu and emoji strip buttons, any theme.
- A preset change is not a fix for existing installs. Stored settings
  win. Behavior changes need a migration or stored-value rewrite,
  proven against stored state.
- Match Yandex screenshots 1:1 without asking which differences
  matter. Compare paired screenshots line by line including the last
  row. Never confuse sides: in slide comparisons the sides swap;
  Yandex is the larger-glyph side with higher rows. Identify each
  side by strip icons and suggestions before measuring.
- A screenshot with no request is something to describe or ask about,
  never a build instruction by itself.
- Verify claims against code, logs, and primary sources. Show the
  evidence. Correct earlier faulty claims plainly by name. Diff builds
  against the previous build. A version bump is not a fix.

## Work already done, with evidence level

Device-proven means the user confirmed it on his phone. Code or CI
proven means tests, code audit, or green assemble only. Do not upgrade
evidence levels without a device report.

- Strip buttons removed. Device-proven 2026-12-24: screenshot of
  0.6.9.10 shows grid plus suggestions plus emoji only. Root cause
  was preset-only change losing to stored `toolbar_strip_shortcuts`;
  fixed by one-time flagged migration in 0.6.9.9.
- Grey circles removed. Device-proven 2026-12-24 on 0.6.9.11
  clipboard screenshot. Root cause was a `yandexPill` chip background
  branch in StripTools.
- Clipboard shortcut chip and expansion. Device-proven 2026-12-24:
  Uyi chip on saved card, expansion works. In-strip pill while typing
  shipped 0.6.9.15, device verdict still owed.
- English strip without Arabic. Observed in user screenshots
  2026-12-24 on 0.6.9.15. Root cause was stored en-ar secondary
  cross-links plus Arabic phonetic scheme reading Latin as
  romanization; migration clears only cross-links. Theme preset
  re-linking regression fixed in 0.6.9.15 with migration flag v2.
  Reverse direction verdict still owed.
- Paste hold at threshold, 250ms. Implemented 0.6.9.10, threshold
  migration 0.6.9.11. Device verdict still owed.
- Space autocorrect for obvious typos. Root cause found 0.6.9.15:
  two stacked vetoes, strip echo of typed word treated as valid word
  by the exact-offer guard, plus learned gate rejecting clean
  neighbouring-key slips. Named tests pass in code. Device verdict
  owed. Caveat: if wjat or forgog were learned as established user
  words during testing, they stand until deleted from learned words.
- Plural and deletion-typo suggestion recall. Shipped 0.6.9.14,
  named cases shorycuts and nofication in tests. Device verdict owed.
- Valid-word protection. Regular plurals and AOSP list exemption,
  exact suggestion never replaced, prediction tolerance untouched.
  Code proven. Device verdict owed.
- Accessibility finger-touch kill. Root cause: explore-by-touch got
  switched on; finger tap only focused, double tap activated, S Pen
  bypassed the finger filter, which is why the pen saved him.
  0.6.9.16 shipped expedited with XML kill-switch
  `canRequestTouchExplorationMode="false"`, runtime gating, stale
  flag stripping. Device verdict owed: enable Screen reading, finger
  touch normal everywhere.
- Word of the day off. Preset plus migration shipped 0.6.9.16.
  Device verdict owed.
- Reverse grants UI. Shipped 0.6.9.17. Device verdict owed.
- Samsung animation parameters. Proven numbers from Honeyboard
  analysis: 300ms total, 150ms medium or low motion or interrupted
  before half, slide total minus 50, delay 50, interpolators fade and
  scale (0.33, 0, 0.3, 1), slide (0.4, 0.2, 0, 1), whole-word
  (0.22, 0.25, 0, 1), indelible greedy forward and reverse matching,
  reverse wins ties, spaces excluded, first 3 slots morph, scale 0.7
  section, 0.9 whole-word, cascade truncation and halving, fallback
  total plus 25 times (n minus 1), no similarity gate, under 20
  chars, pill instant, animator scale respected.
- Samsung 120Hz behavior. Audited top to bottom, shipped 0.6.9.17:
  high-refresh flag is refreshRate at least 120 only, 90Hz never
  gates; gate is a boolean flipped by a Choreographer callback posted
  on each animator update; no cadence measurement, no late-frame
  catch-up; at 120Hz slow typing values advance every 8.33ms vsync
  but invalidation is every other vsync, 60 drawn steps a second, 18
  steps in 300ms; fast typing invalidates every vsync; durations are
  milliseconds only; measure at candidate setup, not per frame; plain
  whole-view invalidate; no setFrameRate anywhere in Samsung APK.
  One named deviation: Samsung onAnimationEnd does not invalidate,
  YWM forces the final landing frame.
- Glyph parity measurements, 2026-12-24, 1044x2048 screenshots:
  letter height YWM 63px, Yandex 72 to 80px; number row top YWM
  y1030, Yandex y992; Q row top YWM y1234, Yandex y1213; strip icons
  YWM y879, Yandex y839. Patch values keyHeight 76 to 79, number row
  66 to 70, fontScale 1.5 to 1.8 were prepared. Device slide
  re-measure still owed. Do not confuse sides.
- CI hygiene: settings links tag fetch patch, honest release notes
  0.6.9.1 to 0.6.9.8, Listen label fix across 48 locales, onboarding
  icon, close-clipboard-after-insert toggle default on, smart dash,
  upstream links cleanup. Shipped across 0.6.9.13 to 0.6.9.17.

## Remaining fixes and bugs, prioritized

### 1. Samsung 120Hz device video verdict
Symptoms: user said YWM still does not have an exact 100 percent copy
of Samsung suggestion animation, and ordered speed and transformations
work plus smoothness double-check. Evidence: parameter and 120Hz
audits above, all code level. Root cause of any remaining mismatch is
unproven until video. Next steps: ask for slow typing, fast typing,
and interrupted morph video, YWM and Samsung on the same words, same
phone. Frame-step the video, compare drawn step count, slide distance,
scale, alpha, cascade order, interruption retarget. Fix only measured
deltas. Known unproven areas: kerning isolated advances (deliberately
not copied, modelled drift 0 to 0.3dp on common words, video can
overturn), middle-ellipsize split, interruption retarget snapshot,
adaptive refresh values on S25 Ultra, final frame deviation.
Device test owed: yes, this is the deciding test.

### 2. Accessibility touch device verdict
Symptoms: enabling Screen reading killed finger touch, pen worked.
Evidence: user screenshots and report 2026-12-25, root cause
explore-by-touch. Fix shipped 0.6.9.16, hardened 0.6.9.17. Next steps:
user installs current build, enables Screen reading, confirms finger
touch normal in keyboard and other apps, confirms Granted flips after
system disable. If touch still breaks, capture accessibility service
list and enabled flags before changing code. Never re-enable
explore-by-touch requests. TalkBack passthrough re-enable only with
device proof.
Device test owed: yes.

### 3. Autocorrect and suggestion named cases on device
Symptoms: wjat and forgog not corrected on space, nofication and
shorycuts not suggested, Transformations wrongly offered correction.
Evidence: user screenshots 2026-12-24. Fixes shipped 0.6.9.14 and
0.6.9.15, tests pass. Next steps: user types each case plus space.
If wjat or forgog stand, check learned words first before touching
the engine. Keep valid-word protection and prediction tolerance
untouched while fixing.
Device test owed: yes.

### 4. Clipboard shortcut pill on device
Symptoms: expansion worked but clip was not offered in suggestion bar
while typing trigger, unlike Yandex. Fix shipped 0.6.9.15. Next
steps: type Uyi and Uy, confirm pill, tap inserts, space expands,
autocorrect does not fight trigger. A trigger never stored must be
set once in the Shortcut field; import keeps triggers.
Device test owed: yes.

### 5. Paste hold and glyph parity on device
Symptoms: hold Paste needed release, threshold was 400ms system
default, glyphs smaller and rows lower than Yandex. Fixes shipped
0.6.9.10 and 0.6.9.11, glyph patch prepared. Next steps: hold Paste,
clipboard opens at 250ms finger still down, tap pastes, release does
nothing. Slide comparison re-measure with sides identified correctly.
Device test owed: yes.

### 6. Prediction eval tolerance, user decision held
Symptoms: prediction evals red, fork-caused. Autocorrect confidence
change 4.0 to 2.0 crosses eval tolerance by 0.006. Options given to
user: widen tolerance to 0.02 (recommended), pin the eval, or revert
confidence. User has not picked. Do not decide for him. Do not change
tolerance meanwhile. Next step is asking, once, with the options.
Device test owed: no, decision owed.

### 7. Reverse grants and word of the day on device
Shipped 0.6.9.17 and 0.6.9.16. Next steps: revoke one runtime grant
in-app, turn off one special-access grant through the deep link,
confirm Granted refreshes; confirm word of the day card and chip gone
and stay gone after theme switch.
Device test owed: yes.

### 8. Known parity gaps not yet closed
From the 2026-12-24 review and screenshots: Yandex paste icon has
lines, YWM plain; Yandex delete outline, YWM solid; Yandex mic beside
English, YWM none; YWM ellipsis above period, Yandex none; Yandex
number-symbol key clipped at left, YWM fits. Plus upstream-link
decisions held for user: docs site, Telegram, support money, contact
email, store links. Close icon and mic gaps only from observed
behavior, no copied assets. Ask before money, email, or store links.
Device test owed: screenshot comparison after any change.

### 9. CI remaining reds
Unit tests, docs, dex limits inherited from upstream. Settings links
and prediction evals fork-side. Next steps: keep assemble green above
all; fix fork-side reds when they do not delay a user-ordered fix;
never let inherited reds block delivery of a verified assemble.
Device test owed: no.

## Pitfalls and false leads, do not repeat

- Preset-only fix for existing installs. Stored settings win. Always
  migration plus stored-state proof.
- Waiting for a builder round to deliver a finished APK.
- Shipping missing a requested item silently.
- Claiming Samsung animation matched or 100 percent from parameters.
  Video decides. Samsung slow typing at 120Hz draws 60 steps a
  second by design; generic 120Hz invalidation would be less exact.
- The 14ms frame catch-up was non-Samsung and was removed. Do not
  re-add catch-up logic.
- Gating animation above 60Hz drew 45 steps a second at 90Hz. The
  Samsung flag is at least 120 only.
- Naive signing-block parse gives signature, not certificate. Parse
  the certificate and compare bytes.
- Confusing YWM and Yandex screenshot sides. Sides swap in slides.
- Treating overall CI red as delivery failure when assemble is green.
- Removing the Google Maven mirror; Central 429s return.
- Full clone of this repo. Sparse and blobless only.
- Buried unlabeled UI for user-facing features. Visible labeled
  affordances, Yandex style.
- Explore-by-touch requests from the accessibility service. Kill
  switch stays false.
- Copying Yandex or Samsung code or assets. Observed behavior and
  measured numbers only.

## Changelog

- 2026-12-25: HANDOFF.md created at user order for seamless cold
  continuation. State recorded through 0.6.9.17 delivery. CONTINUATION.md
  remains governing document.

- 2026-12-25: 0.6.9.18 send-commit fix. Word correction must not
  activate on Send; editor actions commit exactly as typed, space and
  newline correction unchanged. Deferred: Samsung smoothness
  first-frame step-zero, coarse-location revoke row, underscore/digit
  shortcut preview, each needs clean rebase. Glyph values 78/74/1.8
  shipped since 0.6.9.14.

- 2026-12-25: 0.6.9.19 first letter capitalization round.
  VersionCode base 71, manifest 712. Root cause capitalizeAnyField
  never enabled for Yandex setup, stored off won. Migration plus
  preset plus try field Sentences, sentence decision layer, field
  exclusions, unshift override, capital after send, send verbatim
  preserved. Also landed: Samsung smoothness first-frame step-zero,
  revoke-grants coarse-location row, clipboard shortcut
  underscore/digit preview, English/Arabizi cleanup v3.
  Assemble succeeded run 51842341299 job 160275871843 on main 26049af8 after one compile-fix push for autofill hints. APK 179278932 bytes SHA-256 a26d8bb6d5a08151ee1bb02fedee9786b145a30561c5473a7c3b36be3934f61e, signer certificate bytes identical to recorded cert, label YWM Keyboard, package com.muse.ywmkeyboard, versionCode 712, arm64-v8a only. Device verdicts
  owed: Samsung 120Hz slow/fast morph video, coarse-location revoke,
  underscore/digit shortcut pill, and all earlier open verdicts.
