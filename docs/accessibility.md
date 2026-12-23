# Accessibility and direction

Wedjat is Arabic first, so right-to-left is the normal case and English is the
twin. This line of work makes the interface usable with TalkBack, with a large
system font, in the sun, and with one hand.

## The rules

| Rule | Where it lives | Test |
|---|---|---|
| A tappable thing is at least 48dp | `ui/a11y/A11y.kt` — `a11yTap` | `SourceScanTest.everyTappableThingGoesThroughTheAccessibilityWrapper`, `A11yRulesTest.touchTargetIsAtLeast48dp` |
| Text is never smaller than 12sp | the same constant | `SourceScanTest.noTextIsSmallerThanTheFloor` |
| Text reaches WCAG AA (4.5:1), shapes reach 3:1 | `ui/a11y/A11yPalette.kt` | `A11yRulesTest.everyTextPairReachesAaInBothThemes` |
| Layout is written in start/end, never left/right | every screen | `SourceScanTest.layoutIsWrittenInStartAndEndNeverLeftAndRight` |
| Every control has a name for TalkBack | `a11yTap(label = …)` and `ui/a11y/A11yStrings.kt` | `A11yStringsTest` |
| A drawing is not announced twice | `Modifier.decorative()` | `SourceScanTest.drawingsAreSilentUnlessTheControlHasNoOtherName` |

## How a control is written now

```kotlin
// words on the button: the words are the name
Modifier.a11yTap { actions.openSettings() }

// a drawing: it needs a name, and the name comes from A11yStrings
Modifier.a11yTap(label = LocalA11yStrings.current.get(A11yKey.CLOSE_TAB, title)) { onClose() }

// a switch reads its own state
Modifier.a11ySwitch(label = title, state = labels.get(if (checked) A11yKey.ON else A11yKey.OFF)) { onChange(!checked) }
```

`.clickable` is not used in `ui/` any more: `a11yTap` wraps it, merges the row
into one TalkBack node, and adds the 48dp target. The scan test fails the build
if a raw `.clickable` comes back.

## Names

Every name that is not written on the screen lives in `A11yStrings`, in Arabic
and English, with the number of values it takes. A key with no translation, a
blank one, or a template whose `%s` count disagrees with its `A11yKey` fails
`A11yStringsTest`.

## Direction

`MainActivity` provides `LocalLayoutDirection` from the chosen language, so every
`start`/`end`, `Alignment.Start`, `TextAlign.Start` and `Arrangement.Start`
flips with it. What does not flip on its own and is handled here:

- the back arrow (`BackGlyph`) mirrors its tip with the layout direction;
- a URL, a version or a percentage stays left-to-right inside an Arabic row
  (`TextDirection.Ltr`), because a mirrored URL is unreadable;
- the switch knob and the sheet's rounded corners use start/end, so they follow.

## Fonts

The type scale was raised one step and floored at 12sp, and every fixed height
that holds text became `heightIn(min = …)`, so a 200% system font grows the row
instead of clipping it.
