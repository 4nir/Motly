# Motly

Arabic RTL SoundCloud client for Android, written in Kotlin with plain Android views and Media3.

Version 2.0.0 brings the app to parity with the desktop MotlySCL client: signed-in accounts, likes, the following feed, playlists, artist pages and a full player.

## What it does

- **Discover and search:** SoundCloud trending charts with genre chips, plus search across tracks, playlists and artists. Pasting a SoundCloud link into the search box opens that track, playlist or artist.
- **Sign-in:** one-tap browser sign-in through the open-source Motly auth gateway (motlysuana.org). The SoundCloud login and permission page is SoundCloud's own; the app never sees the password. The resulting session is stored encrypted with an Android Keystore key and deleted on sign-out.
- **Your account:** liked tracks, your playlists, your uploads, the following feed (uploads and reposts), follow/unfollow artists, listening history.
- **Player:** background playback with lock-screen and notification controls, queue with play next, add to queue, reorder and remove, shuffle, repeat, seek, playback speed 0.5x-2.0x, sleep timer, synced lyrics from LRCLib, like from the player, related tracks.
- **Playback quality:** signed-in streams are resolved through the gateway at HQ (256 kbps when the account allows it); anonymous playback uses SoundCloud's public transcodings, and locked tracks fall back to the 30-second preview with a badge.
- **No ads, no tracking, no WebView.** Arabic RTL UI, platform icons, no emoji.

## Build

Requires JDK 17 and Android SDK Platform 34.

```sh
gradle assembleRelease
```

Signing uses the `MOTLY_STORE_FILE`, `MOTLY_STORE_PASS`, `MOTLY_KEY_ALIAS` and `MOTLY_KEY_PASS` environment variables. Do not commit keystores or passwords; use repository secrets for CI signing.

## Licence

Personal build. SoundCloud is a trademark of SoundCloud Global Limited & Co. KG; this app is not affiliated with or endorsed by SoundCloud.
