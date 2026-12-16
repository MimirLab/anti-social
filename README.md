<p align="center">
  <img src="docs/images/repo-hero.png" width="100%" alt="anti social — Your attention. Refunded. Thank you for your disloyalty.">
</p>

<p align="center">
  <strong>The social media app that wants you to leave.</strong><br>
  Follow public accounts across platforms. Read in order. Reach the end.<br>
  No social login required.
</p>

<p align="center">
  <a href="https://github.com/MimirLab/anti-social/releases/latest/download/anti-social.apk"><img src="docs/images/download-android.png" width="320" alt="Download anti social for Android — latest official APK"></a>
</p>

<p align="center">
  Android 8+ &nbsp;·&nbsp; <a href="https://github.com/MimirLab/anti-social/releases/latest">Releases</a> &nbsp;·&nbsp; <a href="docs/READER_GUIDE.md">Guide</a> &nbsp;·&nbsp; <a href="docs/CAPABILITIES.md">Coverage</a>
</p>

## We’ve promoted you to algorithm.

Your favorite band posts the same flyer on Instagram, Facebook and X. One caption adds **“Moved indoors.”** You need those two words. You probably don’t need three copies of the flyer.

**anti social** is a native Android reader that can collect matching posts into one card. Read the common wording once. Colored marks show who said what differently. Tap through to the original posts, pictures and discussions.

<p align="center">
  <a href="docs/SCREENS.md#following"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/feed-dark.png"><img width="32%" src="docs/images/feed-light.png" alt="Following with the All platforms tab selected and a button to add a subscription"></picture></a>
  <a href="docs/SCREENS.md#search"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/search-dark.png"><img width="32%" src="docs/images/search-light.png" alt="Search a public platform, paste a link or switch to businesses and events"></picture></a>
  <a href="docs/SCREENS.md#library"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/images/library-dark.png"><img width="32%" src="docs/images/library-light.png" alt="Your Library with local search across posts, businesses, events and history"></picture></a>
  <br><sub><a href="docs/SCREENS.md">Tour all six screens in light and dark</a> · Preview from main. The latest release may look different.</sub>
</p>

## A breakthrough in user retention. You keep things.

**Keep your place.** Pick public profiles or RSS feeds. Link a creator’s accounts across platforms. Your feed runs in chronological order, remembers where you stopped and waits for you to bring in new posts.

**Keep the good stuff.** Save a post, a restaurant branch or an event to your Library. Search by a detail you remember, or put an exact phrase in quotes. Clearing the ordinary cache leaves your saves and offline downloads alone.

**Keep your afternoon.** When you’re caught up, the feed says so. If a source didn’t answer, you can see what’s still pending. Somewhere, an engagement dashboard is crying.

## Introducing Outside™

The café put its menu on Facebook. The venue changed the set time on Instagram. The entire farmers market schedule is a JPEG.

Choose an area in **Search → Businesses** or **Events**. As public sources answer, cards fill in with branch details, menus, dates and links to the people who posted them. You can check where each detail came from. Announcements with missing dates or venues stay under **Possible events**.

<details>
<summary><strong>How did you find that?</strong> &nbsp; Public sources, related accounts and optional AI</summary>

Open a shared link or paste it into Search. The reader tries alternate public sources, checks that they returned usable content and can look for archived copies. A login wall or empty page counts as a failed attempt. Private posts stay private.

**Discover related** follows public connections and creator recommendations, including on linked platforms. Each suggestion tells you why it showed up. [See how discovery works](docs/ADJACENT_DISCOVERY.md).

**Context** can pull together a post, its linked material and available discussions. Briefs can miss details, so the sources stay close. Choose an on-device model, your own server or a cloud provider. Local text components install on demand and can be removed separately. Ordinary reading, search and post collection work with AI off. [Explore Context](docs/CONTEXT.md).

</details>

<details>
<summary><strong>What leaves my phone?</strong> &nbsp; Local records, network protection and Tor</summary>

Subscriptions, settings and reading history live on your device. Direct requests expose your IP address to the destination. Remote AI sends the material it processes to the provider you choose.

**Settings → Privacy &amp; connection → Tor for all traffic** routes the app’s requests through embedded Tor, including photos, video and updates. If Tor is unavailable, those requests pause. Regional discovery and commercial public-index searches already require Tor. No root or separate Tor app is needed.

Every app request passes through the same protection gateway, including redirects. Links you open in another app use that app’s connection. [Review the connection modes](docs/ARCHITECTURE.md#connection-modes-and-app-wide-tor) or [report a security issue](SECURITY.md).

</details>

<details>
<summary><strong>Can I see the machinery?</strong> &nbsp; Build, test and contribute</summary>

Start with the [engineering guide](docs/README.md), [clean build instructions](docs/BUILDING.md) and [project guidelines](AGENTS.md). For a bug report, a public example and the steps to reproduce it help. Keep private reader data out of reports.

Check [how to review the implementation](docs/REVIEWING.md), [feed performance](docs/FEED_PERFORMANCE.md), [release qualification](docs/RELEASE_QUALIFICATION.md) and [publishing](docs/PUBLISHING.md). Source coverage varies and collection can miss a match. Some optional on-device tools require supported 64-bit hardware. See [capabilities and limits](docs/CAPABILITIES.md).

anti social uses Darwin’s rebuilt and expanded routing system. The project preserves Darwin provenance, upstream notices and corresponding native source. Licensed under [GPL-3.0-or-later](LICENSE).

</details>

<p align="center">
  <a href="https://github.com/MimirLab/anti-social/releases/latest/download/anti-social.apk"><strong>Download the Android APK</strong></a><br>
  <a href="docs/READER_GUIDE.md#updates-with-obtainium">Get updates with Obtainium</a> ·
  <a href="https://github.com/MimirLab/anti-social/releases">All releases, source and checksums</a><br>
  <sub>Install updates over your existing copy to keep your local data.</sub>
</p>

<img src="docs/images/sign-off.png" width="100%" alt="We value your continued absence. Signed, the Department of Disengagement.">
