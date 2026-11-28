# AdSprout

Ad and tracker blocking for Android that works like [Pi-hole](https://pi-hole.net/), but
runs on the phone itself. AdSprout sets up a local DNS-only VPN, answers lookups for known
advertising and tracking domains itself, and passes everything else on. No root and no
separate server.

## Download

Get the APK from the [latest release](https://github.com/Stastyle/adsprout/releases/latest)
and open it on the phone. Android asks once to allow installs from that source.
Requires Android 8.0 or newer.

## Features

- **Blocking at the DNS level, on the device.** Only DNS lookups go through the local
  VPN. The rest of your traffic is not routed through it.
- **Bundled blocklist.** Ships with the [StevenBlack hosts](https://github.com/StevenBlack/hosts)
  list (about 81,000 domains), so it works right after install. **Refresh blocklist**
  downloads the current version.
- **Two filtering profiles:**
  - *Pi-hole Exact* (default): the StevenBlack list only, exact-domain matches, with
    CNAME inspection.
  - *AdSprout Expanded*: adds a short list of Israeli ad and tracking domains, matches
    subdomains too, and turns on your own block list and allow list (the allow list wins).
- **Blocking response.** Blocked domains get a null answer, as Pi-hole does. In the
  Expanded profile you can switch to NXDOMAIN for compatibility.
- **Quick Settings tile** and a notification action, to pause or resume blocking without
  opening the app.
- **Session stats:** DNS queries, share blocked, and the last blocked domain.
- **DNS diagnostics.** Record DNS results for 2 minutes, then view or copy them, for
  example to compare with a real Pi-hole. The capture is kept in memory only.

## Privacy

Filtering happens on the phone. The app makes two kinds of network requests:

- Lookups that are not blocked are forwarded to Cloudflare (`1.1.1.1`) over HTTPS.
- **Refresh blocklist** downloads the hosts file from GitHub, only when you tap it.

## Limits

- DNS blocking cannot remove ads that are served from the same domain as the content,
  and it does not hide elements inside a page.
- Apps that use their own encrypted DNS bypass the filter.
- AdSprout uses Android's VPN slot, so it cannot run next to another VPN. Always-on VPN
  is not supported.

## Permissions

| Permission | Why |
|---|---|
| VPN (system prompt on first start) | The local DNS tunnel |
| Internet, network state | Forwarding allowed lookups, refreshing the blocklist |
| Foreground service | Keeps the filter running in the background |
| Notifications | The status notification with the pause/resume action |

## Build

| | |
|---|---|
| Package | `com.touchless.studio.newappa2613e` |
| Language / UI | Java, Android framework Views, no external dependencies |

- **On a computer:** open this folder in Android Studio (the Gradle files are here), or
  run `gradle :app:assembleDebug`.
- **On the phone:** open it in Touchless Studio and tap Build.

A build from this repository is signed with a different key than the released APK, so
Android will not install it over the released app. Uninstall that one first.

[HANDOFF.md](HANDOFF.md) describes how the app is put together. `studio.json` is Touchless
Studio's description of the project.

## Credits

- Blocklist: [StevenBlack/hosts](https://github.com/StevenBlack/hosts).
- Built with Touchless Studio.
