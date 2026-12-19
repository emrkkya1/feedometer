# Home, statistics and grouped rules

## Approved product decisions

Owner requested a simpler UI without motivational quotes, Home instead of Today, useful statistics, and named/icon-based groups containing multiple limits with one schedule. Reviewed five real artwork styles; owner selected **Doodle Icons by Khushmeen Sidhu** (CC0). Lucide remains the functional action/navigation family; real installed app logos remain in app selection and usage rows.

Confirmed behavior:

- Three tabs: Ana Sayfa, İstatistikler, Odak. Rules are managed from Home.
- A per-session Reel count means one visit to the application, not each viewer entry. Internal navigation and temporary System UI do not deliberately reset this count; a confirmed other app/launcher/lock boundary does. Counts are in-memory and restart with the service, like the existing session accounting; this is not tamper-proof strict mode.
- Verified DM-origin Reels are exempt from that limit's Reel count. They cannot bypass a whole-app restriction, another group's restriction, or an unverified next-Reel transition.
- Whole-app blocking disables granular controls and compiles to a whole-app clause only. Feed and navigation remain independent. All-Reels and Reel-count controls are mutually exclusive. DM exception controls are available only with a relevant Reel restriction.
- Existing rules become separate groups. No automatic merge, rule deletion or usage-history reset.

## UI

Home shows today's recorded app time, a proportional distribution bar with app logos, then rule groups sorted currently applicable → scheduled → paused → off. This is measured Feedometer app usage, not retroactive Android device-wide screen time. No saved-time estimates or motivational banners.

Statistics has day/7-day/30-day selection, total recorded time, a period daily average, daily trend where applicable, hourly distribution, recorded Reel/Shorts entries, app visits and app/time/percentage rows. Tap charts for exact sample values; the full labeled series is available to accessibility. Zero/unobserved time is not fabricated. The stored hour buckets and app rows are used; feature time is not added to app time (which would double-count).

Creation uses a name field and icon input at the top; icon tap opens a 15-option popover. Limits are editable app rows beneath a Limits header with a plus button. Adding/editing opens another full-screen dialog, with a further scrollable app-picker screen. Instagram advanced settings open a sheet. Other apps expose whole-app/daily-time controls only. Schedules belong to the group. Saving updates the group and all executable clauses atomically. Draft rows use a primitive SavedState saver; no data is written until the group is saved.

Migrated modes not represented in the new simplified controls (for example legacy Single-Reel, DM-only and YouTube feature limits) retain the previous editor as a compatibility route. Their semantics are not silently converted into the new session-count mode. Existing multiple schedule windows are preserved unless the user explicitly edits the schedule. Such editing currently replaces the windows with the single visible schedule; a multi-window schedule editor is not added here.

## Storage and enforcement

Room v1 → v2 adds `rule_groups`; existing `rules` remain executable clauses and gain group/entry/position/DM-exception metadata. Migration copies original title, schedule, enabled and pause fields into one group per original ID. A single app-limit row can compile to several clauses, joined by a stable entry ID. Group toggle, pause, save and delete are transactions. Deleting a group leaves usage untouched. No destructive migration fallback.

`SESSION_ITEMS` is a Reel-viewer count mode. `Usage` includes session counts and known DM counts. Usage rows gain `dmItems`; new count modes can subtract proven DM entries without inventing historical provenance. Pre-upgrade rows have zero known DM entries, so old daily counts cannot retrospectively be classified as DM or non-DM. Existing rules keep their modes and behavior.

System UI still removes cover windows. A corroborated temporary System UI interruption can retain viewer provenance and app-visit counts while usage is paused; it does not keep covers over notifications. Whole-app and unrelated group restrictions retain precedence. As before, video counting depends on observed viewer entries/pager events, not stable media IDs or zero-frame pre-swipe enforcement.

## Artwork

Fifteen Doodle SVGs were rendered to transparent 256 px local assets. Actual source: `https://github.com/theJian/doodle-icons/tree/main/icons`; original creator and CC0 statement: https://khushmeen.com/icons.html. Notice packaged in `assets/licenses/Doodle.txt` and accessible in Settings. No runtime downloads or new permissions.

## Verification boundary

Debug/release Kotlin, debug assembly, lint and Android-test APK compilation pass; 117 core tests pass. `scripts/check-group-migration.py` applies the actual SQL to a v1 sample database, compares column schemas with Room's exported v2 schema, and checks retained rule/history fields. This is not Android Room runtime validation.

After the owner reconnected the phone, a private pre-upgrade database/DataStore backup was taken and the build installed. Actual v1 → v2 migration preserved all 3 original rules and all 43 old usage buckets. Seventeen explicitly selected Android migration, UI, storage and artwork tests passed; fresh build/lint logs pass after a transient lint-analysis tool crash and test-selector fixes. The owner manually restored accessibility after the app/test restart. Migrated Home/Reels blocking, DM-inbox passthrough and full-cover behavior were verified structurally; no conversations or screenshots captured. See `../VERIFICATION.md` for exact logs and tests. Live physical validation of the new count modes/DM exemptions and the wider font/theme/rotation matrix remains outstanding; core and draft-UI tests alone are not a claim of full end-to-end media counting coverage.
