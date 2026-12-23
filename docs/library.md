# History, bookmarks and address-bar suggestions

Everything the browser remembers about the person's own browsing lives in one
SQLite file, `wedjat_library.db`, behind two stores in `com.eid.wedjat.library`.

## Why SQLite and not SharedPreferences

Until 0.4.0 the last 500 visits sat in the tab session JSON. That does not hold:
a year of browsing is thousands of rows, it has to be searched, grouped by day,
and deleted in pieces (one row, one day, everything), and rewriting one JSON
blob for every page load gets slower as the list grows. History is now a table
with indexes on `visited_at`, `url` and `day`; a search is one `LIKE` over a
folded `search_key` column, and a read is `ORDER BY visited_at DESC LIMIT n`.

Bookmarks ride along in the same file so one backup section can carry both.

## Tables

```
history(id, url, title, visited_at, visit_count, day, search_key)
folders(id, name, created_at, sort)
bookmarks(id, url UNIQUE, title, folder_id, created_at, sort)
```

- `day` is the first millisecond of the visit's local day, so "delete this day"
  is one indexed delete.
- `search_key` is `TextFold.fold(url + " " + title)`: lowercase, and Arabic
  letters folded (`أ/إ/آ/ا`, `ة/ه`, `ى/ي`, harakat and tatweel dropped). A search
  for «مدرسه» finds «مدرسة».

## Rules that live in the stores, not the screens

- `HistoryStore.record` keeps one row per page per visit: opening the same page
  again within `MERGE_WINDOW_MS` (30 minutes) updates the row it already has.
  That is how the title, which arrives a moment after the URL, lands on the same
  row instead of creating a second one.
- Only `http`/`https` are recorded; the fragment is dropped.
- The oldest rows go once the table passes `MAX_ENTRIES` (20,000).
- `BookmarkStore` saves a page once (`url` is `UNIQUE`), folders are one level
  deep, and deleting a folder keeps its bookmarks at the top level.
- The address field ranks: the address itself, then bookmarks (host prefix beats
  title prefix beats a plain URL hit), then visits (`HistoryRank`), then the
  engine's own suggestions.

## Backup section

`BookmarkBackup.SECTION` is `"bookmarks"` and the payload is the output of
`BookmarkStore.exportJson()`:

```json
{
  "version": 1,
  "exportedAt": 1766000000000,
  "folders": ["عمل"],
  "bookmarks": [
    { "url": "https://example.com/a", "title": "A", "folder": "عمل", "createdAt": 1766000000000 }
  ]
}
```

Folders travel by **name**, not by row id, so a payload restored on another
phone still lands in the right folder. Restoring is
`BookmarkStore.importJson(text)`: it creates missing folders, skips pages that
are already saved, and returns how many of each changed.

A backup feature that carries settings can embed this object under the key
`bookmarks` and hand it back to `importJson` on restore; nothing else has to
know about the bookmark tables.

## The old session history

`TabManager.restore()` reads the `history` array an older session file may still
hold, imports it once (newest wins per URL, timestamps kept) and stops writing
history into the session file. See `HistoryStore.import`.

## Tests

The stores, the ranking, the day labels and the backup format are plain Kotlin
with no Android imports, so they run as ordinary JVM unit tests:

```
./gradlew :app:testDebugUnitTest
```

`app/src/test/java/com/eid/wedjat/library/` holds the tests and the in-memory
DAOs they run against (`MemoryHistoryDao`, `MemoryBookmarkDao`), which follow the
same contract as the SQLite ones.
