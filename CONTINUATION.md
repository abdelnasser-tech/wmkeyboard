# YWM Keyboard: continuation, the whole truth

Last updated: 2026-12-25, shipping 0.6.9.19. Update this file after EVERY
build, delivery, user correction, and device verdict. If this file and
reality disagree, reality wins and this file gets fixed in the same commit.
Never record passwords, tokens, private keys, or keystore contents here or
anywhere in this repo. This repo is public.

## What this is

YWM Keyboard, package `com.muse.ywmkeyboard`, the user's fork of WM
Keyboard (wasi-master/wmkeyboard, MIT, Kotlin/Compose). Repo:
github.com/abdelnasser-tech/ywmkeyboard, public fork, renamed from
wmkeyboard on 2026-12-24. It exists and is public even when it does not
show in the GitHub dashboard "Top repositories" sidebar: that list is
ranked by the user's own web activity, capped, and lags; a new fork
pushed mostly by Muse does not rank yet. Pinning and starring do not
control that sidebar.

Goal: 1:1 parity with the user's Yandex Keyboard setup, plus the Samsung
Keyboard suggestion animation as the default and preferred animation,
with the Yandex fade kept as an option. Daily upstream sync. No
proprietary Yandex or Samsung code or assets in the repo: original code
from observed behavior and measured numbers only. Decompiles stay out of
the repo.

## Hard rules, user stated, do not violate

- Name exactly "YWM Keyboard". Not YYWM, not WM. Grep YYWM before pushes.
- Package `com.muse.ywmkeyboard`, never the user's name in the package.
- Never deliver debug builds. Release signed only, arm64-v8a only, file
  ends `.apk`, named `YWM-Keyboard-<version>-arm64-v8a.apk`, version
  bumped every delivered build.
- DELIVER THE APK THE MOMENT ITS ASSEMBLE JOB FINISHES AND THE FILE IS
  VERIFIED. Never wait for a builder round, an integration report, or
  anything else. On 2026-12-24 the finished 0.6.9.9 APK sat undelivered
  for about an hour. That must never happen again.
- Never ship a build missing a user-requested item without saying so in
  the delivery message, by name. On 2026-12-24, 0.6.9.9 shipped without
  the paste long-hold fix and nobody flagged it. That must never happen
  again either.
- A preset change is not a fix for existing installs. Stored settings
  win over presets. Any behavior change that must reach the user's phone
  needs a migration or a stored-value rewrite, proven against the stored
  state, not just a preset edit. 0.6.9.8 changed only the Yandex preset
  and the strip buttons stayed. 0.6.9.9 fixed it with a one-time flagged
  migration. Learn the lesson permanently.
- Exactly 10 builders when running rounds, disjoint assignments, kill or
  reassign the least productive when new work arrives, never exceed 10.
  Builders prepare patches; one integrator pushes, so main does not get
  churned by competing commits. The APK delivery builder's result is
  surfaced first, immediately, not at round end.
- Fix and merge yourself once CI assemble is green. No PR review
  homework for the user.
- Match Yandex screenshots 1:1 without asking which differences matter.
  Compare paired screenshots line by line, including the last row, and
  never confuse which side is Yandex and which is YWM. In slide
  comparisons the sides swap between images; identify each side by its
  strip icons and suggestions before measuring.
- A screenshot with no request is something to describe or ask about,
  never a build instruction by itself.
- Never use em dashes in replies, drafts, or release notes.
- Background notifications are fully silent. Deliver build results in
  chat when the user is awake and present, immediately when ready.

## Current state, verified 2026-12-24

- Main before 0.6.9.10: `5c2f55a3675f`, 0.6.9.9, versionCode 61
  (manifest 612 with the arm64 digit). 68 commits ahead of upstream,
  0 behind, at the 0.6.9.8 review. About 1 GB, 15,300 files, almost all
  upstream native libraries, dictionaries, and media. Clone sparse and
  blobless, never full.
- Signer certificate SHA-256, verified identical bytes in the 0.6.9.8
  and 0.6.9.9 APKs:
  `3cafd552f5740735a78d41a0494553f8f9f4b43d3485578530469612f14666f5`.
  Builds install over each other, no uninstall. A different signer is
  not an update, ever. Verify label, package, versionCode, versionName,
  native-code arm64-v8a, size, and SHA-256 from the APK itself before
  every delivery. Note: a naive APK signing block parse extracts the
  signature, not the certificate; that mistake was made and corrected
  on 2026-12-24.
- 0.6.9.8 APK SHA-256:
  `ad015959a91c868e21294b878b6a6887d9f147ccb11193e1379e3702a43c0d89`.
- 0.6.9.9 APK SHA-256:
  `798a5ec3c4f18082e0c1b770ee5db9ad2df38a20d6d96d6c3519513690996247`.
  Assemble run 51677781384 succeeded 2026-12-24 16:47 CST. Delivered
  late, see hard rules. Device test owed: strip buttons gone on first
  keyboard open, no re-import.
- 0.6.9.10: paste long-hold fix, see below. Device test owed.

## CI truth

- CI has never been fully green, and that is partly inherited. Upstream
  CI is also red on unit tests, docs build, and dex method limits.
  Do not chase those as fork regressions without checking upstream first.
- Fork-side failures at review: Prediction and gesture evals, and
  Settings links. Both pass upstream and fail here. Settings links
  breaking after rename and rebrand is expected until fixed. Prediction
  evals matter because suggestion behavior is the point of this fork.
- The job that matters for delivery is "Assemble standard intl debug",
  which despite the name builds the signed release artifact
  `apk-standard-intl-release` via `assembleIntlRelease
  -Pwmkb.abi=arm64-v8a`. Judge delivery by that job, not the run's
  overall red.
- No GitHub Releases exist yet. CI artifacts expire in 7 days. A build
  nobody downloads is a build that disappears.
- Assemble can time out around 45 minutes. A timeout with no compile
  error gets one retry; a compile error gets fixed, not retried blind.
- No local JDK on the Muse machine. Code is not compiled locally.
  Grep-verify every symbol used; CI assemble is the compile check.

## The strip buttons saga, closed

User removed the strip Clipboard, AI reply, and Translate buttons on
2026-12-24, keeping grid plus emoji. 0.6.9.8 changed only the Yandex
theme preset (`setStripShortcuts(listOf(EMOJI))` in ThemeScreens), so
the user's stored list `CLIPBOARD,AI_REPLY,TRANSLATE,EMOJI` kept
drawing. Rendering faithfully follows the stored list
(`stripShortcutTools` in KeyboardScreen). 0.6.9.9 added
`migrateYwmStripButtons()` in SettingsRepository: one-time, behind the
`ywm_strip_buttons_removed` flag, run on keyboard start and app start,
removes the trio from the stored strip list and end-tools list. Putting
a button back in Settings afterwards sticks. Unit tests in
StripShortcutDefaultsTest. Importing an old settings JSON after the
migration can bring the buttons back; that is the import's doing.

## Paste and clipboard, exact required behavior

This was fully specified from the start: hold Paste opens clipboard.
"Runs on lift" was a wrong implementation being treated as done. The
user corrected it on 2026-12-24: "Long press paste shouldn't need me to
let go to open clipboard."

Required, no exceptions:

- Tap Paste: pastes the latest clip.
- Long-press Paste: clipboard opens the moment the hold registers,
  finger still down. No release required, no extra grace delay.
- Release after the clipboard opens: nothing. No paste, no second fire.
- Travel after the hold fired: does not pick the tool up for reorder.
  Paste hold-drag reorder is sacrificed for this; that is intended.
- Slide off or cancel before the threshold: nothing fires.
- Only the Paste to Clipboard pairing fires on threshold. Every other
  bound hold keeps the lift, unless the user says otherwise.

Implementation in 0.6.9.10: `DraggableTool` gained
`holdFiresOnThreshold`; `PinnedToolCell` sets it only when the tool is
PASTE and its bound hold is `Run(CLIPBOARD)`. The hold timer fires
`drag.onHoldAction(CLIPBOARD)` at threshold, sets `holdFired`, the
finally branch then only cancels, and drag pick-up is guarded by
`!holdFired`. Default pairing lives in `DefaultToolHoldActions`
(PASTE to CLIPBOARD) and the Yandex preset also pins it via
`setToolHoldAction`, so a stored override cannot break it.

Device test, exact: press and hold Paste, clipboard opens before
lifting the finger. Tap Paste, latest clip pastes. Hold, clipboard
opens, release, nothing pastes. Hold then slide, no reorder ghost.

Still owed in clipboard: close-clipboard-after-insert (Yandex setting
ON, no YWM equivalent yet), clipboard shortcuts saved clips with
shortcut tags where trigger plus space expands (Yandex tap-card is the
remaining UX difference), fresh-clip editor lacks a shortcut field.

## Yandex parity facts, proven

- User Yandex 134.3, Galaxy S25 Ultra SM-S938U. Height multiplier
  portrait 1.5. Theme decoded: night background pure black, text white,
  accent pure red; day background `FFEEEDF4`, text `FF1A1B20`. Editor
  panel 44dp, suggest panel 48dp, action and functional radius 6dp.
- Settings: editor panel ON, additional symbols ON, globe OFF,
  long-press 250ms, numbers row ON, separated comma ON, autocorrect ON,
  expandable and multi-language suggestions ON, contacts and emoji
  suggestions OFF, clipboard ON, close-after-insert ON, backspace
  word-delete OFF, personalized dictionaries OFF.
- Editor panel order, decompile-proven: to-start, select-all, up, left,
  select, right, down, copy, paste, to-end. Select-all arms selection
  mode; select toggle off collapses; copy only with selection; paste
  tap pastes latest, hold opens clipboard at threshold. Start and end
  are Ctrl+Home and Ctrl+End, RTL-aware.
- Strip after the user's removal: grid pill at the start, words in the
  middle, emoji in its own circle at the end. No Clipboard, Alice, or
  Translator buttons. Bare number row, no top-row hints, middle and
  bottom symbol hints stay.
- Intrusive chips OFF: wiki and lookup, vocab synonym nudge,
  word-of-day, weather, intent, gif, repeat, symbol row. Kept: calc,
  currency, unit, date, number, colour, search triggers.
- Autocorrect eager: confidence 1.5 preset, space-takes-top on,
  two-letter on, script guard EN and AR.
- Samsung Pass cannot embed, it is signature-gated. Closest is a
  toolbar launcher surfacing autofill chips, set-autofill-service
  prompt, hide and reshow, launch app. User reported it "just opens
  the app" on 0.6.9.3; chip chain added after, verify on device.
- Bottom-row mic beside spacebar: Yandex has it, YWM does not yet.
  Known gap.
- Glyph and height gap, measured 2026-12-24 on the user's 1044x2048
  screenshots, sides identified by strip icons: letter height YWM
  63px, Yandex 72 to 80px. Number row top YWM y1030, Yandex y992.
  Q row top YWM y1234, Yandex y1213. Strip icons YWM y879, Yandex
  y839. YWM is still shorter with smaller glyphs even though layout
  matches. Earlier estimate of a 6dp residual understated it. Fix by
  raising key height and letter size in the Yandex preset toward these
  numbers without breaking strip and editor heights, then re-measure
  with the same slide method. Do not claim parity from eyeballing.

## Samsung suggestion animation, the nuance

The user said on 2026-12-24: "I still don't think you have the nuance
of Samsung keyboard suggestion animation down." He is right to push.
What is proven from Samsung Keyboard 5.9.50.57 observation, and what
is still missing, are different lists. Do not blur them.

Proven numbers: 300ms total, 150ms when medium or low motion or
interrupted before half. Slide total minus 50, delay 50. Interpolators:
fade and scale (0.33, 0, 0.3, 1), slide (0.4, 0.2, 0, 1), whole-word
(0.22, 0.25, 0, 1). Indelible greedy forward and reverse matching,
reverse wins ties, spaces excluded. First 3 slots morph, scrollable
included. Scale 0.7 section, 0.9 whole-word. Cascade truncation and
halving. Fallback total plus 25 times (n minus 1). No similarity gate.
Under 20 chars. Pill instant, no drift. User animator scale 0.5 gives
an effective 150ms; the implementation respects system animator scale.

Known nuance gaps, not yet proven or not yet matched:

- Text-size lerp during the morph: glyphs do not just fade and slide,
  their size interpolates, and the current implementation's curve has
  not been measured frame by frame against Samsung.
- Per-character measureText kerning: Samsung measures and places
  characters with real text metrics, so letter spacing during the morph
  follows kerning, not uniform cells. Approximating with fixed advances
  reads wrong at the seam.
- Ellipsize before morph: long words are truncated first, then morphed,
  so the morph operates on the displayed string, not the full word.
- Every-other-frame invalidation: Samsung does not redraw every frame;
  matching its cadence matters for how the motion feels, not just where
  things land.
- Speed setting can go below 300ms total; the floor and its interaction
  with the 150ms interrupted case need device proof.
- Interruption behavior: a new suggestion set arriving mid-morph, typing
  through the animation, and backspace during morph have not been
  frame-compared. Samsung retargets; a restart-from-scratch reads as a
  stutter.
- The user's own verdict is still owed: video of the morph on his
  phone, compared against Samsung on the same words. Until that lands,
  call the animation implemented, not matched.

Method for closing this: capture Samsung and YWM at high frame rate on
the same typed words, extract per-frame character positions, sizes, and
opacities, diff the curves, adjust one parameter at a time. Numbers
from observation only, no Samsung code or assets.

## Backlog, honest list

- Paste long-hold: fixed in 0.6.9.10, device test owed.
- Glyph size and keyboard height parity: measured above, fix owed.
- Samsung animation nuance: gaps above, frame comparison owed.
- "Listen" subtype label in the input-method picker: promised, not
  done. Check `subtype_app_label_short`.
- Onboarding generic blue icon instead of the YWM icon.
- Close-clipboard-after-insert and smart dash: no YWM equivalents.
- Bottom-row mic beside spacebar.
- About and Site links still upstream in places; fastlane, README,
  docs. Release notes for 0.6.9.1 to 0.6.9.8 were identical copied
  upstream notes; real notes owed. 0.6.9.9 and 0.6.9.10 notes are real.
- Settings links and Prediction evals CI failures: fork-side, fix owed.
- Four stale branches with nothing unique: samsung-suggestion-motion,
  yandex-suggestion-animation, ywm-package-id, ywm-package-id-2. Safe
  to delete.
- Baseline profile and performance hotspots: search index on main
  thread, unmemoized icons, lazy keys.
- Picker tile previews, speed-slider sync, reduce-motion default.
- Upstream-sync automation body predates rename, version, arm64,
  signed, never-debug rules. Update it.
- This file used to contain internal paths, chat IDs, and signing
  setup detail in a public repo. Keep it useful and public-safe: no
  secrets, no passwords, no private paths that matter.

## Import file

`YWM-full.wmsettings.json`, standalone JSON with format
`wmkeyboard-settings`, settings as typed entries. Restore through
About, Import, A backup, Import a file. Not "Import downloaded files",
that is offline packs. Preset-only changes need re-import or theme
re-apply on existing installs, which is exactly why behavior changes
need migrations instead. Say so on every delivery where it applies.

## How to work on this repo cold

1. Read this file fully. Then check live main, latest CI runs, and the
   assemble job specifically. Never carry a branch, run id, or version
   forward from an older summary without rechecking.
2. Sparse, blobless clone. The repo is about 1 GB; a full clone is
   waste and can hang.
3. Grep-verify every symbol. No local JDK; CI assemble is the compile
   check. A clean grep is not a compile.
4. Diff every build against the previous delivered build. Name the
   functional change in one line. If the diff is empty or cosmetic, do
   not ship it as a fix with a new version number.
5. Version bump, real release notes, push, watch assemble, download
   artifact, verify the APK itself, deliver immediately with install
   instructions and the exact device test. Update this file in the
   same round. If assemble fails before compilation on a Maven Central
   429, that is infra, not code: the Google mirror of Maven Central is
   first in both settings files since 2026-12-24, Central is fallback.
   Report the failure immediately, never sit on it.
6. Label claims verified, inferred, or unproven, and keep the label
   until evidence earns a stronger one. Peer or builder reports are
   reports, not verified results.
7. When the user corrects you, fix the code, fix this file, and say
   plainly what was wrong. No hair-splitting about partly versus fully
   specified. If he specified the behavior, it was specified.

## Update log

- 2026-12-24: fork created, renamed to ywmkeyboard, 0.6.9.1 to 0.6.9.7
  delivered through the day. Samsung morph, Yandex preset, editor
  panel, autocorrect, strip pill, chips killed.
- 2026-12-24 14:53 CST: user removed strip Clipboard, Alice, Translator
  buttons. Preset and import updated. Shipped as 0.6.9.8, which did not
  remove them on his phone because the stored list won.
- 2026-12-24 evening: repo reviewed. Public, 68 ahead, 0 behind, CI
  red with inherited and fork-side failures separated, no releases,
  identical copied release notes, stale branches, this file leaking
  internal detail. 0.6.9.8 APK delivered from CI artifact.
- 2026-12-24: 0.6.9.9 strip migration pushed `5c2f55a3675f`, assemble
  green 16:47 CST, APK delivered about an hour late. Delivery rule
  added above.
- 2026-12-24: user ordered 10 builders. Assignments: APK delivery,
  Settings links, Prediction evals, repo hygiene, release notes,
  Listen label, onboarding icon, clipboard close plus paste long-hold,
  smart dash, upstream links. Paste builder held on an execution-risk
  check; 0.6.9.9 shipped without the paste fix and without flagging it.
- 2026-12-24: glyph and height gap measured from slide screenshots,
  numbers above. Samsung animation nuance challenged by the user,
  gaps listed above.
- 2026-12-24: 0.6.9.10 paste long-hold fires on threshold. This file
  rewritten as the single source of truth at the user's order: "Make
  the continuation md god."
- 2026-12-24: 0.6.9.10 assemble failed twice on Maven Central 429
  before compilation. Google mirror of Maven Central now first in both
  settings files, Central fallback. Assemble green, APK delivered.
- 2026-12-24: 0.6.9.11, toolbar hold threshold 250ms via one-time
  migration (was system 400ms), grey pill circles behind grid and
  emoji strip buttons removed. User screenshot confirmed strip buttons
  gone.
- 2026-12-24: user: YWM still does not have an exact 100% copy of
  Samsung suggestion bar animation. 10-builder integration round for
  0.6.9.12. Samsung exactness audited against Honeyboard 5.9.50.57
  bytecode and resources, numbers only. Headline: morph was gated off
  when a word autosized down or ellipsized, so size lerp never ran.
  Fixed: indelible size and baseline lerp, autosize 17dp to 12dp floor
  with morph on, ellipsize before morph on displayed form, full-length
  under-20 gate, every-other-frame gate at long typing interval with
  exact classifier (average gap 250ms and over, last 3 updates,
  forgotten after 1000ms), draw order hide, indelible, show, integer
  hide halving, speed floor 150. Verified: durations 300/150, slide
  total minus 50 delay 50, interpolators, matching, cascade, fallback,
  interruption snapshot. Remaining deviations: isolated per-char
  advance spacing unchanged deliberately, exact ellipsize split, slot
  count 3 vs 4 config, autosize step granularity and dp vs sp,
  scrollable strip fit. Device video verdict owed, do not claim 100%.
- 2026-12-24: 0.6.9.12 also integrates glyph parity (keyHeight 79,
  number row 70, fontScale 1.8, theme spec read from code so no
  migration), settings links tag fetch, honest .1 to .8 release notes,
  YWM subtype label in 48 locales (values-th included, no subtype ID
  change), onboarding YWM icon red accent, close-clipboard-after-insert
  default ON (new key, absent reads ON, no re-import), smart dash
  default ON, upstream links clear-cut groups. Held: prediction eval
  tolerance user pick, docs site, Telegram, money, email, stores.
- 2026-12-24: 0.6.9.12 follow-up round. User: English must not
  recommend Arabic and vice versa (screenshot ff offering Arabic).
  Root cause stored secondaryLanguages en-ar cross links plus Arabic
  phonetic scheme reading Latin as romanization. One-time migration
  clears only en-ar cross links, other secondaries untouched.
  Autocorrect valid-word protection: regular plurals and AOSP list as
  exemption only, exact suggestion never replaced on space,
  Transformations stays, typos still correct, tolerance untouched.
  Clipboard shortcut: storage and expansion already existed, card tag
  chip and editor Shortcut field added, import and sync keep triggers;
  a trigger YWM never stored must be set once in the new field.
  Samsung speed, transformations, cadence builders: device-class
  pacing, cascade extension, container timeline, clip double-scale
  fix, size/baseline lerp every char, width-balanced ellipsize,
  dp-exact autosize, integer alpha, high-refresh frame gate, surviving
  slot finishes own morph, interval formula is Samsung arithmetic
  sum of gaps divided by count minus 1 (verified bytecode, do not
  "fix" it to average gap). Yandex 134.3 archive supplied as parity
  reference, behavior and numbers only.
- 2026-12-24: 0.6.9.13 select-off cursor stays at anchor, merged with main through 0.6.9.12 (fontScale 1.8 kept).
- 2026-12-24: 0.6.9.14. Clipboard shortcut visible: saved card with no
  shortcut shows Add shortcut chip, detail sheet labeled Shortcut row,
  editor field. Plural suggestions generated (shorycuts to shortcuts),
  plural autocorrect protection widened (cookies, boxes, wolves, exact
  offered never replaced), typo recall for missing letters
  (nofication to notification), en/ar region-variant links cleared.
  Samsung: animator scale read live, size/baseline lerp indelible-only
  (section chars keep own size, Samsung exact, looks mismatched by
  design), section anchor drift fix, phantom deep-slot runs killed,
  clock keys on shown slots, refresh rate read per frame. Glyph
  redistributed keyHeight 78 number row 74 fontScale 1.8. Device tests
  owed: uyi one-tap set, shorycuts, nofication, Transformations,
  Samsung video, glyph slide re-measure. Not proven 100% Samsung copy.
- 2026-12-25: 0.6.9.15. Space autocorrect root cause: strip echoes
  typed word (withTyped) and exact-offer veto treated echo as valid
  word, so wjat/forgog never marked or committed; veto now gated on
  isValidAsTyped in engine and every IME site. Learned gate clear-slip
  bypass, recalled fix applies (nofication, shorycuts). Valid words,
  rare/proper, triggers protected; shadow fallthrough and ask-first
  trigger holes closed. Clipboard shortcut pill in suggestion bar
  while typing trigger or two-letter prefix, any case, tap inserts,
  space expands. Shortcut visibility hardening (invalid draft no
  longer clears trigger, unpin/sensitive drops trigger, reload
  invalidates index). Yandex preset no longer re-links en/ar,
  migration flag v2. Samsung: per-slot interruption timing, stale
  plan guard, 14ms frame gate catch-up, draw allocations cached.
  Glyph values pinned 78/74/1.8. Device tests owed: wjat, forgog,
  Transformations, Uyi pill, ff no Arabic, Samsung video slow/fast/
  interrupted, glyph slide. Not proven 100% Samsung copy. Prediction
  eval tolerance decision still user-held, unchanged.

- 0.6.9.16 URGENT: user finger touch dead after enabling screen reading
  accessibility service, S Pen worked = explore-by-touch switched on.
  Root: runtime flag gating could vouch via own package / declared flag
  without real reader. Fix: canRequestTouchExplorationMode=false in
  passthrough+combined XML kill-switch, runtime requires
  isTouchExplorationEnabled plus other-package flag, poll strip flag,
  disconnect strips flag. TalkBack passthrough deferred, re-enable only
  with device proof. Permissions Granted refresh ON_START+ON_RESUME.
  Word of day off Yandex migration. Deferred: revoke grants UI,
  Samsung follow-ups. Device test: enable service, finger touch normal.

- 2026-12-25: 0.6.9.17 Samsung 120Hz exact, audited Honeyboard
  5.9.50.57 top to bottom. Verified: high-refresh flag is
  refreshRate >= 120 only, 90Hz never gates; gate boolean flipped by
  Choreographer callback per animator update, no cadence measurement,
  no 14ms catch-up (removed, was non-Samsung); slow typing at 120
  draws every other vsync 60 steps/s, fast typing every vsync,
  values advance every 8.33ms; durations ms only 300/150, slide
  total-50 delay 50, interpolators sampled per callback; plain
  invalidate whole candidate view, measure at setup not per frame.
  Step-zero stamp, plain slots unsubscribed, allocations cached,
  container pivot slot-left, indelibles both passes, animator scale
  truncation. Revoke grants UI, accessibility idle narrowing with
  touch kill-switch preserved, autocorrect marking fixes, Yandex
  Light grey circles. Unproven: device frame capture, adaptive
  refresh values, final-frame hold (YWM forces landing, deviation).
  Device test: 120 slow/fast morph video, finger touch service on,
  revoke a grant, wjat/forgog, Uyi pill.


## 0.6.9.18, 2026-12-25

User rule: word correction must not activate once he presses send.
Root cause: onEnter committed composing with correction.onEnter before
firing the editor action. Fix: resolve the action first; Send, Search,
Go, Done and other editor actions commit verbatim, no autocorrect,
apostrophe repair, list capitals, or snippet expansion on that press.
Space correction and newline-field Enter correction unchanged.
Clipboard trigger expansion on space unchanged. Device verdict owed:
type a typo, press Send, sent text exactly as typed; wjat plus space
still corrects; newline Enter still corrects.
Deferred by name from the .18 round: Samsung smoothness first-frame
step-zero patch, revoke-grants coarse-location row patch, clipboard
shortcut underscore/digit preview patch, each conflicted with another
builder patch and needs a clean rebase. Glyph parity already applied
78/74/1.8 since 0.6.9.14, device slide re-measure owed.

## 0.6.9.19, 2026-12-25

First letter capitalization round, user order 2026-12-25 from the
empty try field screenshot. Root cause: capitalizeAnyField was never
turned on for the Yandex setup, preset set capitalize only, stored
off won, and the try field asks for no capitals. Fix: one-time
migration ywm_first_letter_capital writes capitalize and
capitalizeAnyField true on Yandex installs, preset sets both, try
field asks Sentences, settings landing re-judges open field shift.
Sentence decision layer arms after . ? ! newline and opening quote
or bracket, withholds for abbreviations, decimals, ellipses,
initials and mid-sentence quoted marks. Field exclusions: email,
URI, password, NO_SUGGESTIONS code, username, search and FORCE_ASCII
stay lower, Arabic caseless. Manual unshift override respected, no
mid-word re-arm, backspace to sentence start re-arms. After send,
next message capital arms in the send press and on app-emptied box,
send verbatim rule preserved. Also landed: Samsung smoothness
first-frame step-zero, revoke-grants coarse-location row, clipboard
shortcut underscore/digit preview and space expansion, English and
Arabizi stored cross-link cleanup v3. VersionCode base 71, manifest 712 with the
arm64 digit. Assemble succeeded run 51842341299 job 160275871843 on main 26049af8 after one compile-fix push for autofill hints. APK 179278932 bytes SHA-256 a26d8bb6d5a08151ee1bb02fedee9786b145a30561c5473a7c3b36be3934f61e, signer certificate bytes identical to recorded cert, label YWM Keyboard, package com.muse.ywmkeyboard, versionCode 712, arm64-v8a only.
Device verdicts owed: first letter capital in try field and chat
box, sentence boundaries, email field lower, Arabic unchanged,
unshift override, capital after send, Samsung slow and fast morph
video at 120Hz, coarse-location revoke row, shortcut trigger with
underscore or digit preview pill, plus every still-open verdict
from 0.6.9.18 and earlier.
Not proven a 100 percent Samsung copy until the device video lands.
