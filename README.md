# Vantage

A live wallpaper app for Android 9 and later, made for One UI. The APK holds a catalogue, not videos: a video is downloaded from its own source when it is tapped.

## Where the wallpapers come from

| In the app | Source | What this repo holds |
|---|---|---|
| Phone brands | Direct downloads at Binary Cores | Links, names and colours. No videos and no preview pictures |
| More on PhWalls | [PhWalls](https://phwalls.com) sets | Links to each set's own page |
| Apple TV | Apple's own server | Links |
| Space and Nature | ESO, ESA/Webb, NOIRLab, NASA, Dareful | Links and small previews, with the credit and licence of each |
| Interactive | APKMirror, GitHub and articles | Links to each app's own page |

The phone makers' and Apple's videos belong to them. Videos by ESO, ESA/Webb, NOIRLab and Dareful are under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/); each one's credit is in `catalog/catalog.json` and on its page in the app. NASA's are in the public domain.

## How it works

- `app/`: plain Java, no libraries. `Player` decodes with MediaCodec onto a GL surface, loops without a gap, crossfades when the ends don't match, and lets its decoder go when hidden. `Cut` takes a short loop out of a long film without downloading the rest or encoding it again.
- `catalog/catalog.json`: the list. The app reads this file from this repo, so new wallpapers need no new APK.
- `tools/catalog/`: collects the sources, opens every link, measures size, length, loop and banding, drops what fails and builds the list. `picks.json` holds the open videos, each chosen by eye.
- `tests/`: the whole journey on an Android 16 emulator, with real downloads.
- `.github/workflows/refresh.yml`: rebuilds the list once a week.

## Building

`./build.sh` needs a JDK, `aapt2`, `dx`, `zipalign`, `apksigner` and an `android.jar`. Set `KEYSTORE`, `KEYPASS_FILE` and `KEYALIAS` to sign with your own key. No key is kept here.
