# Working on anti social

| Task | Start here |
| --- | --- |
| Use the app or find a setting | [Reader guide](READER_GUIDE.md) and [capabilities](CAPABILITIES.md) |
| Build, test, or open the laptop preview | [Build and test guide](BUILDING.md) |
| Trace a request through Tor, routing, and the reader | [Architecture](ARCHITECTURE.md) and [hardening](HARDENING.md) |
| Investigate a duplicate or a missing edition | [Attachment collections](ATTACHMENT_COLLECTIONS.md), [video grouping](VIDEO_FOOTAGE.md), and [feed performance](FEED_PERFORMANCE.md) |
| Debug a slow, incomplete, or irrelevant search | [Search interpretation](SEARCH_INTERPRETATION.md), [search scheduling](SEARCH_SCHEDULING.md), and [local discovery routing](LOCAL_DISCOVERY_ROUTING.md) |
| Review a result or prepare a release | [Reviewing](REVIEWING.md), [release qualification](RELEASE_QUALIFICATION.md), and [publishing](PUBLISHING.md) |

## Source tree

- [Android app](../app/) holds the native screens, local stores, services, and Android instrumentation.
- [Core](../core/) holds shared Kotlin behavior and JVM tests, including the gateway, source routing, and post collection.
- [Native](../native/) holds native readers, protection and inference integration. [Scripts](../scripts/) contains the build, preview, and release entrypoints.
- [Agent instructions](../AGENTS.md) cover project boundaries, test requirements, and private evidence.

## Topics

**Following and Library.** [Feed refresh](FEED_REFRESH.md), [revalidation](FEED_REVALIDATION.md),
[historical coverage](FEED_COVERAGE.md), and [continuation pauses](CONTINUATION_PAUSES.md).
See [media collections](MEDIA_COLLECTIONS.md), [card status and Library](CARD_STATUS_AND_LIBRARY.md),
[reader polish](PRODUCT_POLISH.md), and [backup and portability](PORTABILITY.md).

**People, places, and events.** [Account linkage](ACCOUNT_LINKAGE.md),
[cached account discovery](CACHED_ACCOUNT_DISCOVERY.md), [related-account discovery](ADJACENT_DISCOVERY.md),
and [profile history](PROFILE_HISTORY.md). See [local opportunities](LOCAL_OPPORTUNITIES.md)
and [business and social connections](BUSINESS_SOCIAL_BRIDGES.md).

**Reading links and following evidence.** [Web reading](WEB_READING.md),
[article validation](ARTICLE_VALIDATION.md), [article source research](ARTICLE_ROUTE_RESEARCH.md),
[scientific full text](SCIENTIFIC_FULL_TEXT.md), and [signal discovery](SIGNAL_DISCOVERY.md).

**Routing and publishers.** [December live checks](ROUTING_CHECK_2026_12.md), [source inventory](DISCOVERY_SOURCES.md), [route scheduling](ROUTE_SCHEDULING.md),
[latency observations](ROUTE_LATENCY.md), [routing and refresh maintenance](ROUTING_OPTIMIZATION.md),
and [source privacy](SOURCE_PRIVACY_REVISION.md).
Platform notes cover [Instagram previews](INSTAGRAM_PUBLIC_PREVIEWS.md),
[paging](INSTAGRAM_PUBLIC_PAGING.md), [comments](INSTAGRAM_PUBLIC_COMMENTS.md), and
[query recovery](INSTAGRAM_QUERY_RECOVERY.md), [Threads reading](THREADS_PUBLIC_READER.md)
and [search](THREADS_PUBLIC_SEARCH.md), [Substack](SUBSTACK_SOURCES.md),
[X profile fallback](X_PROFILE_FALLBACK.md), and [YouTube recovery](YOUTUBE_RECOVERY.md).

**Context and media inspection.** [Context](CONTEXT.md), [media information](MEDIA_INFO.md),
[AI implementation](AI_FOUNDATION.md), [local runtime delivery](LOCAL_RUNTIME_DELIVERY.md),
[Context evaluation](CONTEXT_EVALUATION.md), and [the AI implementation ledger](AI_FOUNDATION_LEDGER.md).

## Past work and verification

Use the [release qualification](RELEASE_QUALIFICATION.md) for the exact version under review.
The [startup](STARTUP_QUALIFICATION.md) and [public preview](PUBLIC_PREVIEW_QUALIFICATION.md)
records cover those specific journeys. The [development history](DEVELOPMENT_HISTORY.md)
and [validation log](../VALIDATION.md) retain earlier decisions, experiments, and results.

The [build guide](BUILDING.md) identifies where generated outputs go. The
[publishing guide](PUBLISHING.md) connects each package to its source and verification record.
