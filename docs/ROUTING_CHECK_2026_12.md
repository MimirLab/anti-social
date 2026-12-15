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
on the trial server later excluded from playback. On the same 19 successful target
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
  17 comments. Both Android playback tests failed with original access disabled.
  The default playlist sent audio and video to the disabled original. The
  [hosted rendition option](https://github.com/iv-org/invidious/blob/master/src/invidious/routes/api/manifest.cr)
  returned recognizable segment prefixes in two checks. Media3 then reported
  transport stream parsing errors. The candidate catalog entry therefore excludes
  playback and media health probes, even with previously learned positive health.
  Posts still use their canonical video identities and the existing playback
  pool. No extra playback attempt is added. The existing short playlist check
  can now reject visible blocked HLS references before declaring a winner.
  Later requests still pass through the gateway. The YouTube audit uses the
  app's supplemental sources as well as the donor pool.

The three servers join the supplemental catalog with unknown health. Their initial
priority breaks cold ties. The 73 Darwin donor entries, network permissions,
Tor policy, archive boundaries and selected search provider remain unchanged.

## How much redundancy is real?

The 181 supplemental registrations use 49 distinct root URLs across platforms
and capabilities. Of those entries, 75 use RSSHub and 62 use RSS-Bridge across
13 roots in total. These two families won 12 of the first 19 successful reads.
One RSSHub root won four targets in the second cold run. Availability on one
host can therefore affect several platforms at once. Only six of the 20
successful second-run reads advertised a continuation. A feed head alone does
not tell us how much older material can be reached.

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

## Android search and direct reads

The API 35 emulator returned both Snapchat snapshots, both Reddit communities,
the exact YouTube post and its channel. On the final build Snapchat initially
failed DNS resolution, then delivered seven and 29 highlights on repeat.
For one site-wide search, TikTok delivered 27, 43 and 30 dated posts across
three runs. Instagram delivered 38, 24 and 38 profiles with zero posts. X
returned no posts and reported a rate limit on the final run. A failed search
can coexist with a working profile reader.

An earlier Android candidate also ran a separate discovery experiment using
a public space agency as the subject. The selected publisher index over Tor
returned ten Instagram post links in 4.78 seconds with a post path constraint.
A broad X domain query returned zero status links among ten results. Adding
a status path constraint yielded eight status links among ten in 3.19 seconds.
The first three post URLs per platform were passed separately to the native
reader. All six returned dated, non-preview posts matching the requested URLs.
This small sample tests retrieval. It does not establish search relevance,
full coverage or a time to first card. It used more specific query terms.
The app does not automatically switch search providers or run this additional
search. The index timings start after Tor is ready and exclude opening posts.

[PublicSearchAdapter](../core/src/main/kotlin/app/antisocial/core/PublicSearchAdapter.kt)
already requests Instagram post and reel paths. The ordinary X query uses a
domain restriction. In this Darwin configuration the social index has two
LibreY hosts. [LocalWebDiscovery](../core/src/main/kotlin/app/antisocial/core/LocalWebDiscovery.kt)
can also use seven 4get hosts and a structured LibreY response. It shares three
attempts across all these choices. Nine registered endpoints do not imply nine
independent, working sources. The control records the returned links and time,
so it cannot identify the winning server.

The signed build repeated the experiment with the same one-word topic as
the social search. The publisher index returned ten Instagram post links in
3.48 seconds. The broad X query failed with no usable links. Restricting X
to status pages returned nine direct post links among ten results in 5.06
seconds. The first three post URLs on each platform again opened as exact,
dated records. Instagram used the original reader and X used VxTwitter. Across
both experiments those 12 successful opens represented ten distinct posts.
Some were months old. These were separate, manually chained controls with
original fallback allowed. The results say nothing about how quickly the
ordinary search UI would present them.

For a follow-up, record which endpoint supplied each link and measure time
to a relevant card including Tor startup. Test substituting one failed lookup
within the existing search budget before adding work. Respect the selected provider, refusal and cancellation. Keep
profile hits visible and require a matching post ID and date before using a
link as a post. A publisher index cannot establish subscription freshness.

## Local discovery, related accounts and articles

A separate local search returned ten publisher links through the selected
index using embedded Tor. These were discovery leads only. Two protected regional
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

## Android playback and regression evidence

On the signed 0.38.124 preview at `fb39cd2`, the full JVM run passed 2,972
tests with seven skipped. The focused Android regression run passed 26 with
one skipped. Both runs had zero failures. Live network checks are separate.

Opening the public control through the ordinary Android YouTube link and
tapping Play produced moving video, H.264 decoding and an active audio
track in the app process. The emulator did not output sound to speakers.
The separate test requiring a single downloadable file with both tracks
failed on 0.38.123 and twice on 0.38.124 for the same video. One further
attempt was interrupted by the test emulator closing. A working player does
not establish that a combined file can be downloaded. The new Invidious host
stays excluded from playback.

The signed APK grew by 828 bytes versus 0.38.123. The signing certificate
matched and all 33 native libraries were byte-identical. The matching source
archive contained the 1,572 tracked files and the same 15 upstream archives.
The checks were run on a workstation and disposable emulator. This pass did
not benchmark a physical phone or compare against native platform apps.

## Rechecking

Run `python3 scripts/build_public_pathways.py --check` before regenerating
the catalog. The previous generator would have dropped two existing routes
and the three new hosts. The corrected generator reproduces all 181 scoped
entries, including the YouTube playback restriction. The check also rejects
a changed restriction without overwriting the file. The generator and report
update follow the signed preview and do not alter its runtime asset.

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
