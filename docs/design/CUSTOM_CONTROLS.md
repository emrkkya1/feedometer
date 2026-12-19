# Custom component library

Owner requested an original reusable UI library instead of generic Material controls. Approved the cyan/charcoal control prototype with these adjustments: rounder switches, denser popovers, no underline in switching/period controls, and custom textboxes.

## Implemented direction

- Compact rounded switches: 44×27 dp visible track and 21 dp circular thumb inside a minimum 48×48 dp target. No check/minus glyph or underline.
- Static-labeled BasicTextField inputs, inset surfaces, 10 dp corners, clear focus/error borders; no floating Material labels.
- Anchored popovers with 4 dp outer inset, 12 dp corners, 48 dp actionable rows, optional selection check, bounded scroll height, RTL placement and edge flipping.
- Filled segmented selections with no underline; weekday multi-select controls retain separate checked states.
- Flat cyan/neutral buttons, icon buttons, custom checkbox and a simple three-tab navigation bar without the Material pill indicator.
- Shared tokens, state-hoisted controls and a non-persisted light/dark component gallery. Component API and examples: `app/src/main/kotlin/app/feedometer/ui/components/README.md`.

Adopted by Home, Statistics, Focus, Settings, group/limit editors, the app picker and legacy rule-editor compatibility route. Material typography/icons and structural scaffolds/dialogs/sheets remain; the interactive controls themselves use Foundation/BasicTextField/Popup. No schema, rule evaluation, accessibility permissions or native partial/full-overlay code changes in this task.

## Verification

Ten isolated Android component tests and eight actual app-flow regressions pass on the authorized Samsung phone. Four JVM popup-position tests cover layout edges/RTL. Text-field tests include editing/clear, read-only presentation and 1.6× font scale with RTL. Tests also cover disabled controls, native outside-tap routing, arrow-key/Enter selection and Back/Escape dismissal without leaving the owner.

An initial run could not render because the phone was locked; owner unlocked it. Test Activities now temporarily hold their own windows awake, restoring the flag afterward (no device timeout change). Native key tests must wait for the popup to own window focus; a pre-focus Back injection can target the underlying Activity. Back handling is explicit, and the passing tests exercise the ready popup window. Outside-tap tests route through Android WindowManager instead of bypassing native Popup dismissal with direct owner-view injection.

Private pre-install backup: `/tmp/opencode/feedometer-custom-controls-backup/pre-controls.tar`. Final database comparison confirms all original groups/clauses unchanged and prior usage retained; temporary smoke-test groups were removed. No personal screenshots, notification contents or conversation text captured. Accessibility setting remained enabled at final check; returned to MainActivity. Full TalkBack exploration, every font scale/OEM/window size and final owner appearance approval remain separate from these checks.
