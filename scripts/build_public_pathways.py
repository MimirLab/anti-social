#!/usr/bin/env python3
"""Rebuild the separately reviewed runtime pool. Does not read Darwin state or fetch URLs.

Primary contracts and rejected/gated leads live in source-discovery.json. A bundled
candidate starts UNKNOWN; only a matching content read can establish health.
"""
import argparse
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCES = []


def add(platform, frontend, root, role="ALTERNATE", scope="static", priority=0,
        fallback=True, references=(), note="", media_enabled=True):
    playback = {} if media_enabled else {"mediaEnabled": False}
    SOURCES.append(dict(platform=platform, frontend=frontend, root=root, **playback, role=role,
                        scope=scope, priority=priority, fallbackOnly=fallback,
                        enabled=True, initialHealth="UNKNOWN",
                        sourceReferences=list(references), limitations=note))


add("instagram", "instagram-public-graphql", "https://www.instagram.com", "ORIGINAL", priority=-5,
    references=("https://github.com/vvzvlad/research-mcp/blob/main/src/providers/instagram.py",
                "https://github.com/FxEmbed/FxEmbed/tree/main/packages",),
    note="Anonymous public profile-grid pagination, selected public post/media queries and recent public comment pagination. Comment replies can remain incomplete. Grid previews omit dates and cannot certify feed freshness. No account, cookies, global search or follower-graph claim. Source login gates and quotas remain failures; protocol identifiers can change.")

FX = ("https://docs.fxembed.com/api/", "https://github.com/FxEmbed/FxEmbed")
for platform, root in (("twitter", "https://api.fxtwitter.com"), ("bluesky", "https://api.fxbsky.app")):
    add(platform, "fxembed-api", root, priority=-8, fallback=False, references=FX)
add("twitter", "fxembed-api", "https://api.fixupx.com", priority=8, references=FX,
    note="Documented FxEmbed alias; shares its backend and is not an independent copy. Separate connection health remains unknown.")
for platform, root in (("twitter", "https://fxtwitter.com"), ("twitter", "https://fixupx.com"),
                       ("bluesky", "https://fxbsky.app")):
    add(platform, "fxembed-rss", root, references=FX, note="Public profile feeds; shared FxEmbed upstream, not independent data.")
add("twitter", "vxembed-api", "https://api.vxtwitter.com", references=("https://github.com/dylanpdx/BetterTwitFix",), note="Individual posts only.")
add("instagram", "anonimogram-api", "https://api.anonimogram.com", priority=7,
    references=("https://anonimogram.com/", "https://anonimogram.com/about"),
    note="Public profile metadata and on-demand caption/preview snapshots. Current posts omit dates; video rows can contain only JPEG posters. No feed freshness, global search, exact-post or full-video claim. Anonymous lookup quotas apply; no login token, cookie or rotating quota identity.")
add("twitter", "sotwe-api", "https://www.sotwe.com", priority=-4, fallback=False,
    references=("https://www.sotwe.com/NASA", "https://github.com/DIYgod/RSSHub/tree/master/lib/routes/sotwe"), note="Public user JSON; undocumented and source dependent.")
add("tumblr", "tumblr-legacy", "https://www.tumblr.com", "ORIGINAL", priority=-6,
    references=("https://www.tumblr.com/docs/api/v1",), note="No-key public blog read API; actual selected blog subdomain.")
for platform, frontend, root, refs in (
    ("lemmy", "lemmy-rss", "https://lemmy.world", ("https://github.com/LemmyNet/lemmy",)),
    ("misskey", "misskey-rss", "https://misskey.io", ("https://github.com/misskey-dev/misskey",)),
    ("misskey", "misskey-atom", "https://misskey.io", ("https://github.com/misskey-dev/misskey",)),
    ("misskey", "misskey-discussion", "https://misskey.io", ("https://github.com/misskey-dev/misskey",)),
    ("pixelfed", "pixelfed-public-api", "https://pixelfed.social", ("https://github.com/pixelfed/pixelfed",)),
    ("pixelfed", "pixelfed-activitypub", "https://pixelfed.social", ("https://github.com/pixelfed/pixelfed",)),
    ("pixelfed", "pixelfed-public-comments", "https://pixelfed.social", ("https://github.com/pixelfed/pixelfed",)),
):
    add(platform, frontend, root, "ORIGINAL", "selected-origin", priority=-4,
        references=refs, note="Uses only the selected federated server. Instance IDs are never interchangeable mirrors.")
add("pinterest", "pinterest-widgets", "https://widgets.pinterest.com", "ORIGINAL", priority=-7,
    references=("https://gist.github.com/kentbrew/8744482", "https://help.pinterest.com/en/business/article/build-a-website-widget"),
    note="Profiles, boards and selected pins; no publication dates, so no chronological subscription refresh.")
add("threads", "fxthreads-json", "https://fx.akitsuki.me", references=("https://github.com/AkitsukiNagi/FxThreads",), note="Individual posts only; instance-dependent, example returned 404.")
add("instagram", "oginstagram-activity", "https://oginstagram.com", priority=-6, fallback=False, references=("https://github.com/seirenkr/OGInstagram",), note="Selected HTML identity plus advertised same-origin ActivityStreams Note; two requests at most.")
add("tiktok", "tiktok-creator-embed", "https://www.tiktok.com", "ORIGINAL", priority=-5,
    references=("https://developers.tiktok.com/doc/embed-creator-profiles/",), note="One public creator document; undated cards are on-demand only, never feed refresh proof.")
add("tiktok", "tikwm", "https://www.tikwm.com", priority=-6, fallback=False, references=("https://www.tikwm.com/",), note="Individual public posts only; profile API returned 403. Honors quota backoff.")
for frontend in ("tikwm-search", "tikwm-photo-search"):
    add("tiktok", frontend, "https://www.tikwm.com", priority=-6, fallback=False, references=("https://www.tikwm.com/",), note="Public keyword search with query-bound cursors; separate photo/video route health. Source-selected results, locally chronological. Challenges and quotas remain failures.")
add("tiktok", "tikwm-comments", "https://www.tikwm.com", priority=-6, fallback=False,
    references=("https://github.com/AndreyQq/Tiktok-Video-No-Watermark",), note="On-demand public comments for an exact post; separate from the post reader. No unverified nested-reply or popularity-order claim.")
add("snapchat", "snapchat-embed", "https://www.snapchat.com", "ORIGINAL", priority=-4,
    references=("https://developers.snap.com/embed",), note="Exact public Spotlight post embed; not private snaps or accounts.")
add("telegram", "telegram-rss", "https://tg.i-c-a.su", references=("https://github.com/xtrime-ru/TelegramRSS",), note="Independent public channel relay; observed 429, normal Retry-After/backoff applies.")
add("baiduTieba", "tieba-client", "https://tieba.baidu.com", "ORIGINAL", priority=-4,
    references=("https://github.com/n0099/tbclient.protobuf", "https://github.com/Starry-OvO/aiotieba"), note="Public client endpoints only; no user session, BDUSS or persistent device identifier.")
add("reddit", "arctic-shift", "https://arctic-shift.photon-reddit.com", "CACHE",
    references=("https://github.com/ArthurHeitmann/arctic_shift",), note="Historical recovery only, after live routes. Never confirms subscription freshness or trains heartbeat winners.")
add("reddit", "arctic-shift-comments", "https://arctic-shift.photon-reddit.com", "CACHE",
    references=("https://github.com/ArthurHeitmann/arctic_shift",), note="On-demand historical thread recovery, separate from the one-request post reader. No original popularity-order claim.")
add("truthsocial", "truth-archive-rss", "https://www.trumpstruth.org", "CACHE",
    references=("https://www.trumpstruth.org/",), note="Only realDonaldTrump, the archive's public recent 100-item RSS snapshot. No invented capture date or feed freshness.")

# The two deployments expose dated RSS windows with a Min-Id cursor.
for root in ("https://nitter.meowing.monster", "https://nitter.mie.foundation"):
    add("twitter", "nitter", root, priority=-1, fallback=False,
        references=("https://codeberg.org/mv12star/shitter/raw/branch/master/instances.json",),
        note="Shitter/Nitter-compatible public deployment. October 24 checks qualified two dated NASA HTML windows. Corrected October 25 production-Gateway checks read two dated 20-post NASA RSS windows with no overlap through the published Min-Id cursor. Legacy own-host HTTP rendering references are normalized only inside the admitted HTTPS feed; no HTTP request is allowed. Other targets and live Tor are unverified. Starts UNKNOWN; normal content checks and backoff apply.")
add("twitter", "nitter", "https://teapawt.net", priority=1,
    references=("https://teapawt.net/",),
    note="Operator-published Nitter-compatible deployment. October 25 direct production-Gateway checks read dated NASA and WhiteHouse RSS heads and two HTML windows per account, with older posts in the second window. Advertised RSS Min-Id requests repeated the head; they do not establish RSS history. Existing bounded catch-up can recover through the native timeline. Operator aliases share this entry rather than counting as independent providers. Other operations, live Tor and phone performance are unverified. Starts UNKNOWN; normal target validation, backoff and source budgets apply.")

LIBREDIRECT = "https://raw.githubusercontent.com/libredirect/instances/main/data.json"


def candidate(platform, frontend, root):
    add(platform, frontend, root, priority=9,
        references=(LIBREDIRECT,),
        note="Maintainer-listed public deployment of an existing Darwin reader format. Sample was unavailable, blocked, timed out or target-missing on the audit connection. Candidate only; normal failure backoff and TLS checks apply.")

candidate("instagram", "kittygram", "https://gram.utilibre.org")
candidate("pinterest", "painterest", "https://pain.thirtysix.pw")
candidate("pinterest", "painterest", "https://pin.dc09.ru")
candidate("pinterest", "painterest", "https://painterest.franklyflawless.org")

# Keep the qualified readers ahead of the remaining unproven Reddit candidates.
add("youtube", "invidious", "https://yt.chocolatemoo53.com", priority=-6, fallback=False, media_enabled=False,
    references=("https://docs.invidious.io/instances/",
                LIBREDIRECT),
    note="Two exact video pages, a channel, a comment page and a search checked. Video playback excluded. The default playlist links to the original site and the hosted variant failed Android decoding.")
add("reddit", "redlib", "https://redlib.utilibre.org", priority=-6, fallback=False,
    references=("https://github.com/redlib-org/redlib-instances/blob/main/instances.json",
                LIBREDIRECT),
    note="Two public communities and a search checked. A continuation delivered additional posts on one community. Pinned posts can precede newer posts.")
add("reddit", "redlib", "https://redlib.hbubli.cc", priority=-3, fallback=False,
    references=("https://github.com/redlib-org/redlib-instances/blob/main/instances.json",
                LIBREDIRECT),
    note="Two public communities and a search checked. The sampled feeds had no continuation. A feed head cannot establish complete history.")
candidate("reddit", "redlib", "https://redlib.cow.rip")
candidate("reddit", "redlib", "https://redlib.reallyaweso.me")

# Only hosts which served valid TLS and advertised these bridge forms in this
# audit. A listed bridge still has to return correctly scoped dated content.
BRIDGE_PLATFORMS = ("twitter", "bluesky", "reddit", "instagram", "facebook", "pinterest", "telegram", "tiktok", "gettr", "gab", "mastodon")
BRIDGE_HOSTS = {
    "https://rss-bridge.org/bridge01": BRIDGE_PLATFORMS,
    "https://rss-bridge.lewd.tech": BRIDGE_PLATFORMS,
    "https://wtf.roflcopter.fr/rss-bridge": BRIDGE_PLATFORMS,
    "https://rss-bridge.ggc-project.de": BRIDGE_PLATFORMS,
    "https://rss.bloat.cat": BRIDGE_PLATFORMS,
    "https://ololbu.ru/rss-bridge": ("twitter", "reddit", "telegram"),
    "https://feed.eugene2molotov.ru": ("instagram", "telegram"),
    "https://rb.ash.fail": ("mastodon", "telegram"),
}
PROVEN_FEEDS = {
    ("telegram", "https://rss-bridge.org/bridge01"),
    ("bluesky", "https://wtf.roflcopter.fr/rss-bridge"),
    ("instagram", "https://rss.bloat.cat"),
    ("gettr", "https://rss.bloat.cat"),
    ("gab", "https://rss-bridge.lewd.tech"),
    ("mastodon", "https://wtf.roflcopter.fr/rss-bridge"),
}
for host, platforms in BRIDGE_HOSTS.items():
    for platform in platforms:
        tested=(platform,host) in PROVEN_FEEDS
        add(platform, "rss-bridge", host, priority=-3 if tested else 5, fallback=not tested,
            references=("https://rss-bridge.github.io/rss-bridge/General/Public_Hosts.html", "https://github.com/RSS-Bridge/rss-bridge/tree/master/bridges"),
            note="Public feed renderer; operator may require upstream credentials or disable a bridge. No user credential or fee. Host availability does not prove this platform works.")
for host in ("https://rsshub.rssforever.com", "https://rsshub.woodland.cafe", "https://rsshub.ktachibana.party", "https://rss.noleron.com", "https://rsshub.app"):
    for platform in ("twitter", "bluesky", "tumblr", "instagram", "pinterest", "threads", "linkedin", "tiktok", "gettr", "gab", "telegram", "mastodon", "lemmy", "misskey", "baiduTieba"):
        tested=(platform,host) in {("threads","https://rsshub.ktachibana.party"),("lemmy","https://rsshub.rssforever.com")}
        add(platform, "rsshub", host, priority=-3 if tested else 6, fallback=not tested,
            references=("https://docs.rsshub.app/guide/instances", "https://github.com/DIYgod/RSSHub/tree/master/lib/routes"),
            note="Public renderer, target/route scoped, no pagination claim. Operator configuration, rate limits and upstream authentication determine availability. No client secrets or account.")

keys = [(s["platform"], s["frontend"], s["root"]) for s in SOURCES]
assert len(keys) == len(set(keys))
catalog = dict(schemaVersion=1, reviewedOn="2026-12-14", donor="Darwin",
               policy="Alternate live paths, optional accountless originals, then independent historical recovery. All networking through NetworkGateway; health is learned from content, never bundled.",
               sourceInventory="source-discovery.json", sources=SOURCES)
path = ROOT / "app/src/main/assets/public-pathways.json"
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--check", action="store_true", help="Verify the bundled catalog without writing it")
content = (json.dumps(catalog, indent=2, ensure_ascii=False) + "\n").encode("utf-8")
if parser.parse_args().check:
    if not path.is_file() or path.read_bytes() != content:
        raise SystemExit("Bundled public pathways differ from the generator. Review both before rebuilding.")
    print(f"Verified {len(SOURCES)} supplemental scoped source registrations")
else:
    path.write_bytes(content)
    print(f"Wrote {len(SOURCES)} supplemental scoped source registrations to {path}")
