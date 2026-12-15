# Public reader checks, 14 December 2026

The first run used revision `d962b7d`. One public target per platform went through
the native filter and `NetworkGateway` with accountless original fallback enabled.
Each target started with a cold route history. These are observations from one
connection. They measure whether the reader acquired usable content for those
targets. They cannot establish global uptime, exhaustive history, or phone latency.

## What worked

19 of 21 social feed heads returned dated root posts. The winning reader on each
target is shown below. A win says nothing about the other routes in the pool.

| Reader | Targets that returned dated posts |
| --- | --- |
| RSSHub | Mastodon, Threads, TikTok, Pinterest, LinkedIn, Tieba, Lemmy, Misskey |
| RSS-Bridge | Telegram, Instagram, GETTR, Gab |
| Other alternate readers | Bluesky via FxEmbed, X via Sotwe, Tumblr via Priviblur, Reddit via Redlib |
| Original sources | Facebook, iFunny, Pixelfed |
| No qualifying head | Snapchat changed its page format. Truth Social returned 403. |

A second cold pass with the changes returned dated roots on 20 of the same
21 targets. Truth Social still returned 403. Snapchat needed one request.
Reddit used six request starts in 2.16 s compared with 17 in 6.00 s on the first
run. The YouTube playback probe selected the new alternate in 1.90 s compared
with an original in 9.30 s previously. This measured playlist acquisition,
before the Android playback correction below. On the same 19 successful target
pairs median acquisition went from 3.64 to 2.36 s while request starts rose
from 105 to 116. Those timings include upstream variance.
Tumblr took 16.59 s and Tieba took 14.62 s on the second run even though both
succeeded. Tieba used its original client that time.

Outside that sample an explicit publisher feed returned ten entries and a Substack
feed returned twenty. Truth Social archive recovery returned 100 historical
entries and correctly counted zero toward a fresh feed check.

## Changes and their evidence

* **Snapchat.** Two public profiles had lost the older page payload. The same
  HTML carried a [ProfilePage](https://schema.org/ProfilePage) and top-level
  [VideoObject](https://schema.org/VideoObject) records. The reader now checks
  the requested profile, landing address, creator, post ID, timestamp and media
  host. It ignores embedded lists and keeps the legacy path. The profiles yielded
  seven and 29 dated highlights. Two individual links resolved to their exact
  stories. DNS initially failed for the media host. A repeat returned recognizable
  video bytes for the first highlight on both profiles and both selected posts.
  The newest highlights were months old on one account and over a year old on
  the other. They are labeled as a limited snapshot. Page titles stay separate
  from captions. No extra profile request or page script execution is needed.
* **Reddit.** Both `redlib.utilibre.org` and `redlib.hbubli.cc` recovered the same
  24 canonical posts for one community. Both read another community and returned
  public search results. The first also supplied a continuation yielding 24
  additional posts with no overlap. One early attempt on the second timed out.
  Its sampled feed lacked a cursor. Neither observation establishes exhaustion.
* **YouTube.** `yt.chocolatemoo53.com` returned both requested IDs, passed stream
  playlist recognition on both, supplied 60 dated channel entries, 20 search results and
  17 comments. The first Android player test failed with original fallback off.
  The master playlist sent both audio and video to the disabled original.
  The reader now requests [Invidious-hosted renditions](https://github.com/iv-org/invidious/blob/master/src/invidious/routes/api/manifest.cr)
  for plain same-origin HLS variant URLs. It leaves signed queries, other hosts
  and Piped links intact. Two follow-up segment reads returned media bytes.
  The existing short playlist sample can reject a visible original-site reference
  before declaring a winner. Later requests still pass through the gateway.
  The playback planner now shares the ordinary reader's source ordering
  and respects metadata cooldowns. Its limit remains five alternates, two at a
  time, before an allowed original. A fifth eligible source can cost a third
  batch during a total outage. The YouTube audit now loads the supplemental
  pathways used by the app.

The three servers join the supplemental catalog with unknown health. Their initial
priority breaks cold ties. The 73 Darwin donor entries, network permissions,
Tor policy, archive boundaries and selected search provider remain unchanged.

## How much redundancy is real?

The [LibRedirect catalog](https://github.com/libredirect/instances/blob/main/data.json),
[Invidious list](https://docs.invidious.io/instances/) and
[Redlib inventory](https://github.com/redlib-org/redlib-instances/blob/main/instances.json)
supplied candidate addresses. Several hosts operate the same software and depend
on the same upstream service. Count working methods separately from hostnames.

* At least one other bundled RSSHub server returned dated posts for five of
  the eight winning targets. The sampled backups failed for TikTok, Tieba and
  LinkedIn. Original LinkedIn pages independently yielded eight and four dated
  posts for two companies. The TikTok embed yielded nine undated previews.
  Two creator pages lacked publication dates. Keep those out of catch-up.
* Of 16 additional hosts in the [RSSHub directory mirror](https://rsshub-docs-mirror.github.io/guide/instances),
  two returned dated posts for the first TikTok account. Neither repeated that
  result for the second. One also returned LinkedIn, Lemmy and Pinterest data
  but timed out on five other targets. Leave it on the research list.
* Fourteen additional [RSS-Bridge hosts](https://rss-bridge.github.io/rss-bridge/General/Public_Hosts.html)
  failed the selected Instagram or Facebook controls. Two additional Binternet
  addresses supplied no usable Pinterest search. None of 14 additional
  [Piped API instances](https://github.com/TeamPiped/documentation/blob/main/content/docs/public-instances/index.md)
  supplied the requested video on this connection. Keep TLS, redirect, identity
  and XML checks intact.

In a separate six-target run, second reads used the learned route and existing
connections, without a stored feed frontier. Reddit, TikTok, Snapchat and
Pinterest each took one request start and 141–295 ms. Tumblr took two starts
and 2.01 s. Tieba changed readers and took 14.62 s. Reusing a route helps most
when the upstream stays healthy.

## Other routes

The Android API 35 fixture returned both Snapchat snapshots, both Reddit
communities, the exact YouTube post and its channel. For a single site-wide
search control, TikTok delivered 27 posts. Instagram delivered 38 profiles
and zero posts. X delivered zero posts. Those search results remain a gap even
when direct profile reading works.

The fixture got ten publisher links through the selected index
using embedded Tor. These were discovery leads only. Two protected regional
directory reads failed. An isolated diagnostic reproduced a 200 HTML response
containing a database runtime error at Private.coffee and a 24-second timeout at
the other [Overpass endpoint](https://wiki.openstreetmap.org/wiki/Overpass_API#Public_Overpass_API_instances).
The app rejected the error page and did not use a direct connection.

The Android graph controls returned 30 Bluesky observations and one Mastodon
feature. The X following request returned 404 despite its presence in
[FxEmbed's specification](https://github.com/FxEmbed/FxEmbed/blob/main/docs/specs/fxtwitter-openapi.json).
The Reddit graph session completed with zero cards. Substack identity passed.
The YouTube and SoundCloud bridge test timed out once and passed on repeat.

The article check recovered 70,599 characters from a matching public paper
through OpenAlex and PubMed Central. The NPR text index returned 403. Success on
one paper says little about an unrelated site.

## Rechecking

Use `scripts/gradle.sh` with `:core:routeLatencyAudit` and explicit public controls
as in [route latency](ROUTE_LATENCY.md). Inspect the dated root count, final
source, request starts and continuation per target. For YouTube use
`:core:youtubeAudit -PantisocialYouTubeAuditMode=live` with a new external
`antisocialYouTubeEvidence` directory. Compare stream proof separately from
metadata. The channel and search cases in that audit explicitly test the original.

On a disposable Android fixture, `ReaderRoutingLiveTest` accepts a small JSON
array of public controls through `antisocialPublicControls` when both existing
opt-in flags are set. Instrumentation arguments can appear in logs. Keep private
queries out of them. Inspect each row of the private report, including empty
results, errors, requested identity and source. The test runner can exit
successfully after recording a failed live read. Keep raw captures, signed
URLs, device state and local queries outside the repository.
