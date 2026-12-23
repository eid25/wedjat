# Feature batch four (16–20)

Five items from `wedjat-100`, on a branch off `release-0.5.0`. Each one keeps its rule
in `com.eid.wedjat.library`, where the JVM tests reach it, and keeps the screen thin.

## 16 · Smart back

`library/SmartBack.kt`. Plain back walks the tab's back-forward list one step at a
time, so a login bounce or a redirect drops the user on a site they never opened.
Smart back looks back for the nearest earlier page on the same registrable site (the
same `SiteContainers.siteKey` the containers use) and jumps there; with nothing to
jump to it takes the one plain step.

- The list comes from `GeckoSession.HistoryDelegate.onHistoryStateChange`, kept per tab
  in `TabManager`, and the jump is `gotoHistoryIndex`.
- `MAX_SKIP = 12`: past that the button steps once instead of scanning a long list.
- A page with no registrable site (`about:blank`, a bare host) never jumps.
- `BatchFourSettings.smartBack` turns the rule off; the switch is in settings.

## 17 · One-handed mode

`library/OneHanded.kt` holds the numbers, `ui/skin/WedjatSkin.kt` draws them. On:

- the capsule grows (68 → 78dp) and sits lower (30 → 10dp above the edge);
- every target is 56dp instead of 44, which is the first size in the skin that clears
  Material's 48dp minimum;
- a reach strip of five actions (back, forward, tabs, search, reload) appears above the
  capsule, ordered so the primary action is nearest the thumb in both reading
  directions.

## 18 · A buzz per gesture

`library/GestureHaptics.kt` maps each gesture to a kind, and the tests hold it to "no
two gestures share a buzz and none is off". `ui/skin/Haptics.kt` turns a kind into the
Android feedback constant (`CLOCK_TICK`, `KEYBOARD_TAP`, `CONTEXT_CLICK`, `VIRTUAL_KEY`,
`LONG_PRESS`). The gesture bar plays it when it recognises the gesture, before the
action runs, so the hand knows which gesture it made without looking.

## 19 · Per-site cookie jars — shipped in batch one, finished here

The isolation itself (`library/SiteContainers.kt`, one GeckoView context id per
registrable site) went out with batch one and is on `release-0.5.0`. What was missing
is that the user could not see which jar a page was in, or empty one site without
emptying all of them. `library/ContainerBadges.kt` adds:

- a badge in the capsule with the site's jar name and a colour that stays with that
  site between visits;
- `hostToClear`, which clears the registrable site (`bbc.co.uk`) rather than the whole
  suffix, through `StorageController.clearDataFromHost` with cookies, DOM storage, auth
  sessions and the network cache.

## 20 · Burn tabs

`library/BurnTabs.kt`, `TabManager`. A burn tab gets a context id of its own
(`burn:tab-7`), so it never shares a jar with another burn tab or with the ordinary
browser, and it is emptied with `StorageController.clearDataForSessionContext` when the
tab closes.

- Burn tabs are never written to the tab session file: a restart is a close, and the
  tab does not come back.
- A closed burn tab is not offered in "reopen closed" — its data is gone, so it would
  come back as an empty shell.
- A jar that was open when the process died is written down in `wedjat_batch4`
  (`BurnBook`), and `TabManager.sweepBurnLeftovers()` empties it at the next launch,
  before anything else touches storage.
- Turning burn mode on or off for an open tab reopens its session under the other jar,
  so nothing the page stored follows it across.
