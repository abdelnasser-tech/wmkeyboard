# YWM Keyboard — continuation summary for another Muse (2026-12-24)

You are continuing this work cold. Read this whole file first, then `~/MEMORY.md` and `~/memory/topics/ywm-keyboard.md`. Do not redo finished work. First action: check CI assemble for main `1495af8` (0.6.9.7) and deliver it per instructions below if green.

## What this is
YWM Keyboard (`com.muse.ywmkeyboard`), user's fork of WM Keyboard (wasi-master/wmkeyboard, MIT, Kotlin/Compose). Repo: github.com/abdelnasser-tech/ywmkeyboard (renamed from wmkeyboard, pinned+starred). Local clone: `~/workspace/wmkeyboard-fork/wmkeyboard`, branch `samsung-parity`, push `samsung-parity:main`.
Goal: 1:1 parity with user's Yandex Keyboard setup + Samsung suggestion animation (default/preferred), Yandex fade kept as option. Daily upstream sync (stable+rc+main, cron `ywm-upstream-sync`, no-news=no-message).

## Hard rules (user-stated, do not violate)
- Name exactly "YWM Keyboard" — NOT YYWM, NOT WM. Grep YYWM before pushes.
- Package `com.muse.ywmkeyboard`, never user's name. User name not given; don't use GitHub handle as name.
- Never deliver debug builds. Release-signed only, arm64-v8a only, file ends `.apk`, named `YWM-Keyboard-<version>-arm64-v8a.apk`, version bumped every delivered build. Deliver APK as attachment in YWM chat (this chat). AH2 work goes to AH2 chat `1ebe3e9a-e930-48a8-8718-c07548700029`.
- Fix/merge yourself once CI assemble green; no PR-review homework. "I ALLOW EVERYTHING" — avoid approval cards: push via git SSH, never connector writes.
- Exactly 10 builders continuously when running rounds; kill least productive if new work arrives, never exceed 10.
- Top priority: maximize cache hit / save money. Minimize tool failures, pre-check, no blind retries (esp. HTTP errors).
- Match Yandex screenshots 1:1 without asking which differences matter. Screenshot ID: Yandex = 4-box grid icon, `#1?` key, grid-left/emoji-right strip, taller letters. In 2026-12-24 03:07 set, first 3 were Yandex.
- No proprietary Yandex/Samsung code/assets in repo; original code from observed behavior/numbers only. Decompiles stay in workspace.
- Never ask for tokens/passwords/private keys in chat. Signing password at `~/workspace/ywm-signing/store-password.txt` (chmod 600, never echo). Keystores there: release.keystore (RSA, corrupted secret transcription), release2.keystore (EC P-256, alias `ywm`, the one in CI secrets). 4 repo secrets by name only in memory.

## Git/CI mechanics
- Every git command: `GIT_SSH_COMMAND='ssh -F /home/hatch/.ssh/config'` (proxy CONNECT via `~/workspace/proxy-connect.py` to ssh.github.com:443, key `~/.ssh/id_ed25519` titled "Muse" on user's GitHub). `core.sshCommand` gets stripped. Commit identity: abdelnasser-tech <abdelnasser-tech@users.noreply.github.com>.
- Fetch origin main before new work. CI: assemble job "Assemble standard intl debug" builds signed release artifact `apk-standard-intl-release` (`assembleIntlRelease -Pwmkb.abi=arm64-v8a`). Docs/Dex/Prediction/Unit failures are pre-existing upstream, non-blocking — check assemble specifically. Assemble can timeout at 45m (happened run 51652123195) — retry with empty commit.
- Download artifact via browser signed in as abdelnasser-tech, unzip under `~/workspace/` (NOT /tmp, 512MB), copy APK to `~/workspace/your_files/YWM-Keyboard-<ver>-arm64-v8a.apk`, attach in chat + import file.
- No local JDK; code not compiled locally. Grep-verify symbols; CI assemble is the check.

## Version state
- Delivered: 0.6.9.1, .2, .3, .4 (Samsung parity/editor/autocorrect/#1?/1.5x/no symbol row/no wiki), .5 (strip pill, bare numbers, T select icon), .6 (chips killed) — all 2026-12-24, signed arm64-v8a in `~/workspace/your_files/`.
- In flight: **0.6.9.7** (versionCode 59) main `1495af89aaa94610e21417c944ed31960be85fe0` (empty retry commit; content `a94f727`). Contents: Yandex exact colors/heights (+43dp: keyHeight 76, number 66, strip 48, editor 44), top-row hints off (`top_row_hints`), Samsung morph tie-break reverse/spaces excluded/fallback clock uncapped/animator-duration-scale respected. CI retry running — monitor, download artifact, deliver 0.6.9.7 + import when assemble succeeds. If compile fails, read log via browser, fix, re-push, same version (not delivered yet).

## Import file
`~/workspace/your_files/YWM-full.wmsettings.json` — standalone JSON `{format:"wmkeyboard-settings",version,appVersion,appVersionName,settings:{key:{type,value}}}`, currently 62 settings. Restore: About › Import › A backup › Import a file (NOT "Import downloaded files" = offline packs). Preset-only changes need re-import or theme re-apply on existing installs; say so on delivery.

## Yandex parity facts (proven)
- User Yandex 134.3 (vc31340300), SM-S938U Android 17. Height multiplier portrait **1.5**. Window 618.9dp vs YWM 570.9dp (49.4dp gap, +43dp applied in .7, residual ~6dp; next knob keyHeight 77-78).
- Theme decoded: night bg `FF000000`, text `FFFFFFFF`, accent `FFFF0000` pure red; day bg `FFEEEDF4`, text `FF1A1B20`. Editor panel 44dp, suggest panel 48dp, action/functional radius 6dp.
- Settings: editor panel ON, additional symbols ON, globe OFF, long-press 250ms, numbers row ON, separated comma ON, autocorrect ON (neurocorrect local on/manually off), expandable+multi-language suggestions ON, contacts/emoji suggestions OFF, clipboard ON + close-after-insert ON (no YWM equivalent yet), backspace word-delete OFF, personalized dicts OFF.
- Editor panel order (decompile-proven): to-start, select-all, up, left, select, right, down, copy, paste, to-end. Select-all arms selection mode; select toggle off collapses; copy only with selection; paste button pastes latest (hold opens clipboard). Start/end = Ctrl+Home/End RTL-aware.
- Strip pill: clipboard/Alice/translator/grid left, emoji right circle. Alice glyph is AI-reply bubble (can't copy droplet). Bare number row, no top-row hints, middle/bottom symbol hints stay.
- Intrusive chips OFF: wiki/lookup, vocab synonym nudge, word-of-day, weather/intent/gif/repeat, symbol row. Kept: calc/currency/unit/date/number/colour/search triggers.
- Autocorrect eager: confidence 1.5 preset (2 default), space-takes-top on, two-letter on, script guard EN/AR.
- Clipboard shortcuts: saved clips with shortcut tags, trigger+space expands (Yandex tap-card is remaining UX diff). Fresh-clip editor lacks shortcut field.
- Samsung Pass: cannot embed (signature-gated plugin); closest = toolbar launcher surfacing autofill chips / set-autofill-service prompt / hide-reshow / launch app. User reported "just opens the app" on .3; chip chain added .3, verify.
- Handoffs: `~/workspace/yandex-handoff/` (settings), `yandex-handoff2/` (theme/sizing), `yandex-handoff3/` (decode), `samsung-handoff/` (strip animation), `yandex-keyboard-decompile/`, `samsung-keyboard-decompile/` (5.9.45.6), `samsung-keyboard-5950/` (5.9.50.57 + REPORT.md). AH2 (user's on-device agent) collects these; prompt it via user when info missing.

## Samsung animation facts (proven, 5.9.50.57)
300ms total (150 medium/low or interrupted-before-half), slide total-50 delay 50, interpolators fade+scale (0.33,0,0.3,1), slide (0.4,0.2,0,1), whole-word (0.22,0.25,0,1). Indelible greedy fwd/rev, reverse wins ties, spaces excluded, first 3 slots morph (scrollable incl.), scale 0.7 section / 0.9 whole-word, cascade truncation/halving, fallback total+25*(n-1), no similarity gate, <20 chars, pill instant, no drift. User animator scale 0.5 → effective 150ms; .7 respects system scale. Remaining diffs: text-size lerp, per-char measureText kerning, ellipsize-before-morph, every-other-frame invalidate, speed setting can go below 300.

## Known gaps / backlog
- "Listen" subtype label in input-method picker (promised fix, not done); check `subtype_app_label_short` "WMK · %s". Onboarding generic blue icon.
- Close-clipboard-after-paste, smart dash: no YWM equivalents.
- Bottom-row mic beside spacebar not replicated (Yandex phone has no mic key; voice = panel/strip).
- About/Site links still upstream in places; fastlane/README/docs; localized body strings; docs CI; dex budget; baseline profile; perf hotspots (search index main-thread, unmemoized icons, lazy keys).
- Upstream-sync cron body stale (predates rename/version/arm64/signed/never-debug) — update.
- Picker tile previews, speed-slider sync, reduce-motion default.
- Animation verdict pending user's video on .7.

## Memory
`~/MEMORY.md` + `~/memory/topics/ywm-keyboard.md` (open before fork work). Update as builds land; never record secrets/codes.

## Live status at cutoff risk (2026-12-24 14:30 CST)
- Currently working on: delivering **0.6.9.7**. CI assemble for `1495af8` timed out previously at 45m (run 51652123195, no compile error); empty-commit retry pushed, then this CONTINUATION.md commit `a8c4345` superseded it — monitor latest main assemble. When green: download `apk-standard-intl-release`, deliver `YWM-Keyboard-0.6.9.7-arm64-v8a.apk` + `YWM-full.wmsettings.json` (62 settings) in YWM chat, note re-import needed for top-row hints/editor height.
- Waiting on user: Samsung morph animation verdict (video) on 0.6.9.7; height check vs Yandex overlay (residual ~6dp).
- Next after .7: "Listen" subtype label fix, onboarding icon, close-clipboard-after-paste, smart dash, About/Site links, upstream-sync cron body update, baseline profile/perf.
- AH2 chat parallel: 4.1-95 merged, 96 PR CI, round 14 running (auto-scroll, copy timestamps, shell pre-check). AH2 continuation summary also requested for GitHub.

## Update log
- 2026-12-24 14:51 CST: 0.6.9.7 delivered in YWM chat (run 51661995625, main 6cb6699) + import 62 settings. User rule: update this summary after each update/build. Waiting user verdict: Samsung morph feel, height overlay vs Yandex.
- 2026-12-24 14:53 CST: user removed strip Clipboard/Alice/Translator buttons (keep grid + emoji); preset + import updated (import now 63 settings, `toolbar_strip_shortcuts=EMOJI`). Editor Paste: tap pastes latest, long-press opens clipboard panel — already the default pairing (`DefaultToolHoldActions` PASTE->CLIPBOARD, runs on lift via `runToolFromHold`), now also pinned in preset (`setToolHoldAction`) and import (`toolbar_hold_actions=PASTE=CLIPBOARD`) so a stored override can't break it. Not yet built/delivered; next build bumps to 0.6.9.8, re-import needed for existing install.
- 2026-12-24 (after .8 pushed, not yet delivered): select-mode toggle-off bug fixed — deactivating the middle select button collapsed the selection to its end, sending the cursor to the end of the word; now collapses to the anchor the selection grew from (start when no anchor kept, e.g. Select all), matching Yandex keeping the cursor where it was (`selectionCollapseCaret` in `SelectionMode.kt`, used by `collapseSelection()`; unit test added). Red active state on the button is fine per user, unchanged. Yandex theme `fontScale` 1.5 -> 1.72 both halves: overlay screenshots measured YWM glyph height ~61px vs Yandex ~70-74px (~15% small) while row heights already matched. Not compiled (no local JDK), not committed yet at log time; rides the next build after 0.6.9.8 (bump version on delivery), no re-import needed (theme override + code).
