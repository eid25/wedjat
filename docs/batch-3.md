# Batch 3: the five features from wedjat-100 (#11–#15)

Features 11 to 15 of the shared list: one-tap zoom, the gesture bar the user draws
themselves, a sideways swipe on the address area, the home button's long press, and
voice commands. Each one keeps its rules in `com.eid.wedjat.library`, where the JVM
unit tests reach them; the screens only draw and call the presenter.

## #11 One-tap zoom (`library/TapZoom.kt`, `engine/PageZoom.kt`)

Tapping the page while the mode is on enlarges the spot that was tapped; tapping
again puts the page back where it was.

- `TapZoom.plan` takes the tap, the page's own numbers (viewport, scroll, page
  size) and returns the zoom level and the two scroll offsets. The tapped point
  ends up in the middle of the screen, and the scroll is clamped to the page, so a
  tap near an edge never shows blank space.
- `TapZoom.reset` divides the current scroll by the current zoom, so leaving the
  zoom keeps the reader on the same paragraph instead of jumping to the top.
- GeckoView 162 has no `evaluateJS` and no zoom on its pan/zoom controller, so the
  page answers two commands over the existing `wedjat-pages` port: `metrics` (how
  big is the screen and the page) and `zoom` (set the page's own CSS `zoom` and
  scroll). Nothing about the site's layout is rewritten, so clearing the zoom
  restores it exactly.
- The mode is a switch in Settings → التحكم, and in the quick menu.

## #12 The gesture bar you draw yourself (`library/DrawnGesture.kt`)

The five swipes in `GestureBar` stay as they are. Anything with two directions in
it (an L, a V, right-then-left) is free for the user to claim:

- `DrawnGestures.pattern` turns a finger's path into the directions it took
  (`→↓` is `rd`). A path shorter than 60px is a tap, and one with more than four
  directions is refused, because a gesture nobody can repeat is not a gesture.
- `DrawnGestures.bind` gives an action to a shape. One action belongs to one
  gesture, so claiming a taken action moves it, the same rule `GestureBar.bind`
  already uses for the built-in bar. The list is capped at six, and a new gesture
  at the cap pushes the oldest one out.
- `DrawnGestures.parse` drops anything it cannot trust in the saved value: an
  unknown direction, an unknown action, a repeated shape, a second gesture
  claiming an action already taken.
- The gesture bar reads the whole path now: a two-direction shape is looked up in
  the user's own list first, and a plain swipe still does the built-in thing.
- The studio (Settings → التحكم → ارسم إيماءتك) is the drawing pad: draw, see the
  directions the app read, pick the action, save. Saved gestures are listed with a
  delete.

## #13 A sideways swipe on the address area (`library/AddressSwipe.kt`)

A mostly horizontal swipe on the domain block steps through the page's history:
right goes back, left goes forward, the same directions as the gesture bar. It
takes 44dp of travel and a swipe at least 1.6× wider than it is tall, so a thumb
drifting while scrolling does not jump the page.

## #14 The home button's long press (`library/QuickMenu.kt`)

The capsule now has a home button. A tap goes to the start page; a long press opens
the quick menu: new tab, tabs, close tab, reload, one-tap zoom, voice, the gesture
studio, reader, find, history, bookmarks, downloads, settings.

The menu never shows a row that cannot work: closing the last tab is left out
entirely. Zoom and voice stay visible but greyed when they are off or unavailable,
because seeing them is how the user learns they exist.

## #15 Voice commands (`library/VoiceCommands.kt`)

The phone's own recogniser turns speech into text (the same path voice search
already uses, so the app never asks for the microphone). `VoiceCommands.parse`
decides what the text meant, in Arabic and English, with the Arabic folded the same
way search is: «أرجع» and «ارجع» are the same word.

- Commands: back, forward, reload, close tab, new tab, tabs, top, bottom, find,
  reader.
- «ابحث عن …» / «search for …» searches, «افتح …» / «open …» opens, and a bare
  address opens.
- Anything else is `Unknown`, and the browser says it did not understand instead
  of guessing.

The recogniser is launched from the quick menu (أمر صوتي), and the switch is in
Settings → التحكم.

## Tests

Five new test classes beside the code, 47 tests:

```
./gradlew :app:testDebugUnitTest
```

`TapZoomTest`, `DrawnGestureTest`, `AddressSwipeTest`, `QuickMenuTest`,
`VoiceCommandsTest`.
