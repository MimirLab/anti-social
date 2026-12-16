# Local discovery routing

anti social reconstructs a local business or event record from observed public sources.
Darwin supplies the social routing donor; this remains a standalone native reader.
The business layer uses deterministic routing and extraction, without a model,
website script execution, GPS, root, service account or paid key.

The [local opportunities extension](LOCAL_OPPORTUNITIES.md) adds geographically
gated publishers, LiveWhale/SpaceAPI/Linked Events readers, offered calendar exports
and bounded address resolution while keeping this staged delivery model.

## Planning a visit (0.38.141)

The directory pass keeps secondary Overture categories as searchable terms with
their source. The primary category still labels the business. For OpenStreetMap
places we also read [reservation tags](https://wiki.openstreetmap.org/wiki/Key:reservation),
wheelchair access, outdoor seating and takeaway. A positive outdoor seating cue
can give the opened food card a patio. Artwork adds no facts to the record.

A reservation policy and a way to book are independent. Publisher pages can
offer both through [structured data](https://schema.org/acceptsReservations),
linked action targets or labelled links. We resolve references in the existing
document, preserve both menu fields, and reject incomplete templates, account
actions and ambiguous sets of venue links on a shared site. The selected location
shows one Reservations button with a chooser for multiple destinations. It opens
a published page through the reader. No availability is inferred, no booking is
submitted and no reservation service is contacted during discovery for this feature.
Some destinations require an interactive website to finish booking.

A single [UK food establishment identifier](https://wiki.openstreetmap.org/wiki/Key:fhrs:id)
on a map record can offer an agency link. On a live business card, tapping the
record requests that ID through NetworkGateway over Tor, with a 64 KiB limit
and a 20 second card deadline. An inline result needs matching ID, normalized
name, precise location, supported rating scheme and inspection date. A conflict
or failed request leaves the agency link available. The reader preserves the
agency's scale and flags pending ratings and available replies. Changing branch
or dismissing the sheet ends the check. The result never changes saved records.
Saved-only cards use the deliberate link directly.

Data from the [Food Standards Agency](https://ratings.food.gov.uk/open-data)
via its [ratings API](https://api.ratings.food.gov.uk/help). Contains public
sector information licensed under the [Open Government Licence v3.0](https://www.nationalarchives.gov.uk/doc/open-government-licence/version/3/).
No agency badges or logos are reproduced.

## Offered publisher content and first-card handoff (0.38.101)

SpaceAPI's current [schema](https://spaceapi.io/docs/) puts a space's areas under
`location.areas`. Their published descriptions now reach the existing services
evidence and business search matcher. The previously supported root-level shape
remains usable. Shared descriptions appear once, within the existing bounded
services projection. This does not establish machine availability, public
admission or opening hours.

The structured-page reader also recognizes one initial encoding marker when
choosing XML mode for RSS. The parser still receives the unchanged document, and
publication dates remain distinct from event occurrences. An offered item URL
can lead to its actual dated announcement through the ordinary Gateway path.

There is a separate handoff between concurrent discovery lanes. A directory can
hold the parent-page read while publisher nomination finishes with no further
progress. Previously its later offered link could remain queued for manual More,
with no first card and Search reporting completion. Before a deck is ready, the
lane holding that parent now carries its offered links into another bounded read
batch. Existing eligibility, locality, visited identities, source rests,
connection policy, cancellation and total request/concurrency limits still apply.
Once a usable deck exists, the existing enrichment stage handles later details.
This uses already offered destinations; it adds no provider or speculative query.

Controlled JVM and native comparisons reproduce these failures on the exact
published 0.38.100 APK. A gated native case fixes the parent/nominator ordering
without sleeps; its directly dated calendar control remains readable. The frozen
API 35 and minimum API 26 selections also pass their discovery, cancellation and
captured-source checks. No new model, dependency, permission or storage schema
is introduced. See the dated
[release qualification](RELEASE_QUALIFICATION.md#038101-retain-offered-content-and-finish-the-first-card-handoff)
for the evidence scope.

## Downloaded publisher documents (0.38.100)

Publisher-index results and the documents reached from those results have
separate format checks. The downloaded-document reader now recognizes one initial
UTF-8 encoding marker before its existing leading-whitespace check. Generic
SpaceAPI objects, HTML with a generic media type, and calendar exports can reach
their existing parsers. The acquired document and characters inside values remain
unchanged. The calendar reader separately tolerates one initial marker, after
checking the original document's size; occurrence, timezone, recurrence and field
extraction retain their existing rules. Repeated markers do not become a calendar.

The [Encoding Standard](https://encoding.spec.whatwg.org/#bom-sniff) describes
initial encoding signatures; this change does not introduce general charset
sniffing or rewrite the Gateway's retained response. The JSON interoperability
rule is described below. Calendar marker tolerance is an interoperability measure
around the existing [iCalendar content grammar](https://www.rfc-editor.org/rfc/rfc5545#section-3.1).

Owned native response exchanges reproduce missing business/event cards on the
exact published 0.38.99 APK. Ordinary documents display correctly; adding only the
marker makes four controls lose their cards. The prototype displays all seven
ordinary/marked cases. These exercise actual Gateway decoding, the actual
publisher reader and native Search cards, while replacing only the final exchange
for a synthetic publisher. They establish a response-admission correction, not a
live publisher incident or a phone speed measurement. The frozen API 35 and
minimum API 26 selections also pass their business/event, cancellation and
captured-source checks. See the dated
[release qualification](RELEASE_QUALIFICATION.md#038100-retain-readable-downloaded-publisher-documents)
for the counts and limits of that evidence.

No source, request type, dependency, model, permission or persistence is added.
Existing transport, purpose, locality, structural admission, source waits and
request/concurrency allowances remain in force.

## Publisher response classification (0.38.99)

A readable publisher-index API response can begin with one UTF-8 byte order
mark. The bounded Gateway text reader retains that character. The former JSON
prefix check did not recognize it, even though the existing strict JSON reader
can consume it. LibreY links could consequently disappear into the HTML path
and teach a six-hour HTML preference; the supported 4get response was rejected.
The classifier now recognizes one initial marker and the existing leading
whitespace. It leaves acquired text and characters inside values unchanged.
[RFC 8259 section 8.1](https://www.rfc-editor.org/rfc/rfc8259#section-8.1)
permits this parser tolerance while prohibiting marker emission by generators.

An empty or unclassified response also cannot establish that an API supplies
HTML. Temporary HTML preference now requires a markup-shaped response or the
existing explicit 404/405/410 method response. Blank replies still retain their
ordinary HTML fallback for the current query; a later query can use the API.
Actual HTML responses still teach the supported representation. The same strict
JSON, protocol, structure, byte, destination and challenge checks remain active.

Owned Gateway/SOCKS counterexamples reproduce both causes. A fixed tester
against the exact published 0.38.98 APK and the prototype in both comparison
orders also exercises actual foreground business and event cards. The marked
responses produce no business card on that baseline and readable business/event
cards on the prototype; ordinary responses work in both. These are controlled
response-coverage checks, not an observation that a particular current public
endpoint emits a marker or a physical-phone latency benchmark.

Endpoint/global concurrency, the three-request allowance, selected provider,
Tor/session admission, source pauses and recent-winner timing hints are unchanged.
No source is newly activated. The change adds no request type, model, dependency,
permission, persistence or schema. See the dated release qualification for the
versioned candidate's broader results.

## Delivery and enrichment

Cached records publish first. Independent place, identity and selected-index routes
can deliver the first new cards. A ready card ends the large loading state even
while other lanes finish. Later businesses append to the existing deck; matching
identifiers preserve position through a merge. Open sheets observe updated records.

The second stage checks missing field groups: website, phone, public accounts,
hours, email, description and visit information. Known contact/menu/calendar routes
are ranked by the fields they can provide and by their observed yield. Two targeted
index queries can find missing publishers, while published brand data can connect
branches to websites and contacts. Unknown index links remain discovery candidates;
a search snippet is never a business fact or proof of account ownership.

Supplemental traffic uses NetworkGateway's cancellable deferred child, yielding to
foreground navigation and media. A cancelled read is not a source failure. Leaving
Search, changing its query/area/mode or pausing details cancels the search generation;
late callbacks cannot write into the next request. Query-owned source hints,
route-yield scheduling and menu facts recheck their generation after acquiring
the store monitor and again at commit. Closing a menu also revokes its separate
generation. Source-only updates do not perform factual reconciliation. There is no recurring enrichment
worker or idle crawl. The existing adaptive social heartbeat remains separate.

Public-account validation starts alongside supplemental page enrichment, with its
own two bounded slots (at most eight checks per search), so slow pages cannot use
up every account-validation opportunity. Account candidates rotate across matching
businesses before checking additional aliases. Successful checks share canonical
account cache identities; unknown, empty and unavailable accounts remain hidden.
The full bounded source queue participates in route selection, including later
discoveries. A subsequently identified owner can bind an earlier unowned source
without clearing its failure cooldown. In-memory description fallback extends the
newly extracted record and preserves its contacts and social connections.

### Place and event illustrations

The result list and opened card share a local illustration choice. For places,
`LocalMotif` reads the category, explicit cuisine tags and an eligible business
name. Exact trade labels take precedence over words inside them. A bicycle
repair station gets a bicycle, a car repair shop gets a car. A bakery can keep
its loaf as a cuisine tag changes the hat. Burgers default to a cowboy hat
and bolo tie. A more specific cuisine takes precedence.

For events, the activity in the headline takes priority over a host. Jazz at
the aquarium gets a music note. An evening at the aquarium gets a fish.
The date tile and the opened pass look for an activity and an occasion
independently. A holiday tag arriving after the title can dress a jazz concert
for Christmas while the robot keeps its music note. The small date sticker
changes in place. The selector recognizes ordinary wording such as “brunch
w/ Santa”, common joined hashtags and symbols. It skips familiar place names
such as Santa Fe. Dates alone never trigger holiday art.

The reader checks the headline, up to four event type or category fields and
the first 512 characters of the description. It can use event-specific labels
from JSON-LD, iCalendar, The Events Calendar, Localist, LiveWhale and Linked
Events when the publisher supplies them. Labels retain source attribution.
This step uses data already on the card and makes no requests.

One word or emoji in the name, title or first 512 characters of the description
can fill in a generic illustration. The selector doesn't use addresses, user
queries or linked pages. An opened card can also pick up two small props. A
pizzeria mentioning live music keeps its pizza and gets a music note above it.
`LocalSymbols` maps the emoji to existing drawings. Repeated cues use one
spot. These are playful associations, so a mention of a dog, for example,
doesn't establish a venue's pet policy.

`LocalProps` draws miniatures from built-in paths. Its eight-entry cache holds
only drawings keyed by theme. `LocalScenery` shares backgrounds across related
activities and uses the header's existing one-shot animation. Available width
and the tray and scene determine which props fit. The date stamp and result
icons stay still and the header respects reduced motion. Artwork makes no
network requests and supplies no evidence to search, ranking or routing.

The opened pass can also combine separate clues into one setting. For example,
a night market can keep its stalls under a crescent moon, add a music note
from a publisher category and pick up a dumpling from the description. Beach
yoga can borrow the coast. The diner, espresso bar, bookshelves, studio,
greenhouse, dance floor, lanterns and volcano share shapes and colors with
the other scenes. Sunrise, sunset, moonlight and neon come from words, joined
hashtags or emoji in the listing. The device clock never changes the palette.
Seasonal scenes retain their own colors. The Android mixed-scene test renders
these choices from synthetic business and event records.

When adding a theme, give it a reachable listing or calendar example in
`LocalMotifTest`. The test runs the directory vocabulary through the selector
alongside publisher types and ordinary headlines. The Android tests separately
render every design at card size and check date stability and motion.

### Detail delivery and reading panels (0.38.33)

An explicitly started regional search uses a local scheduling marker in
NetworkGateway. Its initial directory/index requests can coexist with the search's
deferred detail reads; ordinary article navigation and media still preempt deferred
work. The marker changes scheduling only, retaining Tor/session enforcement,
filters, request purposes, redirect checks and existing source/byte allowances.
The first deck starts enrichment without waiting for unrelated discovery lanes.
Published brand-location downloads have one separate slot, so they cannot hold the
light contact-search slot. Late initial discoveries trigger another bounded pass;
there is no unbounded rescan or background subscription.

### Exact storefront aliases and parent brands (0.38.50)

The offline brand index retains the distinction between a storefront name and a
shared parent-brand label. Geographic/category admission happens before choosing
an exact storefront alias; genuine competing exact names remain ambiguous.
Compatible scoped brand labels can use this hint even when the directory omits
the brand ID. Retained qualified source names can also identify a branch when
a website later supplies a locality heading and a generic Store classification.
Up to eight distinct names share one category interpretation; conflicting name
identities remain ambiguous. Public-post mentions do not supply these aliases. Explicit conflicting IDs are preserved. This prevents known chains
from flooding the first deck while website enrichment is still pending, without
combining branch facts or issuing additional requests. See the
[qualification and source record](RELEASE_QUALIFICATION.md#03850-chain-grouping-before-website-enrichment).

Numbered storefront suffixes (`#123`, `Store 123`, `Branch #123`, `Location 123`)
also leave the grouping label in 0.38.52. The full original name stays in its
branch record. This label still needs the existing scoped catalogue or declared
identity/site evidence; a similar name alone is insufficient. Exact structured
food categories such as `FoodEstablishment` and `FastFoodRestaurant` are accepted
as food categories, while a conflicting hardware category remains incompatible.
The controls cover multiple chains, geography, different storefront formats,
conflicting brand IDs, distinct branch facts and late enrichment.

A street appended to a directory name can supply a grouping label only when the
entire suffix equals that record's own normalized street. Extra descriptive words
or a different address do not qualify. A declared brand's trailing generic
`Restaurant`, `Store` or `Shop` descriptor can match an otherwise exact catalogue
alias; other format names and conflicting IDs remain distinct. These hints change
the reading projection, not stored names, source ownership or branch facts.
Explicit scoped brand fields also participate when a schema supplies a generic
branch name such as `Restaurant`. A directory's repeated address cannot promote
its hostname to a competing official chain site; publisher-bound site evidence
and genuinely conflicting official sites retain their existing checks.

### Sparse records and established chains (0.38.41)

Many name-directory results contain only a name, address and coordinates. They
can lack both a brand identifier and a website, so retaining richer brand fields
alone cannot group the resulting deck. After direct grouping, two physically
distinct branches connected by a qualified common site or brand identifier can
establish a chain for an exact normalized name. Sparse records with that name
join only when there is one such chain and no conflicting brand/site assertion.
Known incompatible categories stay separate; unknown categories remain unknown.
A single website claim or repeated names alone do not establish this context.
Every location and its original field evidence remain intact.

A website explicitly bound by the place's scoped website field can participate
even when its hostname abbreviates the business name. Matching published branch
address evidence can also qualify that site's association. Directory, social and
ordering-provider hosts do not become chain-site evidence. This changes the
reading projection, not the shared account-ownership or business-record matcher.
Group keys use the qualified evidence across the group so a sparse first arrival
does not discard a later site's stable key.

The Overture reader retains the optional [brand record](https://docs.overturemaps.org/schema/reference/places/types/brand/),
including its primary name and validated Wikidata identifier, as scoped field
evidence. All preparation stays in the existing background projection. No new
request, source, installed library, model, permission or cache is introduced.

### Chain cards and distance-ordered branches (0.38.40)

The reading deck groups locations after relevance/locality filtering and before
its 160-card allowance. The existing 2,000-record local read bound remains; a
chain's branches therefore share a card allowance while independent businesses
can still appear. Stored business identities, addresses, phones, hours, menus,
source evidence and saved copies remain separate branch records.

Overpass and AllThePlaces retain scoped brand declarations, including brand
identifiers when supplied. The matcher also reads Schema.org brand relationships
and compatible first-party website/name pairs. Intact legacy OSM tag/value keyword
pairs can recover an explicitly recorded brand name from cached records; arbitrary
keywords, a matching name or a shared operator do not establish a chain. These
rules use the distinction between OSM's [brand](https://wiki.openstreetmap.org/wiki/Key:brand)
and [brand identifier](https://wiki.openstreetmap.org/wiki/Key:brand:wikidata).
They describe a reading group, not a legal ownership assertion.

Prepared per-record keys and indexed candidate buckets replace repeated pairwise
website parsing. Before applying weak associations, the matcher checks their full
potential components for conflicting brand IDs. A no-ID or multi-website record
cannot transitively bridge different known brands. Conflicting official websites
also prevent name-only grouping. Ambiguous records retain distinct card keys.
Identity preparation and grouping run in the existing background projection.

The outer deck preserves card positions and keys as discoveries stream in. Each
chain's own location list independently sorts by distance from the selected area
point, with unknown coordinates last. A nearer branch becomes the card's initial
location without replacing a branch already open in the details panel. The picker
shows branch distances and expands twelve locations at a time. Activity lookup
keys are retained across unchanged card compositions. No extra search request,
provider, model, dependency or permission is introduced.

Independent search, menu and filter transitions update their shared state
atomically. Completing a search cannot restore an older menu-loading value;
late search progress also rechecks its generation inside the state update.

The business directory batch marker advances so fresh regional reads can retain
brand fields; unchanged event-hub batches remain reusable. Existing directory
backoff, Tor/session policy, locality boundaries and ordinary cache expiry remain.

### Regional directory admission (0.38.39)

One repository-wide reader handles Overpass batches. It sends the existing
generated geographic/category query as a form POST through `NetworkGateway`,
using required Tor, an exact session and origin pin, and the existing 2 MiB
response cap. It retains the two existing independent operators, at most two
serial attempts, the 24-second per-read deadline and the controller's 50-second
outer allowance. It adds no probes, hosts, concurrent directory attempts, model
or package. Other discovery lanes still deliver their own results progressively.

Recognized business categories compile to their typed tag predicates without
also adding name, brand and alternate-name regex branches for category words.
Unknown names, names mixed with unresolved words and quoted literal searches
retain their identity branches. The original query still reaches the existing
name-directory and publisher-search banks. Business batch-cache identity advances
for this plan; unchanged event-hub batch identity remains reusable.

Successful nonempty network delivery times rank the next eligible endpoint. Queue time,
JSON extraction and SQLite ingestion do not become network-latency samples.
Small endpoint records use the existing bounded ordinary cache for seven days;
they contain no entered queries or coordinates. Query-specific pauses retain
only a hash of the endpoint and generated expression, for five minutes.

A reported query timeout/memory allowance or HTTP 400/414/422 does not disable
unrelated queries. Endpoint capacity/transport failures instead start a short
15-second adaptive pause. HTTP 429, authentication and challenge responses stop
the current directory operation, with a default 60-second adaptive pause.
Bounded `Retry-After` seconds or HTTP dates can extend an endpoint wait up to one
day, including an explicit wait accompanying a query-status failure. These
waits retain the longest valid value if a response repeats the header. Empty
query results do not train an outage or a productive delivery sample. Retry
deadlines survive skipped calls and forced searches. Existing legacy pauses
remain honored until their original cache expiry.

Admission checks known pauses before starting/waiting for transport and again
after acquiring the shared directory slot. Cancellation or a changed connection
selection/session neither trains an outage nor advances to another operator.
Origin-changing redirects remain blocked. Overpass remarks still prevent an
incomplete response from becoming a complete directory result; an ordinary
successful empty `elements` array remains a query-specific empty result.

The [Overpass resource documentation](https://dev.overpass-api.de/overpass-doc/en/preface/commons.html)
distinguishes HTTP 429 rate refusal, HTTP 504 resource admission and per-query
runtime/memory limits. Server queuing can consume part of the unchanged client
deadline; a client timeout alone does not establish a long endpoint outage.
[Private.coffee's published guidance](https://overpass.private.coffee/) recommends
form POST, a meaningful project User-Agent and limited concurrency. The reader
follows those mechanisms while retaining OSM identities, field evidence and
ODbL attribution. Qualification and external observations are recorded separately.

### Default-provider recovery (0.38.38)

DuckDuckGo search now shares one native representation reader between social
search, entity discovery and local publisher discovery. The chosen provider and
entered concrete query stay fixed: HTML GET, the existing HTML form recovery and
the official Lite page are representations of that provider. This never switches
a DuckDuckGo query to Bing, Darwin or another search operator.

A productive first read within the grace period uses one request. After 3.5 seconds of waiting,
a second representation can run alongside the first; the grace period does not
shorten the first read's deadline. A known HTML server-error page promotes the
existing form recovery immediately. Each concrete first-page index query spends
at most three representation reads, including forms. Two ordinary readers and one reserved
Lite reader are shared across the Gateway, preventing queued ordinary searches
from occupying every recovery slot. Each local read also takes the existing
repository-wide local index permit. The productive format is remembered for six
hours across at most sixteen source roots, bound to the current opaque network
session. This memory contains no queries and adds no idle worker or probe.

Foreground search preempts deferred network work before waiting for a reader
slot. Initial discovery retains its scheduling marker and can coexist with its
own supplemental detail reads. Cancellation releases the slots. Unready required
Tor, a changed session/connection selection, changed original-access permission or
reader-policy revocation prevents the old operation from continuing. Requests and
forms retain exact origin pins and their byte allowances: 1 MiB for local index
material, with the existing public-search and health-read bounds elsewhere.

The common parser handles ordinary HTML results and Lite table results, excluding
advertisements and decoding destination wrappers locally. It scans a bounded
organic window before platform filtering, preserving later platform matches after
earlier off-site results. Article titles or snippets discussing server errors or
challenges do not themselves establish a provider refusal. Actual challenge forms
still do. Publisher search retains links/titles; snippets do not become business
or event facts. Linked material still goes through the existing acquisition,
washing, extraction and geographic/date admission pipeline.

Lite continuations use a distinct `search-lite-form` envelope; legacy
`search-form` envelopes remain HTML-only. Each retains its actual issuer URL,
path, query and bounded allowed form fields. Foreign origins, credentials,
changed queries, navigation paths and ambiguous controls are rejected. An HTML
`base` element cannot redirect the continuation. A continuation does not retry
through another representation. Existing outer query-plan and directory bindings
remain in force. The selected logical source stays DuckDuckGo; provenance records
the actual acquired HTML or Lite URL.

Refusals stop new representation attempts. Shared feedback retains the strongest
observed refusal across parallel replies; a later shorter wait cannot overwrite
it. Already completed useful material can coexist with a pause. Local routing
records that combined outcome as one partial observation. A pause learned while
work was queued is denied admission, rather than counted as a new server failure
or used to renew its deadline. Known query-specific empties also remain local
eligibility decisions.

The [official non-JavaScript documentation](https://duckduckgo.com/duckduckgo-help-pages/features/non-javascript)
identifies both HTML and Lite. Separate protected Android observations returned
organic material in 31,376 decoded bytes for HTML and 22,339 bytes for Lite.
Those are dated responses, not a controlled speed or phone benchmark. This native
implementation adds no search package, model, permission or setting. See
[release qualification](RELEASE_QUALIFICATION.md) for the controlled counterexamples
and current native validation.

### Independent publisher links (0.38.37)

The initial 0.38.37 publisher bank included one qualified 4get endpoint alongside the
existing LibreY routes. This is a separate `publisherSearchSources` bank: it does
not advertise native social-search support or add a new user-selected provider.
Selecting Bing or DuckDuckGo still uses that provider alone. Regional requests
remain Tor-only through NetworkGateway, with pinned origins and captured sessions.
The existing three-read ceiling and three-reader concurrency limit also cover the
additional protocol. No idle probes or continuous crawl are introduced.

The small native reader uses `/api/v1/web?s=…`, retaining only organic `web`
destination/title pairs after checking the protocol's explicit `status: ok`.
HTTP 200, answer panels, snippets and related searches do not establish content
or facts. Missing/wrong shapes, duplicate critical fields and bounded-structure
violations are rejected. Continuation tokens are deliberately ignored here: local
publisher discovery takes one bounded batch, and 4get documents single-use,
short-lived tokens that cannot safely be treated as reusable page URLs.

If a cheap LibreY API returns no links or lacks its supported representation, its
retained HTML candidate moves ahead of unstarted mirrors. This preserves the
server-assisted coverage as the bank grows, spending an ordinary attempt rather
than adding work. Authentication, challenge and explicit server waits do not
trigger a representation retry. Endpoint/transport waits cover the new protocol;
cancelled losers remain absent from failure learning. Redirect wrapper decoding
also requires a real Bing/DuckDuckGo hostname boundary.

The 2026-10-25/26 Android qualification inspected published candidates once per
selected representation and cached the responses outside public source. Only
`4get.canine.tools` supplied usable organic JSON links among the inspected new
engines. Other observations included a JSON failure under HTTP 200, challenge
HTML, authentication/rate/403 refusals and SOCKS failures. No SearXNG route was
activated. A catalog entry or an operator's uptime report is candidate evidence,
not proof of usable content through the reader's transport. One successful read
does not guarantee continued availability or regional coverage.

Protocol references: [4get API](https://git.lolcat.ca/lolcat/4get/src/branch/master/api.txt),
[published instance directory](https://4get.ca/instances), and
[SearXNG formats and requests](https://docs.searxng.org/dev/search_api.html).
This is a native protocol implementation; no external engine, scripting runtime,
model, dependency, permission or service account is bundled.

### Recent useful publisher priority (0.38.98)

Publisher queries record a short-lived ranking hint when a useful publisher
answer wins while an earlier, previously measured read remains outstanding.
That earlier read has established an elapsed lower bound, even though cancelling
it does not establish a failed endpoint. Otherwise its old fast timing can keep
putting it first on subsequent queries.

Only admitted reads have a receipt. Endpoint/global-slot queues, completed
results, whole-query cancellation and invalidated sessions do not supply one.
The receipt must still match the source's current health observation; a newer
completed observation takes precedence. Hints are scoped to the exact source,
search capability and Tor transport, bounded to 512 keys and absent from persisted
health snapshots. Their ranking contribution decays to zero within 30 seconds.
A new useful delivery clears the hint; a weaker elapsed receipt cannot renew its
window. A clock rollback drops the affected hint. Availability, outcome counters,
server waits, hedge intervals and the three-attempt allowance retain their
existing policies. The earlier endpoint remains eligible for fallback.

In two owned Android 15 comparison orders, the published 0.38.97 business journey
observes its first visible card at 1,698/1,697 ms and two stable useful records at
2,150/2,148 ms. The prototype observes 956/1,046 ms and 1,382/1,436 ms respectively,
with two rather than four index requests. Both query topics remain present.
The same tester independently reproduces the repeated-read assertion failure on
the published APK, then passes its new index and native deck controls on the
prototype. Twelve fresh foreground frames are inspected. These are two controlled
observations per runtime, with owned 120 ms responses and fixed source/cache
state; they establish no live-source, phone, p95 or energy distribution.

The [release qualification](RELEASE_QUALIFICATION.md#03898-prefer-recent-useful-publisher-sources)
records the final APK's wider Android and retained-source checks separately.
Design references include [Finagle's Peak EWMA](https://twitter.github.io/finagle/guide/Clients.html)
and [C3's adaptive replica-selection study](https://www.usenix.org/conference/nsdi15/technical-sessions/presentation/suresh).
No upstream implementation, dependency or server-coordination mechanism is bundled.

### Publisher query contention and queued representations (0.38.97)

The two publisher queries share three reader slots. Previously, they could fill
those slots with requests to the same two stalled endpoints, leaving a useful
third endpoint waiting. When multiple Darwin endpoints are eligible, a small
gate for each endpoint now precedes the shared readers. Waiting holds no reader
slot. A first queued read keeps its normal grace; a queued hedge to another
endpoint can advance the plan. An HTML representation of the same endpoint
retains its normal grace. Single eligible endpoints and the selected Bing and
DuckDuckGo paths keep their existing admission.

| Boundary | Limit and meaning |
| --- | --- |
| Endpoint gates | At most 64 keys from the fixed publisher bank; no query history or background poller. |
| Shared readers | Three admitted reads across concurrent publisher queries. |
| Query budget | Three issued or provisionally reserved attempts. An admission skip releases its unissued place; an issued attempt is never refunded. |
| Query work | At most three running or queued candidates; waiting is a scheduling event, not a source failure or completed result. |

Reservations preserve the earlier queued read when faster empty peers finish.
If a companion learns that an API needs its public HTML route, the waiting
query keeps that HTML candidate at the front without issuing the obsolete API
call. Explicit endpoint waits still prevent a representation retry. Every
admitted read rechecks source eligibility, the selected provider and the captured
Gateway session before acquisition. Each query retains its own results; a useful
answer cancels that query's losers.

A healthy endpoint's companion can wait for one earlier response. No fixed delay
or extra request is added to the ordinary fast case. One paired native fixture
with 30 ms responses completes both topics in 46/49 ms before this change and
84/82 ms afterward, with two requests in both cases. These are owned index
observations, not live-source or phone figures. First cards stream independently
of the companion. See [release qualification](RELEASE_QUALIFICATION.md#03897-coordinate-publisher-queries-without-losing-their-results)
for native card delivery, retained-content controls and the rejected preemption
experiment. Tor, origin, refusal and saved-record rules remain in force; this
does not serialize the separate social SourcePool.

### Publisher availability and browser challenges (0.38.96)

The publisher-link bank adds four qualified 4get hosts to the three retained
ones: `search.yonderly.org`, `search.hacktivista.org`, `4get.circulars.dev` and
`4get.lurx.net`. Candidates came from the
[published directory](https://4get.ca/instances) and the hosts' own instance
pages. They remain publisher-link sources, without acquiring native social-search
or historical-feed capabilities.

On November 1, eight candidate roots each received one Android Gateway/Tor read.
Four returned ten links accepted by the production strict parser; three failed with
HTTP 500, HTTP 403 or a refused origin-changing redirect. The remaining HTTP-200
response was an Anubis browser challenge. Only the four productive candidates
advanced. A second, separate query for an unrelated public institution passed
through the native production protocol on each: ten links, including five for
the selected institution or its calendar. Their post-readiness observations are
5.902, 4.105, 2.963 and 3.207 seconds in the order listed above. Responses are
cached outside public source and inspected without repeating the requests.

These dated reads qualify particular link operations. They do not establish
continued availability, separate operators or independent underlying indexes,
nor measure a complete local deck or physical-phone latency distribution. Search
snippets remain discovery hints; the publisher must supply factual records.
The same three-attempt and three-reader limits, learned ordering, selected
provider, Tor/session and origin rules apply. No background sweep, new protocol,
runtime, model, dependency, permission or database migration is added.

The challenge response also exposes a confirmed classification gap. Publisher
search previously treated its HTTP-200 HTML as an unsupported representation,
while the article/archive readers already recognize its Anubis script marker.
A LibreY API could consequently retry the same gate as HTML; an unsupported
4get response did not establish the normal endpoint-wide challenge pause.
Publisher search now recognizes `script#anubis-main` before considering an HTML
capability fallback. It neither runs the script nor makes another challenge
request. Literal escaped markup or ordinary result text discussing Anubis stays
readable. The [Anubis project](https://github.com/TecharoHQ/anubis) documents its
browser-challenge role; no server code is bundled.

Native controls fail on exact published 0.38.95 and pass on the candidate. Both
protocol cases retain a usable peer, make no HTML retry, and preserve the original
cooldown across the next query and platform copies. Skipping a paused endpoint
does not train another failure or extend its wait. Existing expiry, refusal,
cancellation, provider isolation and request-budget controls remain in force.
See [release qualification](RELEASE_QUALIFICATION.md#03896-add-qualified-publisher-paths-and-recognize-browser-challenges)
for the final regression and artifact gates.

### Publisher method diversity and unchanged cache work (0.38.51)

The current bank retains `4get.canine.tools` and adds two endpoints from the
[published directory](https://4get.ca/instances): `4get.dcs0.hu` and
`4get.edmateo.site`. Both returned ten organic links through Android
NetworkGateway/Tor and the production strict parser on October 27. Their
post-readiness reads took 3.430 and 3.385 seconds in that qualification. They
add endpoint alternatives; shared frontends can still share upstream engines.
Other inspected endpoints returned a timeout, server error, challenge, rejected
redirect or an explicit JSON failure. None was activated from HTTP reachability.

`LocalWebDiscovery` now snapshots ranking observations, retains learned winners'
positions, and interleaves frontend methods in the unproven slots. A controlled
counterexample previously spent its three attempts on stalled LibreY mirrors
without reaching a working different protocol. The corrected sequence reaches
that protocol as its second attempt. Selected Bing/DuckDuckGo requests stay on
their selected provider, and the same router-wide three-reader and per-search
three-attempt limits, pauses, session checks and LibreY HTML fallback remain.

Repeated publication also used to deserialize and reconcile every cached record,
even when only the query or account availability changed. The store now keeps
one event and one area-scoped business reconciliation receipt in memory. A
receipt hashes the exact bounded active row sequence, payloads, expiry values
and saved IDs; the business receipt also retains the complete area scope. This detects same-length edits from
another database connection without relying on this object's revision counter.
The fingerprint and any repair share a transaction; a failed or outer-rolled-back
transaction cannot certify its temporary output. Expired rows stop participating
at the ordinary read boundary. Protected saved snapshots remain untouched.

There is no new table, migration, dependency, request, polling task or persistent
record copy. Matching still runs when its inputs change and on the first read
after process startup. Only the small receipts survive the operation; temporary
JSON strings from its single input scan can supply decoding on a miss. Ordinary
record reads, relevance filtering and network work have their existing costs.
The measured first pass has some overhead; repeat-work savings are not a claim
that the complete search or a physical phone is the same percentage faster.
See the dated [release qualification](RELEASE_QUALIFICATION.md#03851-publisher-route-diversity-and-repeated-reconciliation).

One further research lead remains **inactive**. Mwmbl's
[documented anonymous API](https://developer.mwmbl.org/) returned real indexed
pages through Android Gateway/Tor, with its public quota applying to anonymous
requests. A generic library query found useful institutional calendars but also
unrelated software and financial pages. An unrelated-region check still placed
out-of-region pages first. This is transport/schema evidence, not sufficient
local-relevance qualification. It is not a new fallback or hidden selected-provider
substitute. Captured responses remain external development evidence; useful
calendar URLs can be investigated separately without treating snippets as facts.

### Selected index routing (0.38.36)

Regional publisher discovery and field-directed searches share one local index
router. It keeps the selected provider and original-access choice fixed throughout
an operation. Darwin's configured search mirrors use bounded rolling attempts:
a readable later mirror can return while an older read is still pending. Completed
results take priority over an expired hedge timer, and a failed latest attempt can
advance its successor immediately. Source and representation fallbacks share a
three-attempt ceiling per concrete query, with at most three local index readers
active across the repository. A winner cancels redundant pending work. The existing
two initial queries, field-query limits and publisher-read allowances remain.

The router shares SourcePool's bounded endpoint/transport learning and existing
local persistence. A refusal at one mirror does not park the entire Darwin bank.
Explicit waits cover other queries and platform copies using that same endpoint
and Tor transport; an in-flight success cannot clear the wait. Empty query results
remain query-specific. Skipped, cancelled and policy-invalidated work does not
train an outage or renew a deadline. Known pauses are checked before transport
preparation; cached field-search hits can return without that wait. Old coarse
`local-index-rest` entries are no longer consulted.

An explicitly qualified `jsonApi` flag enables LibreY's small public JSON
representation. The native adapter streams bounded numeric-key PHP result objects
or arrays, retaining organic destination/title pairs. It ignores special answers,
upstream labels and snippets as factual evidence. Body size, nesting, row and
field limits apply before accepting results. Login/challenge pages, API errors,
unsafe URLs and search-navigation links do not become publisher material. An
optional login form does not hide already public organic results.

The structured first attempt disables LibreY's own instance fallback, frontend
rewrites and special answers. A retained HTML path can still provide the previous
server-assisted coverage within the same attempt ceiling. A missing/disabled API
can select HTML for six hours in a bounded in-memory format bank; explicit
refusals are not retried through another representation. Only the existing
`librey.private.coffee` instance has the flag. A protected Android observation
returned ten links in 4,698 bytes of decoded response text; a separate HTML read
of the same generic query contained 10,709 bytes. These are dated payload
observations, not wire-byte or controlled phone-latency measurements. Additional
catalog candidates included failed, empty and parked responses and were not added
to the active pool. An upstream list or HTTP 200 alone is not delivery evidence.

All requests still use NetworkGateway and mandatory Tor for regional indexes.
Each lookup captures its network session and connection selection; requests and
redirects stay within the selected source origin. A later policy change cancels
the operation rather than silently adopting another session, provider or direct
connection. Generic index delivery trains endpoint observations; it does not
establish that a particular social post can be retrieved. SourcePool still checks
that requested content before delivery.

A separate native regression exposed a batch that passed the query check and then
waited for the store monitor. It could write after the reader changed searches.
Generation admission now runs inside that monitor and before transaction commit;
revoked packets roll back their facts and publisher hints. The controller also
stops obsolete queue work. Native checks use explicit gates and an observed
monitor wait, protecting saved copies and avoiding a timer-dependent assumption
about when the user action occurred.

Interface references: [LibreY API](https://github.com/Ahwxorg/LibreY/blob/main/api.php),
[request options](https://github.com/Ahwxorg/LibreY/blob/main/misc/search_engine.php)
and [server fallback](https://github.com/Ahwxorg/LibreY/blob/main/engines/librex/fallback.php).
The implementation is native Kotlin and adds no packaged search engine, model,
service account or dependency.

### First-card admission and accumulated caches (0.38.35)

The two ordinary publisher readers retain their existing slots. While no useful
deck has appeared, one additional publisher can be admitted after 750 ms of
waiting. Both admission paths use a semaphore bracket and claim the action only
once: this races admission, not duplicate HTTP reads. Once the first deck exists,
new rescue admissions stop. Pending normal work can still contribute useful data;
one fast result does not discard the other publishers. Cancellation releases both
admission paths and preserves the existing request generation and Gateway policy.

The first result no longer depends on finding a readable publisher among only the
first six queued links. A query can continue through its available candidates
while no deck exists, borrowing unused enrichment capacity within the unchanged
overall source/venue-attempt limit. The same policy handles newly streamed hits
and a combined cached hit list. Once cards exist, the usual eight-initial and
ten-supplemental phase limits apply, with the total limit still authoritative.
The required private transport also starts before cached-record preparation, so
local processing does not postpone connection startup. Saved-only reads stay local.

Business matching prepares immutable name, brand, address, phone, destination and
geographic keys once per record in a merge batch. Candidate comparisons reuse
those keys; branch, suite, house-letter, phone, distance and identity rules retain
their existing decisions. Empty/link-only extractions do not reconcile unrelated
businesses or events or invalidate card contents. Typed factual batches prepare
their relevant record types. Account metadata writes enforce their own cache
bounds; publisher queues enforce their own expiry and size. Batched queue offers
share a transaction. By-ID business reads enforce expiry before physical cleanup.
Ordinary record cleanup and protected saved copies retain their separate paths. This follows the approach of reading/processing only needed
data and batching mutations in [Android's SQLite performance guidance](https://developer.android.com/topic/performance/sqlite-performance-best-practices).

Controlled API 35 diagnostics used the same synthetic records and three samples
per fixture, with frozen before/after APKs. Medians below describe the named local
operations in these debug emulator runs, not full search latency or phone speed.

| Cached businesses / events | Business reconciliation, before → after (ms) | Link-only ingestion, before → after (ms) |
| --- | --- | --- |
| 20 / 40 | 157 → 25 | 251 → 1.39 |
| 300 / 800 | 9,447 → 164 | 11,102 → 0.78 |
| 1,200 / 2,500 | 38,132 → 548 | 42,684 → 0.74 |

The frozen prior predicate and prepared matcher agreed across 32,400 synthetic
business pairs. Native tests hold two publishers open while a third supplies the
first business/event card, and cover later useful publishers in both streamed and
cached batches. Dedicated databases check unchanged unrelated payloads, saved
bytes, expiry, rediscovery and bounds. Physical-phone latency, battery and memory
distributions remain unmeasured; [Android's benchmark guidance](https://developer.android.com/topic/performance/benchmarking/benchmarking-in-ci)
explains why emulator timings do not establish those results.

List cards and opened details distinguish actual owned work (Updating), continued
searches that may find more information (Searching), and no pending work (Ready).
Search complete and Search stopped are distinct. Stable status footprints and fixed
reading viewports avoid moving sheet anchors as content changes. Content scrolling
does not also drag the containing sheet; pinned Close, Back and outside-tap dismiss
it. This shared viewport also applies to menus and the native article reader.

Business chain grouping is a display projection over distinct location records.
A shared declared brand or compatible name plus first-party domain can establish
the group. Directory domains and name similarity alone do not. Selecting a branch
retains its own address, telephone, hours, menu and saved record; grouping does not
rewrite one branch with another's fields.

Event actions clean and deduplicate destination URLs, prioritize registration,
and tuck alternative announcements beneath one primary destination. Opening event
details checks up to six unique links with two workers, a 20-second total allowance,
a 10-second per-link limit and at most 1 MiB/four requests per check. These checks
reuse Darwin's protected article/public-copy resolver and the existing bounded
article bank. Successful checks last 30 minutes; unavailable results last five,
and unverified temporary failures one. These are observations, not perpetual
availability promises. Source inspection can deliberately open an unverified URL;
confirmed unavailable actions stay muted. Action-bearing URLs never gain automatic
retrieval permission. Expanding sources permits another bounded batch.

A matching structured Event with an explicit date can supply a short factual native
read when ordinary article extraction reports empty. Login/challenge pages and soft
404s are not rescued by stale structured metadata. Android parsing stays in the
permissionless document worker with read-only input, bounded output and scratch
cleanup. Event-specific article-bank keys include the occurrence and modification
identity, network session and request purpose. A prepared supplemental read can be
reused by the reader; deliberate/private reads cannot be exported backward into
automatic supplemental acquisition. Evidence rendering folds tracking variants,
field names and repeated excerpts without deleting original provenance records.

## Current routes

| Route | Use | Bound and source distinction |
| --- | --- | --- |
| Overture via the existing Fused route | Physical identities, websites, phones and social accounts | City cell plus two precise-match cells; ordinary results expire. Public example availability is source dependent. |
| Photon / OpenStreetMap | Named/category place discovery | One geographic query, 20 results, 512 KiB. Shares OSM identifiers with Overpass. |
| Overpass | Targeted names/categories and local organizer hubs | Selected radius, 350 results, 2 MiB; unavailable routes rest. |
| Selected public index | Discover publisher pages | Two initial regional queries; two additional field-directed queries, at most six hits each. Uses the selected provider and Tor. At most three source/representation attempts per concrete query and three concurrent local-index readers across the repository. |
| AllThePlaces | Existing first-party-derived brand outputs | Published run HTML and statistics select at most two matching files. Only spiders with 1–6,000 reported features qualify; each decoded file is limited to 8 MiB. No global ZIP or spider execution. |
| Publisher/directory readers | Structured branch facts, contacts and explicit source links | Two ordinary readers and one delayed first-deck rescue slot. Eight initial plus ten supplemental reads normally; first-deck discovery may borrow unused capacity within the total source/venue-attempt cap. Each page is limited to 2 MiB and 18 seconds. |
| Public social routing | Verified business profiles and linked public material | Existing Darwin-derived source pool, alternates and allowed original fallback. Eight account checks, two concurrent, 16 seconds each; an empty frontend is not an account. |

The supplemental stage has a 70-second allowance beginning when the first deck
becomes available, overlapping independent primary discovery.
It can end sooner, yield to visible traffic or exhaust its request budget. Missing
information stays missing. A specific public service may contribute nothing while
other lanes continue to produce useful cards.

## Business photos and Yelp details (0.38.139)

**Photos** appears when a business has at least one eligible image reference.
A missing action can mean the publisher was unavailable or the location match
was ambiguous. The gallery identifies the publisher of each picture. Image
requests begin when the reader opens the grid, so an individual file can still
fail to load. Saved snapshots use the references captured at save time.

The website and menu readers collect up to eight distinct pictures from a
business's own page. They use matching structured business images, ordinary
image tags and declared page images. They skip conflicting branch addresses,
template graphics and unknown image hosts. Entrance and menu labels require
location evidence. General pictures may describe the brand. Opening a business
can request one known site through the existing queue if the card lacks photos.
A successful site read from before this change is eligible for a fresh look.
A failed read keeps its retry deadline. No separate photo search runs for
each result in the deck.

Yelp galleries are available for matched US branches when original fallback
is enabled. The website reader works independently of this setting. The
gallery can filter to Outside and Menu when those views have photos. A restaurant's
**Menu** also links straight to its menu pictures, including when no dish list
was readable. Thumbnail requests start in the open grid. Tapping a photo uses
the existing zoomable viewer and media cache. No image analysis or navigation
inference runs here. A photo can be old, and a printed price may have changed.

An opened, addressed branch can reuse known links or run one selected-provider
lookup with the public branch street. A gallery path derived from the public
name and town is another lead after discovery. A partner ID redirect needs
the same business key on the returned gallery. Numbered aliases and longer
business names need an explicit mapping from the requested alias. For a
name expansion both names must match their gallery paths, with the same
street, number, unit and locality. Yahoo Local partner listings can supply a location, hours and a
Yelp-attributed score. With original fallback enabled, a public Yelp gallery
or organic result can establish the branch. A matching name and location are
required before accepting its pictures, score, weekly hours or text menu.
A link or index snippet alone supplies no facts. Dishes join the existing
menu comparison with source links, channels and price differences retained.
Current-week hours expire at the branch's next Monday and only fill a gap.

The card pass has a 26-second ceiling and at most five directory reads through
the existing admission queue. The selected card uses discovery priority so
an unrelated media read cannot cancel its lookup. Until photos arrive, it can
share the existing first-result rescue permit. Location searches use Tor. Directory pages and
photo requests follow the gateway's traffic settings. A selection change or
policy change invalidates late results. Successful reads have a six-hour cache
and unavailable routes can retry independently. Saved snapshots stay separate.
Disabling original fallback blocks Yelp and its photo CDN.

Coverage depends on public responses. Gateway samples yielded readable partner
listings, organic results, galleries and structured menus. Some pages instead
returned refusals, verification redirects or empty application shells. Those
do not qualify. An explicit Yelp verification redirect pauses directory reads
on the affected connection mode for five minutes. Partner reads and pictures
already matched to a branch remain available.
The Yelp reader keeps up to six photos per view, deduplicated by photo ID across
views. Large albums can contain more photos than this selection.
The opt-in LocalGalleryLiveTest uses privately supplied searches on an isolated
fixture device to check the first business through grid and full image display.

## Restaurant menus

Menus are an additional field-directed lane, after the first business cards.
Opening a restaurant can also follow its known menu routes without starting a new
web-index search. Cached menu text appears immediately. An explicit menu request
has at most four reads, 14 seconds per read and a 35-second overall deadline.
Two menu readers are admitted at once; simultaneous reads of the same restaurant
route share their result. Query/navigation cancellation prevents late writes.
Event searches do not spend their supplemental read budget on menus.

The bounded pool is ranked **before** its six-route cap. Verified location menus
and hosted tenant routes precede aggregator fallbacks; a featured-items excerpt
does not complete the missing-menu field. One useful full-menu/text acquisition
ends an explicit read instead of spending its remaining budget on fallbacks.
Websites backed by the matching street address rank above unverified brand-name
domains; known directories and identified source publishers retain their roles.

A directory listing does not own every “Menu” or “Order online” link in its DOM.
Follow the matching listing's menu path/record ID, fresh typed menu declarations,
a separately established restaurant website, or an isolated matching business
card. Recommended restaurants, regional category links and upload/edit tools are
excluded. Existing cached menu evidence passes these checks too; inadmissible
cached queue entries cannot spend the supplemental budget. Protected saved copies
are not rewritten to repair ordinary routing evidence.

Location identity precedes menu extraction. Typed restaurant names, numbered
streets, cities, postal codes and declared countries reject a conflicting branch.
A restaurant-endorsed link authorizes reading that source; it does not by itself
confirm branch-specific prices. An observed matching address, single matching
phone, or location-directory menu declaration supplies branch scope. Shared
menus say “Location prices unconfirmed.” Brand IDs never become location IDs.

| Route | Current behavior |
| --- | --- |
| Restaurant-owned pages / Schema.org | Inert Restaurant → Menu → MenuSection → MenuItem JSON-LD, local graph references, explicit offers, sizes, currency, availability and declared dietary/allergen fields. HTML menu records keep the dish beside its own price; ordering forms are unwrapped, controls removed, and nothing is submitted. |
| OpenStreetMap | `website:menu` and `contact:menu` retain the place identity and ODbL evidence. |
| FromTheRestaurant | Recognize the published locator fingerprint and matching `data-lid`; derive that tenant's public `/menu/?lid=…` GET. No session selection, timezone post, account, ordering action or script execution. Ambiguous branch IDs are rejected. |
| GloriaFood / FoodBooking | Literal published `data-glf-cuid`/`data-glf-ruid` button identifiers lead to the public menu page. Never execute the embed. |
| Menumigo / GetMyMenuOnline | Recognized tenant links can use the documented public JSON menu representation. No citywide sweep or invented tenant slug. Contracts are fixture-tested; documentation examples returning 404 are not working-content evidence. |
| Other ordering, hosted-menu and directory pages | Recognize offered Toast, ChowNow, Popmenu, BentoBox, iMenuPro, Menutech, GoTab, Clover, BeerMenus, StreetFoodFinder, Allmenus, MenuPix and Restaurantji links; use supported passive HTML/structured data. Recognition does not imply that a provider's JavaScript-only, unavailable or account-gated menus are extractable. |
| Offered PDFs | Download at most 4 MiB through NetworkGateway. A separate local media process reads embedded text with PdfBox-Android, without enabling AI or downloading a model. Limit reading to six pages and 20,000 characters; scratch streams are bounded to 8 MiB. Ambiguous columns remain readable document text rather than invented dish-price pairs. Scanned image-only menus remain available as original documents; automatic OCR is not part of this menu lane. |

One Menu action opens the restaurant's editions and offered documents. While
only links are available, the first view prioritizes different meals and
services. The other links stay available under “Other published menus”.
Tracking variations share a routing slot. The reader opens the original URL
and preserves branch and service parameters.

For each location, `LocalMenus.merge` first retires older snapshots from the
same source and sales channel. `LocalMenuEditions` then compares the current
editions before applying the storage limits. Mirrors can list the dishes in
different orders or use different capitalization, spacing and decimal precision.
The comparison retains the section, size, currency, description, options,
availability, dietary and allergen details. A highlights shelf or partial menu
can fold into another only when that edition covers all its published details.
Document comparisons preserve line boundaries. Distinct meal names, location
scopes and sales channels stay separate. No prices or ingredients are inferred.

The reader shows the retained edition's own wording and check date. It can
hold up to six additional source links per edition within 8,192 characters.
Links alone never establish that two menus have the same dishes. Saved menus
use the same comparison for display without changing the captured record.

Unchanged useful reads increase their rest from six hours to at most one day for
menu data. Failures use the existing 15-minute-to-one-day backoff. There are no
extra menu health pings. PDF content hashes avoid reparsing unchanged binaries.
Ordinary records retain at most four menus, 160 dishes and a 40,000-character
combined menu budget within the existing bounded discovery store. Saved copies
and native exports retain their captured menu text independently of expiry.
Old saved records may omit the optional `menus` field; nested imported menu data
has strict types, HTTPS source validation and size checks.

HTML/Markdown is processed in memory. Disposable PDF binaries are deleted after
success, failure and cancellation; ordinary startup/cache maintenance removes
abandoned files while protecting active readers. No menu PDF is a saved download
unless the user explicitly saves material through the existing reader. The media
worker has no networking client or remote fallback; it is a separate app process,
not a separate Android permission sandbox. PDF actions, scripts and attachments
are never executed by the text-only extraction path.

Source references: [Schema.org Menu](https://schema.org/Menu),
[Menumigo developer reference](https://menumigo.com/developers),
[GetMyMenuOnline public format](https://getmymenuonline.com/developers),
[OSM menu tag](https://wiki.openstreetmap.org/wiki/Key:website:menu),
[PdfBox-Android source](https://github.com/TomRoush/PdfBox-Android/tree/v2.0.27.0).
PdfBox's full upstream license/notice is bundled in `restaurant-menu-notices`;
unused transitive encryption/signing libraries are excluded.

## Field and identity rules

Typed JSON-LD/microdata describes a particular business or branch. Additional
contact-page facts require matching site identity and reject a conflicting sibling
branch. A single published phone can fill a contact gap; unrelated directory
footers cannot declare business ownership. Explicit owners, operators and founders
retain their role and source. A directory publisher is a separate relationship.

Visit facts include published menu/reservation/ordering/service/calendar links,
cuisine, price range, payment, available services, explicit accessibility features
and dated special hours. Negative accessibility declarations remain negative;
absence never means accessible. General hours, special hours, event occurrences
and registration availability remain different facts. Public institutional event
audiences are retained in descriptions rather than implying public admission.

The existing merger normalizes compatible business names, addresses and phones,
with explicit branch/suite conflicts kept separate. Strong address/phone evidence
can correct a coarse map pin. Source evidence retains values, source URLs, retrieval
time and kind; field diversity prevents many later copies of one name from evicting
a useful menu or accessibility observation. Reading several copies of the same
upstream data does not establish independent confirmation.

AllThePlaces records preserve spider, stable branch reference, brand identifier
when supplied, CC0 attribution and upstream source URI. A brand identifier never
becomes a physical-branch identity. Geographic filtering happens locally; branch
data elsewhere in a brand file is not stored in the selected region's graph.

## Calendar adapters

| Family | Discovery and extraction |
| --- | --- |
| Generic ICS | Offered calendar/feed links; existing bounded recurrence, exceptions, timezone and cancellation parsing. |
| JSON-LD, microdata, h-event | Typed occurrence dates and actual venue/location facts. Publication dates cannot become occurrence dates. |
| RSS / Atom | Feed entries lead to actual announcement pages. Ordinary publication dates do not become events. |
| The Events Calendar | Existing detected WordPress public event JSON route. |
| Localist | Recognized generator/application metadata, script hosts or advertised API links; institution `/api/2/events`, selected dates, 50 entries per page and at most two pages. Stable instance IDs preserve distinct occurrences. |
| Trumba / 25Live Publisher | Recognized embed host and literal advertised calendar web name; published ICS, bounded selected date range. No embed code executes. |
| Events Manager | Recognized installed plugin script path leads to its conventional public ICS export. |

Range-limited routes record the window they read, so switching from a week to a
month does not reuse incomplete coverage as a completed search. Failure cooldowns
still apply. Structurally valid empty calendars can be healthy without inventing
events. Rolling feed disappearance never implies cancellation. Partial-page limits
are reported in Source details, and the original listing remains available.

Occurrence reconciliation applies to both incoming and already cached events.
Candidate keys include normalized title/date and specific event links; the merge
still requires matching occurrence and venue evidence. A shared specific event
link, matching wall clock and a calendar observation can reconcile a publisher's
conflicting timezone declarations. A shared feed or an approximate one-hour gap
cannot. Different dates, performances and venues remain distinct. A suffix naming
the occurrence's year does not create a second event. Other source links and field
evidence remain attached to the merged card.

For matching occurrences, the newest stated update time wins; retrieval time is
used when a source omits an update date. Sequence numbers only override freshness
within the same explicit source-occurrence identity. An open event sheet follows
updated records. Complete matching text can fill a newer listing's truncated
excerpt. Reconciliation does not renew cache expiry or rewrite protected saved
snapshots. A listing without a public update date cannot prove when its publisher
last edited it.

## Rest, storage and protection

Observed field capability and a timestamp-independent payload fingerprint are
cached per source. Independent unchanged observations double a six-hour rest toward
seven days; changed content resets that stability. Failures back off from 15 minutes
toward 24 hours. Explicit refresh can retry sooner. This learns from useful reads
and does not add health pings.
Event searches instead start with a 30-minute source rest, capped at six hours;
changed venue, price, registration and occurrence details reset that stability.

| Cache | Normal rest / expiry |
| --- | --- |
| AllThePlaces run and bounded catalog | One day |
| Selected brand/region slice marker | Seven days; failed slice one hour |
| Initial index hits / extra field query | 30 minutes / six hours |
| Verified public account | Six hours; failures two to 30 minutes |
| Per-source yield history | 14 days |
| Ordinary graph / source queue | Existing 30-day expiry, record and byte ceilings |

Graph payloads remain capped at 32 MiB, auxiliary cache payloads at 8 MiB with 256
entries, and source queues at 768 entries. Protected saved copies are independent.
Visit details use existing field evidence, so older native exports remain readable
and newly saved copies retain the extra facts without a new export schema. Database
upgrade 5 requeues successful pages for the improved parser on the next explicit
search, retaining failed-source cooldowns and saved snapshots.

Every app request uses NetworkGateway, including redirect/filter checks. Regional
lookups, public index queries and AllThePlaces requests use Tor and fail closed.
Publisher reads follow the selected content connection. HTML is washed to inert
Markdown in memory; typed facts and bounded source hints survive. No page script,
widget, browser session, temporary HTML/Markdown file or unseen link-clicking engine
is introduced.

## Further source families

The supplied research is a collection map rather than a claim of implemented
coverage. Public offered feeds/pages from libraries, chambers, religious/community
groups and municipal calendars can already enter generic extraction. The following
remain candidates for explicit adapters or regional data packs:

- AllThePlaces regional extracts and additional store-locator formats; scoped
  Wikidata identity enrichment and specialist place datasets.
- Library and recreation catalogs, OpenActive, OpenAgenda, Gancio/Mobilizon and
  additional published-calendar families.
- Municipal GIS, licenses/inspection records, meeting agendas and permitted events,
  retaining storefront versus legal-address and application versus approval roles.
- Additional newsletter, product and temporary-notice publishers. The current
  [announcement parser](../core/src/main/kotlin/app/antisocial/core/LocalAnnouncements.kt)
  already reads explicit dates from identified local publishers' public posts.
  Its [Android flyer reader](../app/src/main/kotlin/app/antisocial/android/LocalAnnouncementReader.kt)
  performs bounded English OCR after initial results, without enabling AI.
  Missing dates, times or qualified venues remain under Possible events; image
  evidence retains its source region. See [current limits](CAPABILITIES.md).
  Product stock inference and arbitrary prose interpretation are not claimed.

Additional endpoints should earn a place through useful public data and bounded
retrieval, then reuse the same field evidence, branch matching, deferred traffic,
cache and failure-isolation rules.

## Sources

- [AllThePlaces](https://alltheplaces.xyz/), [data format](https://github.com/alltheplaces/alltheplaces/blob/master/DATA_FORMAT.md), [published-run approach](https://github.com/alltheplaces/alltheplaces/blob/master/docs/WEEKLY_RUN.md).
- [Schema.org LocalBusiness](https://schema.org/LocalBusiness).
- [Localist API](https://developer.localist.com/doc/api).
- [Trumba published feeds](https://www.trumba.com/help/api/customfeedurls), [25Live Publisher](https://25livepub.collegenet.com/help/api/customfeedurls).
- [Events Manager iCalendar feeds](https://wp-events-plugin.com/documentation/event-ical-feeds/).

## Observation order and visit lifetime (0.38.142)

The row clock controls cache retention. A competing business value uses the
authority and observation time of evidence for that exact field and value.
Coordinates keep their existing directory preference. Where neither value has
field evidence, the old row-time fallback remains. The bounded evidence list
reserves space for selected facts and conflicting visit declarations. A late
menu can add dishes without changing the date on previously observed hours.
The three enrichment paths pass the captured owner to the route history so a
copied contact field does not become a capability of the menu source.

A combined Yelp listing carries the rating and count together. It records the
origin and observation time separately when the score or weekly schedule came
from another response. Older saved listings retain only the timestamps that
were recorded at the time. No network lookup is needed to open a saved copy.

A branch owns the optional inspection result through a menu or channel detour.
Changing branch or agency ID starts a new visit. Automatic menu and profile
work ends on stop or dismissal. Concurrent viewers of one announcement can
share one bounded check. The final viewer releases it, and clearing the cache
revokes pending checks and search receipts before removing their rows.

The opt-in gallery test distinguishes its ordinary first-card journey from
a specific target supplied privately in `antisocialGalleryTarget`. Supply a
business with name and full address, optionally a point. The test compares the
result to the target without giving that data to search. A sibling location
without that address cannot satisfy this check. The opt-in shop visit records
the number of selected accounts with readable posts and requires at least one.
Neither test estimates coverage across the wider population.
