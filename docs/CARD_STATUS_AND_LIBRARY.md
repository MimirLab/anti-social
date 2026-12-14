# Card activity and saved discoveries — 0.36.0-rc6

Cards show **Updating…** when an owned job is running or queued and **Ready**
when none is outstanding. Tapping the badge explains the current work. Ready
describes background activity and makes no claim about source coverage.

### Display timing in 0.38.121

The card opens in its current state. Subsequent jobs get 140 ms to finish
before the badge rolls into Updating. The badge waits for 450 ms of quiet
before returning to Ready or the broader Searching state. A new job during
that gap cancels the pending transition. This keeps a handoff between image,
name and archive work from flashing a checkmark. A different card, a review
action or a comparison pause resets the presentation. Taps and accessibility
state use live work throughout. Turning off Android motion leaves the timing
in place and switches the artwork to static poses.

Each accepted manual refresh draws one line from a shuffled, in-memory set
shared by the feeds. The line stays with that refresh through retraction.
Automatic checks, rejected pulls and recomposition consume no lines. The
completion message remains separate and follows source coverage.

Status follows existing work. It starts no probes, downloads, model calls or
polling timers. Its in-memory leases are released on completion, failure and
cancellation. Overlapping jobs, replacement searches and source editions have
independent leases, so an older completion cannot clear a newer update. The
tracker retains only outstanding jobs and does not add another history cache.

The social-card indicator covers image loading and metadata inspection, public
account-name resolution, archive checks, source records, Context and cross-post
matching. A collected card observes all its admitted source editions and media.
Business/event indicators use their associated publisher pages, owned business
reads, social-account validation, and restaurant-menu work. An unassigned search
hit cannot claim to be enriching an unrelated card. Search's overall activity
continues to represent discovery whose owner is not yet known.

A route that failed or was stopped releases its activity. Existing source
availability messages and cached content remain; Ready does not turn that
failure into working content. NetworkGateway, Tor selection/failure behavior,
route budgets and acquisition priority are unchanged.

## Library

Library's All view includes saved businesses and events alongside its existing
post copies/history. Businesses and Events have visible filters and participate
in local Library search. Results use saved time; event occurrences are retained
even after their date passes. Search's former Saved switch and the collection
menu's redirect back to Search are removed.

No storage migration or re-download is required: the existing protected discovery
copies are read directly, independently of live directory records, current area,
route-health caches and ordinary expiry. Opening one never starts discovery,
account validation or an automatic menu refresh. Captured text, contacts, menus,
evidence and source links remain available. External pages and linked images
remain explicit reading actions; this change does not download every linked
attachment. Post collections and retained-history controls keep their existing
behavior; post collections do not filter the business/event categories.

Saved events use their declared timezone. Older records without one can use a
known nearby area; an otherwise unqualified instant is explicitly labeled UTC.
No location service or network geocoding is performed for Library display.

### Library navigation in 0.38.122

The Library merges ordered post and discovery keys before loading up to
64 cards. The next and previous controls move through older and newer
results. Changing the text, scope or collection returns to the first page.
A post and its captured replies use a single result slot in each scope.
Matching a reply can still open its parent with the match identified.

Browsing saved discoveries only reads keys and save times until a card
is needed. A text search also checks saved dish names, descriptions,
dietary labels, contacts and hours in the selected scope. Changing the
query cancels the previous scan between rows. Routine publisher updates
leave that scan alone.

A chain save writes all missing branches together and keeps the original
snapshots of any branches already saved. Removing the entire saved chain
also runs in one transaction. A failed write leaves the previous set intact.

## Qualification

Core tests exercise overlapping ownership, unrelated-card isolation, idempotent
completion, failure, cancellation and replacement jobs. Native journeys use a
blocked public-details fixture, cancellation, merged post editions, and immutable
saved business/event copies opened through Library with a discovery backend that
rejects every request. Actual native screens and feed performance are checked
before preview promotion. External source availability and physical-phone
performance remain separate from these local fixture checks.

Recorded qualification: 1,781 core cases, zero failures, one optional native
embedding dependency skip; 252 selected Android cases, 251 passed and one
explicit live-search/Tor opt-in skipped. The attribution layout passed 77 native
rechecks, and final queued-route ownership passed 47 further native rechecks.
Release lint, debug/release assembly, and actual native screen inspection passed.

The existing 240-post/120-group emulator stress fixture completed successfully:
7.94 s until the first merged card, 4.75 s for the eight-swipe sequence. Its window
frame median was 147 ms. This is a performance sanity check, not phone FPS or a
new speedup claim: the attribution layout changes card heights, so the same
swipes travel through a slightly different visible range. Remaining emulator
frame stalls and physical-phone qualification remain explicitly separate.
