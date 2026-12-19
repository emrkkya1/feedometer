# Feedometer UI components

Feedometer's reusable, state-hoisted Compose control library. Interactive primitives are built with Compose Foundation, BasicTextField and Popup—not by changing the colors on Material Switch/TextField/DropdownMenu widgets.

## Components

- `FmSwitch`, `FmCheckbox`: accessible checked/disabled states, 48 dp minimum targets. Pass `null` as the callback only when a containing labeled row owns the toggle semantics.
- `FmTextField`: genuine BasicTextField, static label, inset surface, focus/error borders, numeric keyboard options, read-only/disabled modes and optional supporting text. Never stores or validates business data itself.
- `FmSelectionBox`: focusable clickable selection surface; the caller chooses whether it opens a popover or another screen.
- `FmPopover`, `FmMenuItem`: compact anchored menus with optional selection marks, scrolling, outside-touch/Back/Escape dismissal, arrow-key navigation and RTL/edge-aware positioning. Place beside its trigger inside a `Box`.
- `FmButton`, `FmSecondaryButton`, `FmTextButton`, `FmIconButton`, `FmTonalIconButton`: shared focus, pressed and disabled presentation. Destructive presentation is available through `FmButtonStyle.Destructive`.
- `FmChoiceChip`: single- or multi-select choices; use `multiSelect = true` for independently toggled weekdays.
- `FmSegments`: controlled single selection, filled active segment, no underline.
- `FmNavigationBar`: the app's three-tab navigation without a Material indicator pill.
- `FmComponentGallery`: non-persisted Android Studio light/dark previews for all control states. It is not a production settings screen.

`FmTokens` owns common target/field geometry and shapes. The app's existing `FeedometerTheme`/`BrandIdentity` supply contrast-aware colors and readable type; this compatibility bridge can be extracted if the library later becomes a separate module. Material `Text`, `Icon`, layout scaffolds and structural dialogs/sheets are still used where appropriate. This is not a claim that Material dependencies have been removed entirely.

Existing screens explicitly alias some `Fm…` imports to their former call-site names for a low-risk migration. The explicit imports resolve to this library, not the wildcard Material imports. New components should use the `Fm…` names directly.

## Example

```kotlin
var name by rememberSaveable { mutableStateOf("") }
var enabled by rememberSaveable { mutableStateOf(false) }
var expanded by remember { mutableStateOf(false) }

FmTextField(name, { name = it }, label = stringResource(R.string.rule_name))
FmSwitch(enabled, { enabled = it }, Modifier.semantics {
    contentDescription = context.getString(R.string.enabled_rule)
})
Box {
    FmSecondaryButton(onClick = { expanded = true }) { Text("Select") }
    FmPopover(expanded, { expanded = false }) {
        FmMenuItem(text = { Text("Option") }, selected = true,
            onClick = { expanded = false })
    }
}
```

Keep application-specific strings localized and business rules outside the controls. Do not use smaller explicit size constraints that defeat the 48 dp target. State is supplied by the caller, so disabling a control does not silently rewrite a saved rule.

## Checks

`FmPopoverPositionTest` covers LTR, RTL, overflow flipping and edge clamping on the JVM. `ComponentLibraryTest` covers toggles/checkboxes, disabled actions, editable/error/read-only fields, large-font RTL composition, menu selection, native outside touches, Back/Escape dismissal and keyboard navigation on Android. Native menu tests wait for popup window focus before sending keys; sending immediately can race Android focus transfer. Outside-touch tests use WindowManager input routing, rather than dispatching directly into the underlying Compose owner.

`OverhaulUiTest`, `LimitSettingsUiTest` and `UiSmokeTest` verify adoption in the actual app flow. Tests hold only their own Activity window awake and restore that flag; they do not change device timeout/security settings. No enforcement, storage, permissions or native accessibility-overlay rendering logic belongs in this package.
