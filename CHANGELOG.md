# Changelog

All notable changes to this fork ([mhoogenbosch/PiPup](https://github.com/mhoogenbosch/PiPup)) are
documented here. The format is loosely based on [Keep a Changelog](https://keepachangelog.com/).
Original app by [rogro82](https://github.com/rogro82/PiPup).

Every version below has a [GitHub release](https://github.com/mhoogenbosch/PiPup/releases) with the
full story (English and Dutch) and the APK.

## [Unreleased]
### Added
- **TV state push** (#119): PiPup can follow system properties and settings keys, such as the HDMI input or the
  antenna channel of a TCL. The list is set over adb only and is empty until you set one. Each change is pushed to
  the webhook as `watch` (`key`, `old`, `new`), and `/state.watch` has the current values.

## [v1.6.0] — 2027-01-01 (popups that let touches through, permissions for the main profile)
The stable release of 1.6.0-beta.1 and 1.5.1-beta.1 (below), with the same code. There is no separate stable
1.5.1. Nothing to change in your automations. Goes with ha-pipup 2.3.0, and works with 2.2.0.
### Added
- **`touch: false`** lets touches through a popup without buttons (#128, by @davbebawy): see 1.6.0-beta.1.
- **`source` in `/state`**, so ha-pipup can tell this app from another PiPup: see 1.5.1-beta.1.
### Fixed
- **Permissions and accessibility settings given over adb could land in the wrong profile** (#126, found by @Nazze
  and @davbebawy), for instance a Google TV kids profile: see both test releases.

## [v1.6.0-beta.1] — 2026-12-31 (test release: popups that let touches through)
A **prerelease**, on top of 1.5.1-beta.1 (below). Nothing to change in your automations. Goes with ha-pipup 2.3.0b2.
### Added
- **`touch: false`** (#128, by @davbebawy): a popup without buttons lets the touches inside its window through to the app behind it.
  On Android 8 and later such a popup takes every touch, transparent parts included, so a corner overlay on a
  tablet or intercom panel blocked what was under it. Unset nothing changes. On Android 12 and later such a popup is drawn slightly
  see-through, because Android passes no touches through otherwise; without a touch screen nothing changes there.
### Fixed
- **Accessibility settings written over adb could land in the wrong profile** (#126, found by @davbebawy): the
  installers and the commands PiPup shows now use `--user 0` for `settings` too.

## [v1.5.1-beta.1] — 2026-12-30 (test release: grants for the main profile, and the app says who it is)
A **prerelease**. Nothing to change in your automations. Goes with ha-pipup 2.3.0b1, and works with 2.2.0.
### Added
- **`source` in `/state`**: always `mhoogenbosch/PiPup`. ha-pipup (≥ 2.3.0b1) uses it to tell this app from
  another PiPup on the same port, and shows a repair for the other one.
### Fixed
- **Permissions given over adb could land in the wrong profile** (#126, found by @Nazze): `install.sh`,
  `install.ps1` and the commands PiPup shows now pass `--user 0`. Without it, `appops` uses the profile on
  screen, for instance a Google TV kids profile.
### Docs
- Readme: a new layout, with contents, a short list of what the app can do instead of the long one, a table of
  all endpoints, and sections of their own for `/sound` and `/update`. Old links keep working.
- Readme fixes: `foreground` was missing from the webhook events, and *TV control* still said PiPup cannot see
  which app is in front.

## [v1.5.0] — 2026-12-30 (smoother popups, video that reconnects, Fix buttons for the optional grants)
The stable release of 1.5.0-beta.1 and 1.4.1-beta.1 (below), with the same code. There is no separate stable
1.4.1. Works with ha-pipup 2.2.0; nothing to change in your automations, unless a web page of your own calls
PiPup from JavaScript: that is refused now (see 1.4.1-beta.1).
### Added
- **Fix buttons for what plays, the app in front and notifications** (#94, by @enboig), and **a video popup
  that reconnects**: see 1.5.0-beta.1. The buttons for what plays and the app in front are confirmed on a
  Nokia 8010 (Android 14).
### Fixed
- **Popup animations dropped frames**, and the other fixes from a review of the whole app: see 1.4.1-beta.1.

## [v1.5.0-beta.1] — 2026-12-29 (test release: Fix buttons for the optional grants, video that reconnects)
A **prerelease**, on top of 1.4.1-beta.1 (below). Works with ha-pipup 2.2.0; nothing to change in your
automations.
### Added
- **Fix buttons for what plays, the app in front and notifications** (#94, by @enboig). Access to media
  sessions and usage access could only be given over adb. Where the TV has a settings screen for them, the
  status screen now has a **Fix** button that opens it, and `POST /permissions/fix?what=media|usage` does the
  same; elsewhere it shows the adb command. On Android 13 and later a button asks for the notification
  permission. All three are optional and never shown as a problem. `/state.permissions` has `media` and
  `notifications`.
- **A video popup reconnects when its stream breaks**, as a WHEP popup already did: after 1, 2, 4 and then
  every 8 seconds, at most 30 times in a row (5 if it never showed a picture). A refused login is not repeated. Before, it stayed on its last picture. Tested on a Fire TV
  Stick with an RTSP camera: connection refused, accepted but closed, and gone for a second.
### Fixed
- **A Fix button that did nothing** on a TV without that settings screen (#94, by @enboig; measured on a Mi
  Box 4 with Android 9). The status screen now shows the adb command there.

## [v1.4.1-beta.1] — 2026-12-29 (test release: smoother popups, fixes from a full review)
A **prerelease**. Works with ha-pipup 2.2.0; nothing to change in your automations. The fixes come from a
review of the whole app.
### Changed
- **Requests from a web page are refused** (403): the API is for controllers on your network, such as Home
  Assistant. A page of your own that calls PiPup from JavaScript in a browser no longer works; let Home
  Assistant or another controller make the call.
- **The updater installs only PiPup itself**, checked on the package name besides the signing key, and
  refuses a download of unreasonable size.
- A poster larger than the screen is scaled down to fit it, also with `posterMode: center`. An uploaded
  image is kept at up to 2048 pixels, or twice `imageWidth` if that is more (was 4096).
### Fixed
- **Popup animations dropped frames** while PiPup reported to Home Assistant. Measured on a Fire TV Stick:
  with two popups shortly after each other the first one's animation hitched every time; with the report
  built on a thread of its own, as now, in 2 of 12.
- **A video or page could keep running without a popup** when its window was refused (no overlay
  permission): sound without a picture, out of reach of `/cancel`.
- **A crashed web page took the whole app down** on Android 8 and later. Now only that popup is removed
  (reason `web_page_crashed`).
- **`/launch` answered "launched" while Android had blocked it** (Android 10 and later, without the overlay
  permission): the answer now says so, with `maybeBlocked: true` and what is missing.
- **The `home` and `back` keys needed Android 9** for no reason; with the accessibility service on they now
  work on Android 6 to 8.1 too.
- A poster that is still loading is stopped with its popup, and its memory is freed.
- A new release is announced only once its APK is there.
- `/sound` answers 200 instead of 500 when the sound is still queued; a chunked request body is refused at
  once instead of after 5 seconds; `/media/seek?by=+10000` works with an unescaped plus.
- `/permissions/fix?what=next` no longer opens the second screen-off route when the first one works.
- `/state`: `firstFrameMs` and `mediaError` are always those of the last popup, and PiPup's invisible
  microphone screen is no longer reported as the app in front.
- The status screen's last English lines are in Dutch on a Dutch TV.

## [v1.4.0] — 2026-12-28 (a start popup behind the icon; a sound without a popup)
The stable release of 1.4.0-beta.1 (below), with the same code. Works with ha-pipup 2.2.0; nothing to
change in your automations.
### Added
- **A start popup** (#115) and **sound-only playback** (#113), both by @pergolafabio: see beta.1. Confirmed
  by @pergolafabio on an indoor panel, and tested on a Fire TV Stick (Fire OS 7).

## [v1.4.0-beta.1] — 2026-12-27 (test release: a start popup behind the icon; a sound without a popup)
A **prerelease**. Works with ha-pipup 2.2.0; nothing to change in your automations.
### Added
- **A start popup** (#115, idea and first version by @pergolafabio): save one popup with `POST /launcher`
  (the same JSON as `/notify`) and a tap on PiPup's icon shows it instead of the status screen, for example
  to get a dashboard back. `DELETE /launcher` forgets it. While one is saved, a second icon "PiPup settings"
  leads to the status screen. With nothing saved the icon does what it always did.
- **Sound-only playback** via `POST /sound?sound=default&soundVolume=0.8`, with `action=stop` to stop
  the current sound. This reuses PiPup's notification sound player without showing or redrawing a popup.
  By @pergolafabio (#113).

## [v1.3.1] — 2026-12-27 (the microphone in a web popup on Android 11 and later)
The stable release of 1.3.1-beta.1 (below). Works with ha-pipup 2.2.0; nothing to change in your
automations.
### Fixed
- **The microphone in a web popup on Android 11 and later** (#114): see beta.1. Tested by @rdgilmour on
  an NVIDIA SHIELD (2017, Android 11): the "recording not allowed" refusals are gone and the page's
  `getUserMedia` succeeds. On that SHIELD the stream stays silent, because its only microphone is in the
  remote and that reaches Google voice search, not other apps; the README now says so.

## [v1.3.1-beta.1] — 2026-12-25 (test release: the microphone in a web popup on Android 11 and later)
A **prerelease**. Works with ha-pipup 2.2.0; nothing to change in your automations.
### Fixed
- **The microphone in a web popup was refused on Android 11 and later** (#114, reported by @rdgilmour on
  an NVIDIA SHIELD): the page got `NotReadableError` and Android logged "recording not allowed", even with
  `RECORD_AUDIO` granted. Since Android 11 an app may only record while it is visible, or from a foreground
  service of type `microphone` that was started while it was visible; PiPup's service starts at boot and
  its popups are overlay windows, which do not count. Before the first microphone grant PiPup now shows an
  invisible screen for a moment and adds the `microphone` type to its service while it is up; that holds
  until the service restarts. 1.3.0 was tested on Android 10, which has no such rule. Popups that do not
  record do not change.

## [v1.3.0] — 2026-12-24 (the microphone in a web popup; OK on the home screen; D-pad stays on the buttons)
The stable release of 1.3.0-beta.2, 1.3.0-beta.1 and 1.2.1-beta.1 (below). Works with ha-pipup 2.2.0;
nothing to change in your automations: the microphone is off until you switch it on.
### Added
- **The microphone in a web popup** (#110, by @pergolafabio): see beta.1 and beta.2. Tested by
  @pergolafabio on a Hikvision DS-KH9XXX indoor panel (Android 10) with a Home Assistant call and
  broadcast overlay: audio and microphone work with the official APK.
### Fixed
- **A short OK press opened the home screen's long-press menu** with an accessibility service on (#109,
  PR #108 by @4hot): see 1.2.1-beta.1.
- **The D-pad focus no longer slips into a web or WHEP popup's page** (ha-pipup #72): see 1.2.1-beta.1.
  Tested on a Fire TV Stick (Fire OS 7): with a live WHEP camera and three buttons, the focus stays on
  the buttons for every D-pad direction and OK presses the focused button.

## [v1.3.0-beta.2] — 2026-12-24 (test release: the microphone in a web popup gets audio)
A **prerelease**. Works with ha-pipup 2.2.0.
### Fixed
- **The microphone in a web popup** (#110): PiPup now also asks for `MODIFY_AUDIO_SETTINGS`, which
  Android's WebView needs next to `RECORD_AUDIO` before a page gets audio. A normal permission: Android
  grants it at install, and nothing changes for popups that do not record. By @pergolafabio.

## [v1.3.0-beta.1] — 2026-12-24 (test release: the microphone in a web popup)
A **prerelease**, on top of 1.2.1-beta.1 (below). Works with ha-pipup 2.2.0. Contributed by
@pergolafabio (#110).
### Added
- **The microphone in a web popup** (#110): a web popup can record, for example a Home Assistant voice
  broadcast page. Off by default. PiPup only allows an audio-only request when Android's `RECORD_AUDIO`
  permission is granted over adb and the page's exact HTTPS origin is on a list, set over adb through the
  existing `WRITE_SECURE_SETTINGS`-protected `ControlConfigReceiver`
  (`nl.rogro82.pipup.SET_WEB_MICROPHONE_ORIGINS`, `--es origins ""` clears it). See the README.

## [v1.2.1-beta.1] — 2026-12-24 (test release: OK on the home screen with the accessibility service on, D-pad stays on the buttons)
A **prerelease**. Works with ha-pipup 2.2.0; nothing to change in your automations.
### Fixed
- **A short OK press opened the home screen's long-press menu** while one of PiPup's accessibility
  services was on (#109, PR #108 by @4hot). Reported on a TCL BeyondTV2 (Android 11) by @helderfmf and
  on an NVIDIA SHIELD (Android TV 11) by @4hot: instead of starting the focused app, the launcher showed
  "Open / Move / Remove from favourites". Both services now declare haptic instead of generic feedback,
  the fix Key Mapper found for the same launcher behaviour. Nothing else about the services changes.
- **The D-pad focus no longer slips into a web or WHEP popup's page** (ha-pipup #72, reported by @Ltek).
  In a popup with buttons and web, WHEP or grid media, pressing Up moved the focus from the buttons into
  the page: no button was highlighted and OK did nothing. With buttons, the page can no longer take the
  focus. Popups without buttons are not focusable at all, so nothing changes for them.

## [v1.2.0] — 2026-12-12 (buttons that keep the popup open, more than three buttons, press feedback)
The stable release of beta.1 (below), tested by @adamkosmider on a Philips Google TV (#106). Goes with
ha-pipup 2.2.0. Nothing to change in your automations: everything new is optional.
### Added
- **Buttons that keep the popup open** and **more than three buttons on several rows** (#106): see beta.1.
- **Press feedback** (#106): a button that keeps the popup open turns green for half a second when you
  press it, so you can see the press went through while the popup and its live stream stay on screen.
  A button that closes the popup shows nothing extra: the popup goes away.

## [v1.2.0-beta.1] — 2026-12-12 (test release: buttons that keep the popup open, more than three buttons)
A **prerelease**. Goes with ha-pipup 2.2.0b1. Asked for by @adamkosmider (#106).
### Added
- **Buttons that keep the popup open** (#106): with `buttonsKeepOpen: true` a button press sends its
  callback and the popup (with its live camera feed) stays on screen, so you can switch on the garden
  lights, open the garage door and keep watching. A button's own `keepOpen` wins, so a "Close" button
  with `keepOpen: false` still closes a keep-open popup. BACK and the `duration` close it as before.
- **More than three buttons on several rows** (#106): up to three share one row as before; more are
  spread as evenly as possible over as few rows as needed (4 → 2+2, 5 → 3+2, 6 → 3+3), so they are
  not squeezed into one row. The D-pad moves between the rows. Inline buttons stay on one row.

## [v1.1.0] — 2026-12-10 (control a TV with PiPup alone, Watch Next, popup width, a clock that ticks)
The stable release of everything tested in beta.1 to beta.8 (below). Goes with ha-pipup 2.1.0. Most of it
was asked for by @Ltek (#95), with reports and fixes from @Zlate87 (#97, #100), @vMoff (#101), @4hot (#102)
and @MaxiBass (#105). Nothing to change in your automations: everything new is optional.
### Added
- **Control a TV with PiPup alone** (#95): `POST /key?key=wakeup` (screen on, screensaver ended, nothing
  else), the D-pad and OK (`up|down|left|right|ok`, Android 13 and later, through PiPup's accessibility
  service) and `close_dialogs` (up to Android 11). `/state.control.keys` lists what works on that device.
- **More media fields** in `/media` and `/state.media`: `subtitle`, `description`, `albumArtist`,
  `discNumber` and `trackNumber`, so a controller can find a series, season and episode.
- **`/media` says why nothing plays**, in `reason`: `no_session`, `no_session_in_front` or `stopped`.
- **Watch Next** (#95): for an app without a media session (Plex on a TCL or a SHIELD), `/media.watchNext`
  has the tile that app put on the launcher's *Continue watching* row: title, episode, season, saved
  position. `GET /media/art?watchNext=true` returns its poster. Needs usage access and `READ_TV_LISTINGS`
  over adb (`install.sh --watch-next` / `install.ps1 -WatchNext`).
- **`width` on a popup** (#101): a fixed width in pixels; the height follows the content.
- **A clock that ticks on the TV**: `{clock}` in `title` or `message` with `clock: {seconds, running,
  maxAhead}` shows a running time that the app advances every second between updates. It never counts
  more than `maxAhead` seconds (default 6) past the last reported time, so it stops by itself when the
  updates stop.
### Fixed
- **A popup updated in place no longer blinks or chimes**: the entrance animation and sound play only for
  a new popup (or with `bringToFront`); `tts` speaks only when its text changed.
- **A video popup over YouTube or live TV stayed empty on a MediaTek TV** (#97, #100 by @Zlate87): automatic
  mode now falls back to the software decoder when the hardware decoder fails or shows no first frame.
  `softwareDecoder: true` also finds software decoders by name.
- **Play, pause and seek no longer go to another app's stopped session**; `/media` no longer reports an
  empty session of another app (#95, #102).
- **A volume level the TV ignores answers 409 `volume_ignored`** instead of ok (#102, some HDMI-CEC boxes);
  `/state.volume.absolute` says whether levels work.
- **The app in front could stay on the launcher after a wake**: PiPup now looks back a minute for the
  "moved to the front" event.
- **A media-only popup with `mediaFullBleed` rounds all four corners** (#105).
### Changed
- `POST /key` says whether a media session took the key (`session`, `via`).
- `POST /media/seek` without a session to seek answers 409 (was 404, or a 200 for the wrong session).
- Popup windows ask for hardware acceleration explicitly; an audio error with `muted: false` retries muted;
  an unrecoverable video error is reported in `/state.lastPopup.mediaError`.


## [v1.1.0-beta.8] — 2026-12-10 (eighth test release: a clock that ticks on the TV)
A **prerelease**, like the betas before. Goes with ha-pipup 2.1.0b7, which adds `clock` to `pipup.show`. Also in #104.
### Added
- **A clock that ticks on the TV**: `{clock}` in `title` or `message`, with `clock: {seconds, running,
  maxAhead}`, shows a running time (`m:ss`, `h:mm:ss` from an hour) that the app advances every second
  between updates. Asked for by Martijn for a treadmill banner updated every 5 s. Reliable by design: the
  sender says whether it runs (`running: false` stops it at once), the app never counts more than `maxAhead`
  seconds (default 6) past the last reported time, so it stops by itself when the updates stop, and a
  slightly late update never makes the shown time step back or skip a second. A clock-only update changes
  the popup on screen without a redraw.

## [v1.1.0-beta.7] — 2026-12-08 (seventh test release: a media-only full-bleed popup rounds all four corners)
A **prerelease**, like the betas before. Goes with ha-pipup 2.1.0b6 (no change needed there). Reported by @MaxiBass (#105).
### Fixed
- **A media-only popup with `mediaFullBleed` rounds all four corners** (#105). The full-bleed frame rounds only
  its top corners and leaves the bottom ones to the title and message row under it. Without a title, message,
  icon or buttons that row is gone, so the bottom corners stayed square and a strip of background showed under
  the video. Now the frame takes the popup's `cornerRadius` on all four corners and sits flush with the
  border: a clean picture-in-picture camera window with a transparent background.

## [v1.1.0-beta.6] — 2026-12-08 (sixth test release: no empty session of another app, an ignored volume level)
A **prerelease**, like the betas before. Goes with ha-pipup 2.1.0b6. Reported by @4hot (#102).
### Fixed
- **A popup updated in place no longer blinks or chimes.** When a popup with the same id was already on
  screen and came back with new content (a progress banner sent every few seconds), PiPup played the
  entrance `animation` and the `sound` again: with `fade` the popup blinked on every update. It now
  appears at rest; `tts` speaks only when its text changed. A new popup, or one sent with
  `bringToFront`, still animates and plays its sound.
- **`/media` no longer reports an empty session of another app** (#102). After Jellyfin's playback ended
  it kept a session without state or title, and `/media` reported that while LazyMedia played in front
  without a session, so a controller showed Jellyfin, stopped. Now a session that plays or buffers wins
  from any app; otherwise the app in front gets its own session, or none: `package: null` with
  `reason: "no_session_in_front"` (and its Watch Next tile, if it has one). Without usage access a
  paused session comes first, then a stopped one with a title, never an empty one. `/media/art` follows
  the same choice.
- **A volume level the TV ignores is reported, not answered with ok** (#102). On some HDMI-CEC boxes the
  volume belongs to the TV while `fixed` says false, and `level=` was dropped without an error. PiPup now
  reads the level back: when it did not move, `POST /volume?level=` answers **409** `volume_ignored`, and
  `/state.volume.absolute` is `false` until a later level takes (also `false` with a fixed volume). Use
  `step=up|down` or `mute` there.

## [v1.1.0-beta.5] — 2026-12-03 (fifth test release: Watch Next for apps without a media session)
A **prerelease**, like the betas before. Goes with ha-pipup 2.1.0b5. Asked for by @Ltek (#95).
### Added
- **Watch Next** (#95): when the app in front has no media session that plays, pauses or buffers (Plex on
  a TCL and a SHIELD), `/media` has a `watchNext` object with the tile that app put on the launcher's
  *Continue watching / Up next* row most recently: title, episode title, season, episode, saved position,
  duration, type and when. `GET /media/art?watchNext=true` returns its poster. Needs usage access and
  `READ_TV_LISTINGS` over adb (`install.sh --watch-next` / `install.ps1 -WatchNext`);
  `/state.permissions.tvListings` says whether it is there. Not a live player state: no play/pause, and
  the position is the one the app saved. Idea from Android TV HA Bridge.

## [v1.1.0-beta.4] — 2026-12-02 (fourth test release: why /media is empty, the app in front after a wake)
A **prerelease**, like the betas before it. Goes with ha-pipup 2.1.0b4. After @Ltek's test of beta.3 on a
TCL Google TV (#95).
### Added
- **`/media` says why nothing plays**, in `reason` (asked by @Ltek): `no_session` when Android lists no
  session at all, `no_session_in_front` when the app in front has none (Plex on a TCL and a SHIELD; what
  `/media` shows then belongs to another app; needs usage access), and `stopped` when the reported session
  is stopped. A paused session has no `reason`. Without access, `reason` stays `not_granted` or `low_ram`.
### Fixed
- **The app in front could stay on the launcher after a wake.** Once, right after the TV woke, `foreground`
  said the launcher while Plex played full screen. Each look at Android's "moved to the front" events went
  back only 2 s before the previous look; an event recorded later than that, or a clock corrected after
  the wake, made PiPup miss it until the next app switch. It now looks back a minute, and never past now.

## [v1.1.0-beta.3] — 2026-11-30 (third test release: popup width, honest answers without a media session)
A **prerelease**, like beta.1 and beta.2. Goes with ha-pipup 2.1.0b3.
### Added
- **`width` on a popup** (#101, asked by @vMoff): a fixed width in pixels, padding included. The title and
  message wrap and the height follows the content; left out, nothing changes. Also on uploaded snapshots
  (multipart). A full-screen popup ignores it.
### Fixed
- **Play, pause and seek no longer go to another app's stopped session** (#95, @Ltek). Without `package=`
  PiPup took the first session Android listed when nothing played. On a SHIELD, where Plex publishes no
  session, that was another app's stopped session: play, pause and seek answered 200 and Plex played on.
  Now a command without `package=` goes to a session that plays, or to a paused session of the app in
  front (any paused one without usage access), and to none otherwise.
### Changed
- **`POST /key` says whether a session took a media key**: `session: true` with `via: session`, and
  `session: false` with `via: media_key`, where the 200 only means the key was sent.
- **`POST /media/seek` without a session to seek answers 409** with `session: false` (was 404 "nothing is
  playing", or a 200 for the wrong session).

## [v1.1.0-beta.2] — 2026-11-25 (second test release: video popups over YouTube / live TV, #97)
A **prerelease**, like beta.1. Everything from beta.1 (#95), plus #100 by @Zlate87 for #97.
### Fixed
- **A video popup over YouTube stayed empty on a MediaTek TV** (#97, #100 by @Zlate87; Sony BRAVIA,
  Android 10). YouTube held the hardware decoder: PiPup's decoder started and then failed while decoding,
  and decoder fallback only covers a decoder that fails to start. Automatic mode now switches to the
  software decoder, on a fresh view, when the hardware decoder fails or produces no first frame (10.5 s
  while buffering, enough for a full keyframe interval, then 3 s once ready). The software attempt starts
  with a 500 ms buffer unless `bufferMs` is set.
- **`softwareDecoder: true` picked the hardware decoder on that Sony**: its Android reported
  `OMX.google.h264.decoder` as not software-only. Software decoders are now also found by name, and `true`
  uses only those (the vendor decoder only when there is no software one for the format).
### Changed
- Popup windows ask for hardware acceleration explicitly (`FLAG_HARDWARE_ACCELERATED`).
- An audio error with `muted: false` retries the popup muted; an unrecoverable video error is reported in
  `/state.lastPopup.mediaError`.

## [v1.1.0-beta.1] — 2026-11-25 (test release for #95: wakeup, the D-pad, closing system dialogs, more media fields)
A **prerelease**: the app's own updater skips it, and ha-pipup offers it with *Beta versions of the app*.
Asked for by @Ltek, to control a TV with PiPup alone. Goes with ha-pipup 2.1.0b1.
### Added
- **`POST /key?key=wakeup`**: the screen on and the screensaver ended, and nothing else. It does nothing
  when the screen is already on without a screensaver, because the wake path starts an activity that can
  pause the app on screen. The answer has `woke`, `screenOn` and `dreaming`; a screen that stays off is for
  the caller to wake over adb.
- **The D-pad and OK**: `key=up|down|left|right|ok`, as accessibility global actions. Android offers these
  from Android 13; they need one of PiPup's accessibility services. Below Android 13 they answer 501.
- **`key=close_dialogs`**: `ACTION_CLOSE_SYSTEM_DIALOGS`, up to Android 11. From Android 12 only the system
  may send it (an app gets a SecurityException), so it answers 501 there and adb has to do it.
- **More media fields** in `/media` and `/state.media`: `subtitle`, `description`, `albumArtist`,
  `discNumber` and `trackNumber`, as the app gives them, so a controller can find a series, season and
  episode. A change in them is pushed like a change of title.
- `/state.control.keys` lists the new names where they work on that device.

## [v1.0.0] — 2026-11-25 (what plays, seek, click, the app in front, a picture of the screen)
Everything from the 0.32.0 and 0.33.0 test releases (#83, #88, #89), in one release. There is no 0.32.0
or 0.33.0 release. With these PiPup covers almost everything the Android TV (ADB) integration of Home
Assistant offers, so it gets a new major number. **Nothing breaks:** everything new is off until you grant
it over adb, and popups, TV control and updates work as in 0.31.0. Use it with
[ha-pipup 2.0.0](https://github.com/mhoogenbosch/ha-pipup). Asked for and tested by @Ltek and @DragonFlye.
### Added
- **What plays, in any app** (#83): `GET /media` gives app, title, artist, album, state, position,
  duration, the `actions` the app accepts and an `artKey`, from the active media session (Netflix,
  YouTube, Plex, Spotify, Jellyfin, …). The same is in `/state.media`, and a change or a seek is pushed
  at once as event `media`. `GET /media/art` returns the artwork (JPEG, PNG with transparency, at most
  600 px). Grant: `install.sh --media`. Only sessions an app marks active are seen (SmartTube's is not).
- **Seeking**: `POST /media/seek` with `ms=` (absolute) or `by=` (± ms); 409 when the app does not allow it.
- **Pressing a button in an app** (#83): `POST /click`, or `/launch?click=&wait=` to open a page and press
  its button in one call (Play on a Plex title page). `method=click` (accessibility click, the default),
  `tap` (a touch, only on devices with touch input) or `ok` (focus the view and press OK, as the remote
  does). `wait` up to 30 s; the answer says whether the view `changed`. It runs in a separate service,
  "PiPup control", off by default, and only in apps on a list that is set over adb only
  (`install.sh --click <apps>`).
- **The app in front** (#88): `/state.foreground` (`package`, `label`, `since`), also when nothing plays
  (the launcher, a menu); pushed as event `foreground`. Grant: `install.sh --apps` (usage access).
- **A picture of the screen** (#89): `GET /screen.jpg?width=160-1920`, on Android 11 and up. Off until a
  token is set over adb (`install.sh --screen`), and it answers only a request with that token.
  Protected video comes out black.
- **`posterMode`** on `video`, `web` and `whep` (#87, @rshadow): `fit`, `fill`, `stretch` or `center`
  scale the poster inside the requested area instead of resizing that area.
### Changed
- **Play and pause go into the app's media session** when PiPup has session access: `POST /key` calls the
  session's transport controls, which Plex and others obey where they ignore a media key. Without access
  the media key is sent as before. The answer's `via` says which.
- **Waking is checked**: `/launch` (`woke`, `screenOn`) and `/power` (`reached`, `screenOn`) wait up to 3 s
  and say whether the screen really came on or went off.
### Fixed
- **The countdown bar follows the popup's duration on every TV.** It was an Android animation, which the
  TV's *Animator duration scale* shortened; it now runs on the clock (#89, @DragonFlye).
- **The automatic video decoder choice no longer runs on the main thread** (ha-pipup #60): the codec list
  is read once, in the background, when the service starts.
- **A release is newer than its own test releases** in the updater (`1.0.0` > `1.0.0-beta.1`), so a tester
  gets the release.
- **`/state.permissions.accessibility` matches the whole service**, not only the package, now that PiPup
  has two accessibility services; the installers check the same way and drop a `null:` entry the readme's
  old snippet left in the list.
### Docs
- WHEP on a LAN-only setup: leaving out go2rtc's STUN servers (`webrtc: ice_servers: []`) took the first
  frame from about 5.8 s to 1.7 s (#86, @ckegel72).
### Upgrading
- From 0.31.0: nothing to do. To use the new parts, grant them once: `install.sh --media --click <apps>
  --apps --screen <tv-ip>` (or `install.ps1`), or switch them on in ha-pipup 2.0.0 under *Advanced install*.
- From a 0.32/0.33 test release with the control service on: run `install.sh --click <apps>` or
  `--screen` once more (ha-pipup does it when you save). After an update Android keeps the service's old
  capabilities until it is switched off and on.

## [v1.0.0-beta.1] — 2026-11-15 (test release: last beta before 1.0.0)
A **prerelease**, on top of 0.33.0-beta.1. The next release is **1.0.0**: everything from the 0.32.0 and
0.33.0 betas (what is playing, seek, click, the app in front, a picture of the screen) in one release.
With these PiPup covers almost everything the ADB integration did, so it gets a new major number. Nothing
changes in how you use it: there is no 0.32.0 or 0.33.0 release, and where this changelog or the readme
says "app ≥ 0.32.0" or "≥ 0.33.0", 1.0.0 has it.
### Fixed
- **The countdown bar follows the popup's duration on every TV.** It was an Android animation, and
  Android scales those with the TV's *Animator duration scale* (developer options): at 0.5x the bar of a
  20-second popup was empty after 10 seconds, and with animations off at once. It now runs on the clock
  (#89, @DragonFlye).

## [v0.33.0-beta.1] — 2026-11-14 (test release for #88 and #89: the app in front, a picture of the screen)
A **prerelease**, on top of 0.32.0-beta.5. Asked for by @Ltek (#83) and @DragonFlye (ha-pipup #61).
Both additions are off until you switch them on over adb.
### Added
- **The app in front** (#88): `/state.foreground` is `{"package", "label", "since"}`, also when
  nothing plays (the launcher, a menu, an app without a media session). It takes usage access:
  `adb shell appops set nl.rogro82.pipup GET_USAGE_STATS allow`, or `install.sh --apps` /
  `install.ps1 -Apps`. Without it `foreground` is `null`; `/state.permissions.usage` says whether the
  access is there. With a webhook, a change is pushed as event `foreground` within about 5 seconds
  while the screen is on. Only package names and times are read.
- **A picture of the screen** (#89): `GET /screen.jpg?width=160-1920` (640 by default) answers one
  JPEG, on **Android 11 and up**. Off until a token is set over adb, and it answers only a request that
  carries that token in `X-PiPup-Token` or `Authorization: Bearer`. `install.sh --screen` /
  `install.ps1 -Screen` enables the control service, sets a random token and prints it once;
  `--screen-token` takes your own, `--no-screen` switches it off. 401 without the token, 409 with the
  screen off, 429 when asked too fast, 501 when it cannot. `/state.control.screen` and
  `screenUnavailable` say whether it answers here. Protected video comes out black.
### Changed
- The control service now declares that it can take a screenshot. A service that was already on keeps
  its old capabilities after the update until it is switched off and on (`install.sh --screen` and
  `--click` do that). Its description on the TV says what it does with a token set.
- `--no-click` no longer switches the control service off when `--screen` is given in the same call.

## [v0.32.0-beta.5] — 2026-11-13 (fifth test release for #83: artwork that follows YouTube)
A **prerelease**, like the betas before. Only the artwork key changes; everything else is beta.4.
### Fixed
- **`artKey` now changes when YouTube's picture does.** YouTube's TV client leaves the title empty,
  gives no artwork link and reuses the same metadata and bitmap from video to video. The key was made
  of the title, artist, album, media ID and the picture's size, so it stayed the same and Home Assistant
  kept showing the first picture. It now also takes the duration and 16 pixels spread over the bitmap.

## [v0.32.0-beta.4] — 2026-11-13 (fourth test release for #83: play and pause into the session, artwork)
A **prerelease**, like the betas before. After @Ltek's test of beta.3 on a TCL (Android 11): waking,
launching and navigating worked, but play and pause did nothing in Plex.
### Changed
- **Media keys go into the app's media session.** With media session access, `POST /key` with
  `play`, `pause`, `play_pause`, `stop`, `next`, `previous`, `rewind` or `fast_forward` now calls the
  session's transport controls (`MediaController.TransportControls`), the way a phone's media
  notification controls an app. The media key event used until now reaches an app through
  `MediaSession.Callback.onMediaButtonEvent`, which acts on a key only when the app lists that action in
  its playback state. Without access it is still sent that way. `play_pause` becomes pause while
  something plays and play otherwise. `package=` picks the app's session; the answer's `via` says
  `session` or `media_key`.
### Added
- **`actions` in `/media`** (and `/state.media`): what the app says it accepts (`play`, `pause`,
  `play_pause`, `stop`, `next`, `previous`, `seek`, `rewind`, `fast_forward`), for diagnosing.
- **Artwork** (ha-pipup #61): `artKey` in `/media` changes with the picture (`null` = none), and
  `GET /media/art` returns it as JPEG (PNG with transparency), at most 600 px, with header
  `X-PiPup-Art-Key`. Bitmap or link from the session; a link is fetched by the app and never handed out.
- **`posterMode`** on `video`, `web` and `whep` (#87, thanks @rshadow): `fit`, `fill`, `stretch` or
  `center` scale the poster inside the requested area instead of letting it resize that area, so a
  4:3 snapshot no longer turns a 16:9 viewport into 4:3. Without it nothing changes.
### Fixed
- **The automatic decoder choice no longer runs on the main thread** (ha-pipup #60). Every video popup
  read the codec list there (`MediaCodecUtil`, a synchronized call); it is now read once, in the
  background, when the service starts. On a MediaTek TCL (Android 8) with live TV running, stacked
  video popups froze the app for good; whether this lock was the cause could not be checked here.
  `softwareDecoder: true` stays the sure way out on such a TV.
### Docs
- WHEP: leaving out go2rtc's STUN servers on a LAN-only setup (`webrtc: ice_servers: []`) took the first
  frame from about 5.8 s to 1.7 s for @ckegel72 (#86).

## [v0.32.0-beta.3] — 2026-11-11 (third test release for #83: `method=ok`, honest tap, wake check)
A **prerelease**, like beta.1 and beta.2. After @Ltek's test of beta.2 on a TCL (Android 11).
### Added
- **`method=ok` on `/click` and `/launch?click=`**: give the view the input focus, check that it has it,
  then press OK, the way the remote does. Android 13+ presses OK itself (`GLOBAL_ACTION_DPAD_CENTER`);
  below Android 13 an app cannot, so the answer says `"pressed": false, "key": "KEYCODE_DPAD_CENTER"` and
  the caller presses it over adb (ha-pipup does). Nothing is pressed when the view does not take the focus.
  `/state.control.okPressedBy` says `app` or `adb`.
### Fixed
- **`method=tap` is honest about where it cannot work.** Android drops a tap from an app on Android 11
  without a touchscreen and on Android 12+ without `android.hardware.faketouch` (AOSP
  `AccessibilityServiceConnection.dispatchGesture`): on the TCL every tap came back "cancelled". Most TVs
  have neither; Android 7–10 (Fire OS 7) deliver taps. `/state.control.tap` is now `false` there,
  `/state.control.tapUnavailable` says why, and `/click?method=tap` answers 501 with that reason
  instead of 500 after trying.
- **Waking is checked.** `/launch` answered `woke: true` as soon as the wake attempt was made, while the
  TCL's screen stayed off. `/launch` and `/power?state=on|off` now wait up to 3 s for the screen and
  answer what happened: `/launch` `woke` (did it come on) and `screenOn`, `/power` `reached` and
  `screenOn`. `ok` on `/power` stays "the attempt was made".
- **`null:` in `enabled_accessibility_services`**: the readme's hand-written append kept the `null` that
  `settings get` prints for an empty setting (`null:nl.rogro82.pipup/…`). Fixed in the readme;
  `install.sh`/`install.ps1` drop such entries when they change the list. Harmless before: Android skips it.

## [v0.32.0-beta.2] — 2026-11-09 (second test release for #83: tap, longer wait, `changed`)
A **prerelease**, like beta.1: neither the app's own updater nor ha-pipup offers it. Install it with
`install.sh` from the release. After @Ltek's test on a TCL (Android 11) with the new Plex app.
### Added
- **`method=tap` on `/click` and `/launch?click=`**: a short touch on the centre of the view that was
  found (`dispatchGesture`, Android 7+), for apps whose buttons accept the accessibility click and then do
  nothing. Plex (React Native) is one: `action-button-watch` was found and "clicked", but the film only
  started with a real touch or the OK key. `method=click` (the accessibility click) stays the default. The
  control service now declares `canPerformGestures`; it taps only the view it found, only while the
  request runs, under the same list. `/state.control.tap` says whether it may.
  **Coming from beta.1, run `install.sh --click <apps>` once more**: after an app update Android keeps
  binding an already enabled service with the old version's capabilities (tested: `tap: false` after the
  update, `true` after switching it off and on). `--click` now does that switch itself when the service
  is already on; until then `/click?method=tap` answers 501 with that hint.
- **`changed` in the answer**: after a press the app watches the pressed view for up to 1.5 s and says
  whether it left the screen, moved, or its app left the front (`true`), or nothing happened to it
  (`false`). A hint, not proof: a button that only changes its own label reads as `false`. The answer also
  says which `method` was used.
### Changed
- **`wait` goes up to 30 s** (was 15) on `/click` and `/launch`: a cold start of Plex (logo, profile
  screen) took longer than 10 s.
- **The control service sees the same views as `uiautomator dump`**, where people look up the ids
  (`flagIncludeNotImportantViews`, also set at runtime so an update needs no restart for it). Before, a
  view Android marks "not important for accessibility" could not be found, such as SmartTube's
  `main_image`, while the dump listed it.
- Tested on the Fire TV Stick 4K Max (Fire OS 7, Android 9): `method=tap` on SmartTube's play button
  started playback (a touch works there without a touchscreen), `changed` was `false` (the button stayed)
  and `true` after opening a video; 400 for `method=press` and `wait=31`.

## [v0.32.0-beta.1] — 2026-11-08 (test release for #83: what plays, seeking, pressing a button)
A **prerelease**: neither the app's own updater nor ha-pipup offers it. Install it with `install.sh`
from the release.
### Added
- **`GET /media`: what plays, in any app** (#83, asked by @Ltek). App, title, artist, album, state
  (`playing`/`paused`/`buffering`/`stopped`), position and duration from the active media session, so
  Netflix, YouTube, Plex, Spotify and Jellyfin all report the same way. Also in `/state.media`, and a
  change of app, state or title, or a seek, is pushed at once as event `media`. Android hands media
  sessions to an app with an enabled notification listener: `install.sh --media` grants it over adb;
  PiPup's listener reads no notifications. Without it: 501, `/state.media.access: false`. On low-RAM
  devices Android ignores the grant (`reason: low_ram`). Only sessions the app marks active are listed:
  Spotify shows up while it plays, SmartTube (inactive session) does not.
- **`POST /media/seek`**: `ms=` (absolute) or `by=` (± ms), clamped to the title; 409 when the app does
  not allow seeking.
- **`POST /click`: press a button in an app** (#83), e.g. Play on a Plex title page that a deep link
  opened. By resource id, bare name or Jetpack Compose test tag; `wait=` up to 15 s for the view to
  appear; a view that takes no click is pressed through its nearest parent that does. **`/launch`** takes
  `click=` and `wait=` to open a page and press its button in one call.
  Runs in a **separate** accessibility service, "PiPup control", off by default; the screen-off service
  keeps observing nothing. It works only in apps on a list that is set over adb only
  (`install.sh --click <apps>`, a broadcast guarded by `WRITE_SECURE_SETTINGS`), so nothing on the LAN
  can widen it. It reads a window only while a click request runs and never returns what is on screen.
  `/state.control.click` and `clickPackages` show the state. Unlike the request, the list cannot be set
  through `/settings`: that port has no login. One click at a time (a second one answers 409); only app
  windows are read.
- Tested on a Fire TV Stick 4K Max (Fire OS 7, Android 9): `install.sh --media --click`, `/media` and seeking
  with Spotify, `/click` and `/launch?click=` in SmartTube (a label pressed through its card), 403/404/400.
### Fixed
- **A release is newer than its own pre-releases** in the updater: `0.32.0` > `0.32.0-beta.1`. Before,
  the suffix counted as a fourth number, so a tester on a beta would never have been offered the final
  release.
- **`/state.permissions.accessibility` matches the whole component.** It looked at the package name
  only, so with only the new control service on, the screen-off service would have read as enabled.
  `install.sh`/`install.ps1` had the same check and now match the whole component as well.

## [v0.31.0] — 2026-11-08 (low-latency video; the app screen upright on phones)
### Added
- **`bufferMs` on video popups: an RTSP stream 1 s behind the camera instead of 3–4 s** (#79, idea, patch and
  measurements by @t476r9js8z-code). ExoPlayer waits for 2.5 s of media before it starts, and a live source can't
  catch up, so the delay stayed for the whole popup — too late to talk back through an intercom or doorbell. With
  `bufferMs` set, playback starts once that much is buffered and the buffer stays near it (clamped to
  100–10000 ms). Absent = unchanged. Meant for RTSP; `/state.lastPopup.media.bufferMs` echoes it.
### Changed
- **The app's own screen follows the device's orientation** (#80, asked by @mondomx). It was locked to landscape,
  so on a phone held upright it opened sideways; the popups already followed the screen. The status lines now wrap
  on a narrow screen. TVs are unchanged.

## [v0.30.1] — 2026-11-04 (no Install popup while Home Assistant updates)
### Fixed
- **The "PiPup x.y available" popup no longer appears when Home Assistant installs the updates by
  itself** (#76). Its Install button takes the remote's focus, so an OK meant for the app being watched
  (Plex, Prime Video) started an install, and on Android < 12 the install confirmation then took over
  the screen. ha-pipup ≥ 1.30.2 with automatic updates on says so on every request
  (`X-HA-PiPup-Auto-Update: on`); the app keeps the time of the last `on` and stays quiet for a week
  after it, so the popup comes back by itself when Home Assistant stops. Reported by @Ltek.
### Added
- `/state.update.haManaged`: true while Home Assistant installs the updates.

## [v0.30.0] — 2026-10-31 (WHEP behind basic authentication)
### Added
- **WHEP behind basic authentication**: credentials in `media.whep.uri`
  (`http://user:password@host:1984/api/webrtc?src=...`) are sent as an `Authorization: Basic` header,
  so a go2rtc with `api.username`/`api.password` works. The same goes for the tiles of a camera wall
  (`media.grid`). A URL without credentials behaves as before.

### Docs
- Readme: Android < 12 TVs update silently from Home Assistant now — ha-pipup 1.29.0 installs over ADB
  itself (also on Home Assistant OS) and 1.30.0 does it automatically at night (#76). `install.sh` stays
  for the first install and for setups without Home Assistant.

## [v0.29.2] — 2026-10-25 (full-screen edge to edge)
### Fixed
- A full-screen popup (`fullscreen: true`) now reaches the top and bottom edge exactly (#73). The media
  frame kept a fixed 3dp padding above and below, so with `padding: 0` and `borderWidth: 0` a strip of
  the popup background still showed there and the page was clipped by as much. Ordinary popups keep the
  padding and look the same. Reported by @deekay2153.

## [v0.29.1] — 2026-10-24 (full-screen popups)
### Added
- **`fullscreen: true`** on any popup (#73): the window covers the whole display, status and navigation
  bars included, with the content centred. Before, an overlay was laid out inside the system bars, so on
  a device with bars (an intercom panel, a tablet) a screen-sized page was clipped. Requested by
  @deekay2153.
### Fixed
- A full-screen camera wall (`grid.fullscreen`) uses the same full-display window, so it is no longer
  clipped by system bars either. A full-screen popup never stacks.

## [v0.29.0] — 2026-10-23 (TV control, camera wall)
### Added
- **TV control without adb**: `POST /launch` (an app by package, or a deep link), `POST /key` (media keys;
  home/back with the accessibility service), `GET|POST /volume` (level, step, mute) and `GET /apps` (what
  can be launched). `/state` gains `control` and `volume`; volume changes, also from the remote, are
  pushed as `volume_changed`, and every successful control call as `control`.
- **Camera wall**: `media.grid` shows up to nine WHEP streams in one popup, with per-tile label and poster,
  automatic or fixed columns, and `fullscreen`.
### Changed
- **No backup or device transfer of app data.** `allowBackup` was on, so the settings — including the
  push webhook URL and the stable device id — went along into Android backups and onto a new TV.
- `MIN_HA_PIPUP` 1.28.0 (the integration release that knows the new fields).

## [v0.28.0] — 2026-10-14 (camera popup look, button style, video height)
All three contributed by @pelkiegr; each option is off by default, so existing popups are unchanged.
### Added
- **Camera popup look** (#71): `liveBadge` (a "Live" pill shown on the first rendered frame, with
  `liveBadgeColor`/`liveBadgePosition`), `mediaFullBleed` (media edge to edge across the top, top corners
  rounded with the popup) and `buttonsInline` (buttons at the end of the title/message row).
- **Button style** (#70): `buttonColor`, `buttonFocusColor`, `buttonTextColor`, `buttonBorderColor`,
  `buttonCornerRadius`. Malformed colors fall back to the classic look.
- **`media.video.height`** (#69): a fixed stream-area height until the first frame, so an anamorphic NVR
  snapshot no longer makes the box jump from poster to stream.
### Fixed
- `buttonsInline` on a popup without title, message or icon put the buttons into the removed header row,
  so they never showed; they now keep their own row.

## [v0.27.0] — 2026-10-14 (popup stacking)
### Added
- **Popup stacking: `stack: "vertical"` or `"horizontal"`** (#64). A popup lines up with the other
  stacking popups at the same position instead of drawing over them. Vertical moves away from the
  top/bottom edge, horizontal away from the left/right edge; on a centred axis the stack continues
  downwards or to the right. The first popup keeps the classic place, the next ones follow with a
  12 px gap. The stack closes up when a popup goes away and is laid out again when one changes size
  (a video popup growing on its first frame). Opt-in per popup; `center` never stacks. `/state`
  echoes it as `lastPopup.stack`. Requested by @bboykaos.
### Fixed
- **Video popups keep the stream's display aspect** (#67). The box was sized from the stored
  width/height and ignored the pixel aspect ratio, so anamorphic NVR substreams (e.g. 640×360 meant
  as 4:3) showed squashed. Square-pixel streams are unchanged. Contributed by @pelkiegr.
### Docs
- Readme: "Keep the camera's keyframes under the TV's UDP buffer" — WebRTC keyframes above ~220 KB
  never decode on a box with a 256 KB `rmem_max` (Nokia 8010): the poster stays. How to measure (ffprobe
  `pkt_size` of key frames), what was measured, and that halving the bitrate does not halve the keyframe.

## [v0.26.1] — 2026-10-11 (install confirmation from the foreground)
### Fixed
- **The install confirmation is launched from a foreground Activity, with every popup off the
  screen first** (#41). On a Xiaomi projector (Android 6, MIUI installer) the system cancelled the
  confirmation before it drew anything — `INSTALL_CANCELED_BY_USER`, a MIUI error — and on a TCL
  (Android 11) it used to flash and vanish. Both times the dialog was started from a service or
  receiver while PiPup's own "Installing…" overlay was still up: MIUI refuses installs while a
  floating window is shown, and stock Android's installer ignores taps under one. Now the service
  takes every PiPup popup down, opens `MainActivity` with `ACTION_CONFIRM_INSTALL`, and the
  Activity starts the dialog with `startActivityForResult` and closes again when it returns. The
  direct start from the service remains as fallback; the confirm popup with a button only when
  even that fails. `POST /update` while a confirmation is pending relaunches it the same way.
- **A failed install is said on the TV**: "PiPup update failed" with the installer's message, for
  20 s, instead of only `update.error` in `/state`.
### Added
- `/state.update.confirmLaunch` (`trigger` auto/button/post-update, `path` foreground-activity/service,
  `activityResult`, `result`, `resultMs`): whether the dialog was refused by the system (verdict
  within milliseconds) or cancelled by a person (seconds), diagnosable without adb.

## [v0.26.0] — 2026-10-11 (center left / center right)
### Added
- **`position` 7 = CenterLeft and 8 = CenterRight** (#62, requested by @bboykaos) — the 3×3 grid is
  complete. Vertically centred, 20 px from the side edge, so `TopRight`/`CenterRight`/`BottomRight`
  stack along one side without overlapping when several popups are shown at once. Appended after the
  existing values; nothing moves for existing callers. The matching ha-pipup release is 1.25.0.
- A unit test pins the `Position` declaration order, which is the wire contract for the integer
  `position` (multipart, JSON and the ha-pipup integration all map by ordinal).
### Docs
- `/cancel`: the v0.24.0 change for a cancel without id is now marked breaking, in the readme and the
  v0.24.0 entry below.

## [v0.25.2] — 2026-10-10 (self-update on Android 6, for real)
### Fixed
- **Bundled ISRG Root X1 now loads on Android 6** (#41). The certificate was stored as a raw-string
  PEM with a leading newline; Android 6's Conscrypt only parses a stream as PEM when its first byte is
  `-`, so it tried DER and failed with `asn1_check_tlen:WRONG_TAG`. The updater silently fell back to
  the system trust store (`update.tlsFactory: platform-default: …`), which on Android < 7.1.1 lacks
  ISRG Root X1 — so neither 0.19.3 nor 0.21.1's redirect fix could take effect. The PEM is now decoded
  to DER before it reaches `CertificateFactory`, which every Android version parses.
  Diagnosed thanks to the `update.tlsFactory` field from 0.21.1 (reported by @bboykaos).
### Added
- Unit tests for the bundled root (DER starts with an ASN.1 SEQUENCE, SHA-256 fingerprint matches the
  published ISRG Root X1, parses as X.509); CI runs `testDebugUnitTest` before building.

## [v0.25.1] — 2026-10-08 (audit fixes)
### Fixed
- **Port bind failure no longer leaves the TV offline.** When `:7979` could not be bound after three
  attempts the service called `stopSelf()`, which `START_STICKY` does not undo. It now keeps running
  and the 30 s watchdog retries the bind (one attempt per tick, logged) until it succeeds.
- **Install button keeps the "Installing PiPup vX" popup up** (regression in 0.24.0). The generic
  button removal was posted right after the in-place redraw and took it down in the same frame; the
  update popup is no longer removed by its own button. Other buttons are unchanged.
- **Re-send with a new callback URL updates in place.** `sameContent` no longer compares `callback`
  (the integration sends a fresh single-use token on every show), so the view and its stream are kept;
  the button handler already reads the callback from the props on screen. Buttons still count.
- **Re-send during the exit animation keeps the popup.** A same-content re-send within the 180 ms exit
  animation was answered 200 and then removed by the animation's end. A per-popup generation counter
  stops that end action, and the exit animation is cancelled with the popup restored to rest.
- **bringToFront window failure is reported.** When adding the new window threw, the old popup was
  already gone but `/state` still listed it. It is now republished and pushed as `popup_removed`
  (`reason`: `replace_failed`).
- **Push queue is bounded.** At most 16 pushes wait (oldest dropped, logged once); the 2 s retry is
  skipped when a newer push is waiting, and a 4xx answer is not retried. Still one thread, in order.
- **Self-update cleans up after itself.** A failed install abandons its PackageInstaller session, an
  expired on-screen confirmation abandons the committed session, and a download that ends before its
  Content-Length fails as `download failed: truncated (x of y bytes)` instead of being committed.
- **Update refusals are visible.** `installLatest()` now stores every refusal in `update.lastError`
  ("no download URL", "an update is already running"); `POST /update` and the popup button log the
  outcome, including "no newer release". The reply is still `update started`.
- **Update announcement is marked only once shown.** The "update available" popup counted as shown
  before it was built; a popup that failed to build meant that version was never offered again.
- **Service stop cleans up.** `onDestroy` removes all popups (`popup_removed`, `reason`:
  `service_stopped`), clears the popup and request handlers and drops the update callback.
### Changed
- **Multipart `/notify` limits.** Bodies above 32 MB are refused before parsing; uploaded images
  above 32 MP are refused (400), larger images are downsampled so the longer side is at most
  max(4096 px, 2 × `imageWidth`). Smaller images decode at full size, as before.
- **WebView hardening.** `web` and `whep` popups set `allowFileAccess` and `allowContentAccess` to
  false; JavaScript, DOM storage, autoplay and mixed-content settings are unchanged.
- **Callback URL redacted.** logcat and the `/notify` reply show `callback=<set>` instead of the URL
  with its single-use token; every other field is echoed as before.

## [v0.25.0] — 2026-10-07 (WHEP: WebRTC without the player page)
Idea from [lapicidae/PiPup](https://github.com/lapicidae/PiPup); implemented independently.
### Added
- **`whep` media**: a WebRTC stream played straight from a WHEP endpoint (go2rtc
  `/api/webrtc?src=<stream>`). A built-in player page, loaded with the endpoint's origin as base URL
  (same-origin POST, no CORS), sends one recvonly SDP offer and plays the answer; "playing" comes from
  its own `<video>`, so the poster hands over exactly on the first frame. Fields `uri`, `width`,
  `height`, `muted` (default `true`: no audio track requested), `poster`, `transparent`. Retries with
  backoff (1, 2, 4, then every 8 s) on a failed offer or a dropped connection. The endpoint URL is
  inserted as a JSON string literal, never spliced raw into the script.
- `/state.lastPopup.mediaError`: the last stream error of the newest popup (whep), null while fine.
- WHEP timeline in logcat (`PopupView`): offer, gathering, answer, ICE, track, playing, in ms.
### Measured
- Fire TV AFTKA (Android 9), doorbell main stream, 6 alternating runs: go2rtc `stream.html` average
  3423 ms (1977–6635), **whep 2343 ms (2207–2536)**, Frigate MJPEG 906 ms. WHEP itself is done after
  ~350 ms; the rest is the camera's keyframe interval.
### Changed
- `MIN_HA_PIPUP` raised to 1.23.0 (`whep_url`).

## [v0.24.0] — 2026-10-07 (several popups at once, push, see-through popups)
Built by [David Bebawy (@davbebawy)](https://github.com/davbebawy) in his fork and adopted here with
his commits and authorship intact.
### Changed
- **Several popups at once.** Each popup `id` is its own overlay window, sized to its content. A popup
  with a new id opens beside the ones on screen (newest on top) instead of replacing them. Popups
  without an id share one slot and replace each other, as before. Same id with new content redraws in
  place and keeps its place in the stack; `bringToFront: true` opens it on top instead. Back removes
  the focused popup (one with buttons) only, and each popup has its own timer.
- `/cancel`: `?id=` removes that popup only; no id removes the popup without an id; `?all=true`
  removes every popup. **Breaking** *(note added 2026-10-10)*: a `/cancel` without id used to remove
  whatever was on screen; popups shown with an `id` now stay up unless cancelled with that `id` or
  `all=true`, and the call still answers `200`.
### Added
- `/state.popups`: every popup on screen in stack order (`id`, `position`, `duration`, `indefinite`,
  `elapsed`, `media`). `visible` and `popup` (the top one) stay for older callers.
- **Push:** `POST /settings?webhook=<url>` makes the app POST its `/state` JSON plus `event` on every
  change: `popup_shown` / `popup_replaced` (`shownId`, `replacedId`), `popup_removed` (`reason`:
  expired, cancelled, button, back, watchdog; `removedId`), `started`, `screen_on`, `screen_off`,
  `permissions`, and `settings` right after the webhook is set. One retry after 2 s, then dropped.
  `/state.push` reports support and the last result.
- `opacity` (0..1) on any popup, so live TV shows through; entrance animations fade to it.
- `transparent: true` on `web` media: the WebView paints no background, so a page with a transparent
  body floats over the TV picture.
- `GET`/`POST /settings`: persistent device settings. `updateChecks=false` stops the twice-daily
  release check on TVs without internet; `updateSource` = `github:<owner>/<repo>` (default
  `github:mhoogenbosch/PiPup`) or an `http(s)` folder with `releases.json` and the APKs (LAN mirror).
  `/state.update` reports `checksEnabled` and `source`.
- `MIN_HA_PIPUP` raised to 1.22.0: the first integration that knows the new fields and push.
### Kept from this fork
- Top/bottom center positions (0.22.0) and the self-update progress (0.23.0) carry over to the new
  per-popup windows.

## [v0.23.0] — 2026-10-03 (self-update progress)
### Added
- `/state.update` reports where a self-update is: **`phase`** (`downloading`, `installing`,
  `awaiting_confirmation`; `null` when idle) and **`progress`** (0–100 while downloading, from the
  `Content-Length` of the APK; `null` in the other phases), plus `downloadedBytes` and `totalBytes`.
  [ha-pipup v1.20.0](https://github.com/mhoogenbosch/ha-pipup/releases/tag/v1.20.0) shows this as the
  update percentage in Home Assistant. Purely additive: older integrations ignore the new fields.

## [v0.22.0] — 2026-09-30 (top and bottom center positions)
### Added
- Two popup positions: **`TopCenter` (5)** and **`BottomCenter` (6)**, centered along the top or bottom
  edge. The existing position numbers 0–4 are unchanged. Contributed by
  [@andrewm1205](https://github.com/andrewm1205) in #52; the Home Assistant side is
  [ha-pipup v1.19.0](https://github.com/mhoogenbosch/ha-pipup/releases/tag/v1.19.0) (`top_center` /
  `bottom_center`). Older apps reject these numbers, which is why ha-pipup checks the app version first.

## [v0.21.1] — 2026-09-01 (self-update TLS fix reaches the redirect hop)
### Fixed
- 0.19.3's bundled ISRG Root X1 never protected the actual download: the GitHub asset URL redirects
  (github.com → release-assets.githubusercontent.com) and `HttpURLConnection`'s automatic redirect makes a
  fresh connection that does **not** inherit the custom `SSLSocketFactory` — so the ISRG-anchored hop was
  still validated against the system store, and Android 6 kept failing with "Trust anchor not found" (#41).
  The updater now follows redirects manually (max 5 hops) and applies its trust store to every hop.
### Added
- `/state.update.tlsFactory` reports which trust store the updater uses (`composite` = system + bundled
  ISRG Root X1; `platform-default: <why>` when building it failed; `unbuilt` before the first check) — so
  a TLS problem on a remote device is diagnosable without adb.

## [v0.21.0] — 2026-08-31 (the TV tells you when the HA integration is behind)
### Added
- **Companion-version panel.** `/state` carries `haPipup`: `recommended` (the latest
  [ha-pipup](https://github.com/mhoogenbosch/ha-pipup) release, fetched alongside the hourly self-update
  check — the recommendation is by definition the latest release, nothing is maintained by hand),
  `minimum` (oldest integration that can drive this app's full API; build-time constant, now 1.17.1) and
  `connected` (ha-pipup ≥ 1.18.0 announces itself with an `X-HA-PiPup-Version` header on every request,
  including the 15-second `/state` poll). The status screen shows the same as one line: ✓ up to date,
  update available, too old, or not seen yet.

## [v0.20.1] — 2026-08-31 (the fallback cap no longer races a slow player)
### Fixed
- 0.20.0's 8-second fallback could still fade the poster into a black player shell on a slow device: on a
  TCL Google TV the page committed after 5.7 s and the cap fired at 13.7 s — occasionally just before the
  video's first frame. The watcher now reports when it *finds* a `<video>` element, and a page with one is
  exempt from the cap: its poster simply stays until the video actually plays. The cap (now 20 s) only
  remains for pages whose watcher reports nothing at all (broken or blocked JS).

## [v0.20.0] — 2026-08-31 (the poster waits for the video on web popups)
### Changed
- **On a `web_url` popup the poster now fades when the page's *video* actually plays**, not when the page
  paints. For an MJPEG/snapshot page nothing changes (its paint *is* the image — a watcher reports
  "no video" within ~0.4 s). But a player page such as go2rtc's WebRTC viewer paints its shell seconds
  before the stream flows, and 0.19.x faded the poster at that paint — leaving a black hole until WebRTC
  connected. The watcher also looks inside shadow DOM (go2rtc's `video-rtc` element) and a hard 8 s cap
  keeps a broken page from pinning the poster forever. This makes **WebRTC + poster** the best camera
  route on TVs: instant still, then near-realtime video (sub-second lag, full frame rate), with the slow
  WebRTC start-up fully masked. `firstFrameMs` now measures to actual playback on such pages.

## [v0.19.3] — 2026-08-31 (self-update works on Android 6: ISRG Root X1 bundled)
### Fixed
- **Self-update failed on Android 6 with "Trust anchor for certification path not found" (#41).** GitHub's
  release assets live on `*.githubusercontent.com`, whose TLS chain anchors on ISRG Root X1 (Let's Encrypt) —
  a root Android only ships from 7.1.1, which is why the update *check* (api.github.com, USERTrust root)
  succeeded while the *download* failed. The updater's connections now trust the system store **plus** the
  bundled ISRG Root X1, with full chain validation (no trust-all anywhere); on modern devices nothing
  changes. Integrity stays double-locked regardless: the platform refuses an update APK with a different
  signing certificate or a lower versionCode.

## [v0.19.2] — 2026-08-31 (compact buttons: the margins scale along)
### Fixed
- With `buttonSize` set, the margins **around** the buttons (including the gap between the media frame and
  the button row) stayed at the classic size while the buttons themselves shrank — a compact popup carried a
  full-size gap above its buttons. The margins now scale with the same factor as the button padding; the
  classic look (no `buttonSize`) is unchanged.

## [v0.19.1] — 2026-08-31 (button corners unclipped; `padding`; install errors visible in /state)
Field report with a screenshot (#40 follow-up) and a stuck self-update with an empty `update.error` (#41).
### Added
- **`padding`** (px): the popup's outer margin around content; the classic look is 20, `0` gives a
  near-borderless popup.
### Fixed
- **The buttons' bottom rounded corners were clipped** against the popup border: the button row had no
  bottom margin, and the popup clipped its children (which also trimmed the focus scale-up and slide
  animations at the edges). Bottom margin added; the popup and the button row no longer clip children.
- **A synchronous self-update failure was invisible.** `installLatest`'s early failures — a failed download
  (HTTP error or exception: DNS, TLS/old root store) or a `PackageInstaller` commit exception — only went to
  logcat; `/state.update.error` stayed `null` and the update just seemed to do nothing (exactly the #41
  report: Install pressed, nothing happened, `error: null`). Those paths now set `update.error`, and a
  successful commit clears it.

## [v0.19.0] — 2026-08-31 (compact buttons; entrance/exit animations; TCL keep-alive by default)
Requested (#40): smaller popups were impossible with three buttons dictating the minimum width, and an
entrance animation was wished for.
### Added
- **`buttonSize`** (sp): scales the button text and its padding together, so a popup with buttons can be
  genuinely small. Without the field the classic look is unchanged.
- **`animation`**: `fade`, `slide_left`, `slide_right`, `slide_top`, `slide_bottom` — plays when a popup is
  **built**; an update-in-place of the same popup deliberately does not re-animate (a camera popup
  re-notified every few seconds must not keep sliding in). A popup that **expires naturally** animates out
  the same way; a replace, `/cancel` or button press still tears down instantly, so 0.17.1's "200 = gone
  from `/state`" contract holds. Unknown names show instantly. `/state.lastPopup.animation` echoes it.
### Changed
- **`install.sh` / `install.ps1` enable the accessibility service by default on TCL Google TVs**
  (`--no-accessibility` / `-NoAccessibility` to opt out). Finding from issue #38: a process with a
  system-bound accessibility service sits at `oom_score_adj` 100 ("visible"), out of reach of TCL's vendor
  guard that kills and freezes background apps — a stronger and quieter keep-alive than the activity-start
  route (200). Measured on a TCL Google TV (Android 11) and confirmed on a second owner's set that had
  been dropping off for weeks. The service itself stays dormant. The README's TCL section leads with it now.

## [v0.18.1] — 2026-08-29 (the built-in chime is actually audible over HDMI)
### Fixed
- The 0.18.0 chime (0.42 s) played — logcat showed every frame delivered — but was inaudible on a Nokia 8010
  feeding a soundbar: an HDMI/eARC audio path takes a few hundred ms to open when a new stream starts, and the
  whole chime fell into that gap. The built-in `default` sound is now **1.9 s with a 300 ms silent lead-in**
  and a fuller three-note tail, at full level; the same clip, hosted as a URL, was clearly audible on that TV.
  If you use your own `sound` URL, give it a short silent lead-in too.

## [v0.18.0] — 2026-08-29 (seen over the screensaver; optional notification sound)
Requested (#34): popups were invisible while the Android TV screensaver / ambient mode was showing, and a
chime would help draw attention when someone is at the door.
### Added
- **Screensaver handling.** Measured on a Google TV (Android 11) the overlay actually sits *above* the
  `DreamActivity` and is visible — but on other builds the dream layer is higher, and Android 12+ lets a
  dream hide all app overlays (`setHideOverlayWindows`). An app cannot raise its own z-order, so the fix that
  works everywhere is to **end the screensaver when a popup arrives** (the same wake path as `POST /power`),
  so the popup shows on whatever was behind it. The service tracks `DREAMING_STARTED/STOPPED`; `/state`
  reports `dreaming`. New field **`dismissScreensaver`** (default `true`; `false` keeps the screensaver).
- **`sound`** (optional): `"default"` plays a built-in short chime, any other value is a URL/URI of an audio
  clip; **`soundVolume`** (0–1) scales it. Played once when a popup is newly built — an update-in-place of the
  same popup does **not** replay it (a motion popup re-notified every few seconds would otherwise ding
  constantly). Transient audio focus with ducking: the TV's audio dips and comes back. Like TTS this opens
  an audio path, and some Fire TVs renegotiate HDMI audio briefly when that happens — hence opt-in.
  `/state.lastPopup.sound` tells whether a sound was requested. Both fields also accepted on multipart.

## [v0.17.2] — 2026-08-29 (software video decoding where the hardware decoder breaks the TV's own picture)
Field report (Xiaomi laser projector, Android 6.0.1, Amlogic): text and snapshot popups were harmless, but
closing a **live video popup froze the HDMI source** behind it — logcat showed the Amlogic hardware decoder
(`OMX.amlogic.avc.decoder.awesome`) resetting its surface generation on release. A TCL on Android 8 was
fine. On Amlogic SoCs the MediaCodec decoder and the HDMI input share one video layer, and our decoder
being released took that layer with it. (The popup already renders into a TextureView since 0.15.1, so the
view type is not the cause; the decoder is.)
### Added
- **`softwareDecoder`** (optional) on `media.video`: `true` decodes in software (the vendor hardware decoder
  is never touched), `false` forces hardware, absent = **automatic**: software on **Android < 8** and wherever an
  **Amlogic** H.264 decoder is present, hardware everywhere else — so nothing changes on Fire TV, Google TV
  or Nokia boxes. Decoder fallback is enabled, so a failing software decoder still falls through to hardware.
  Software decoding is fine for a camera sub-stream (640×480 … 720p); a 1080p main stream may be heavy on a
  low-end projector — pick the sub-stream there. Not verified on Amlogic hardware by us (none in the fleet);
  the flag is there so the reporter can flip it either way.
### Changed
- **Orderly ExoPlayer teardown** on every device: `stop()` → detach the TextureView → `release()`, instead of a
  bare `release()` while the decoder is still bound to the surface.

## [v0.17.1] — 2026-08-29 (`/notify` and `/cancel` answer once `/state` reflects the change)
The HTTP thread used to post the popup to the main thread and reply `200` at once. Measured on a Nokia
8010, `/state` read ~20 ms after that reply still showed no popup; ~75 ms later it did. A client that
refreshes its state right after the call (the Home Assistant integration's popup sensor, since ha-pipup
1.15.1) saw the previous state and stayed stale until its next poll.
### Changed
- **`/notify` waits for the popup view to be built before answering**, so a `200` now means "the popup
  is on screen and `/state` shows it". It waits for the view, not for its media — an RTSP handshake or
  a WebView start-up never holds the reply. `/cancel` likewise answers after the popup is gone. If the
  main thread does not get to the request within 2 s (stuck UI), the reply is still `200` with
  "accepted; … still queued" rather than a hung connection.
- A popup that **fails to build now answers `500`** ("popup could not be created") instead of `200` —
  before, such a failure was only visible in logcat while the caller believed the popup was shown.
### Fixed
- **Two requests in quick succession could silently drop the second.** The hand-off to the main thread
  used the popup handler, and `createPopup`/`removePopup` clear that handler's queue
  (`removeCallbacksAndMessages(null)`) — a second `/notify` still queued behind the first was discarded
  while its caller had been told `200`. Requests now go through their own handler.

## [v0.17.0] — 2026-08-29 (poster: never an empty popup while the stream connects)
A live popup opened as an empty box for the seconds an RTSP handshake, a keyframe wait or a WebView
start-up takes — measured 5–6 s (RTSP) and ~1 s (WebView) on a Fire TV and a Nokia 8010 — exactly the
seconds that matter when someone is at the door.
### Added
- **`poster`** (optional) on `media.video` and `media.web`: URL of a still image (e.g. a camera snapshot)
  shown over the stream area the moment the popup appears and **faded out (150 ms) on the stream's first
  rendered frame** — `onRenderedFirstFrame` for video, `onPageCommitVisible` for web (deliberately not
  `onPageFinished`, which never fires for an MJPEG stream). If the poster fails to load nothing happens; if
  the stream never paints, the poster simply stays — a snapshot from seconds ago beats an empty frame, so
  there is no timeout. Update-in-place of the same popup keeps the running stream and lays no new poster
  over it. Additive: payloads without `poster` behave exactly as before.
- The stream area **takes the poster's own aspect** as soon as it is decoded (a snapshot has the camera's
  aspect), so still and live line up exactly with no size jump at hand-over. For `web` this replaces the
  caller's height hint.
- **`/state.lastPopup.firstFrameMs`**: milliseconds from popup creation to the first rendered frame of a
  video/web popup (`null` until painted). Makes the start-up cost — and the poster's gain — measurable from
  the Home Assistant diagnostics. `lastPopup.media.poster` tells whether a poster was used.

## [v0.16.0] — 2026-08-29 (all video via ExoPlayer + TextureView; VideoView removed)
Follow-through on the v0.15.1 finding: the HLS/http `video_url` path (and therefore the HA integration's
`camera_mode: stream`) still used the stock `VideoView` and had the same hardware-video-plane problem.
### Changed
- **Every `video_url` now plays through ExoPlayer rendering into a `TextureView`** — `rtsp://` (RTP over TCP
  forced), **HLS `.m3u8`** (new `media3-exoplayer-hls` module) and progressive http. Composited by the GPU
  inside the popup, so video popups **show over a film that is already playing** on every route, not only
  RTSP. The stock `VideoView` is gone, and with it its system "Can't play this video" dialog (the
  `BadTokenException` crash class) and the "can freeze concurrent live-TV playback" caveat.
- **Audio follows `muted`** on all video routes: `muted: true` (the HA integration's default) selects no
  audio track at all — opening an `AudioTrack` renegotiated HDMI audio and interrupted playback; `muted:
  false` plays the stream's audio as before.
- A failing stream is logged (`ExoPlayer error … <code>`) and never crashes the app.

## [v0.15.1] — 2026-08-29 (RTSP renders — also over video that is already playing)
v0.15.0 played RTSP but showed only the popup frame with no picture, and starting the stream blanked the
screen and interrupted the film that was playing on the TV.
### Fixed
- **RTSP renders into a `TextureView`, not a `SurfaceView`.** Measured on a Fire TV with SurfaceFlinger:
  the decoder rendered frames into the SurfaceView layer, but while another app was playing video
  (which owns the hardware video overlay plane) nothing was composited — the popup showed a transparent
  hole with the film through it, and the same popup rendered fine with no video playing. A TextureView
  is composited into the popup window by the GPU (AOSP: *"TextureView is always composited using GL"*),
  so it needs no overlay plane: RTSP now shows **moving video over a playing film**, with no black
  flash. Verified on a Fire TV (Android 9) with the film running. (Not usable for DRM content —
  irrelevant for a camera stream.)
- Popup **sized to the real video aspect** on `onVideoSizeChanged`; the size is applied to the video view,
  not the popup itself, so the popup keeps its configured position and its title/message (an interim
  build re-centred it and pushed the text out).
- The **audio track is disabled** for the RTSP popup: a camera popup needs no sound, and opening an
  `AudioTrack` switched the TV's audio output (HDMI renegotiation) and interrupted what was playing.
- Note: `camera_mode: stream` / HLS `video_url` still use the stock `VideoView` (a SurfaceView) and keep
  the known caveat of contending with video already playing; RTSP is the path that does not.

## [v0.15.0] — 2026-08-28 (RTSP video via ExoPlayer; remote passes through on Android <8)
Field report: a direct `video_url: "rtsp://…"` didn't play (`MediaPlayer` error 1,-2147483648 / "No content
provider") on Android 6 and 8, though it works in Alex Savin's separate app. Also on Android 6.0.1 the
remote's D-pad/Back/Home were swallowed by a popup until it expired.
### Added
- **RTSP playback via ExoPlayer (media3).** `rtsp://` / `rtsps://` `video_url`s now play through ExoPlayer's
  RTSP module (RTP-over-TCP forced — UDP is unreliable on Wi-Fi) instead of the stock `VideoView`, which
  cannot play RTSP reliably. Everything else (http/HLS, `camera_entity`) stays on `VideoView`, and the
  media3 classes only load when an rtsp URL is actually shown — no impact on other popups or devices.
### Fixed
- On Android < 8 a button-less popup (`TYPE_SYSTEM_ALERT`) could swallow the remote's D-pad/Back/Home
  until it expired; it now also sets `FLAG_NOT_TOUCHABLE`, so it is fully input-transparent and keys reach
  the app behind it. Android 8+ (`TYPE_APPLICATION_OVERLAY`) already passed input through and is unchanged.

## [v0.14.3] — 2026-08-28 (self-update installs the newest release, not the last-checked one)
Field report: a TV running v0.13.0 was asked to update while v0.14.2 was out, and installed v0.14.0.
### Fixed
- The `/update` endpoint skipped its GitHub check whenever the **cached** release tag was already
  newer than the running build (`if (!UpdateManager.updateAvailable) UpdateManager.check()`).
  `installLatest()` then used the `downloadUrl` that the previous check had cached, so a cache from
  before a newer release handed the installer that older APK. The skip only pays off while the cache
  is fresh — which it is precisely *not* on a TV that has been behind for a while, and that is the
  one case where this endpoint gets used. **The check now always runs on an install request.** A
  failed check (offline, GitHub's anonymous 60/h rate limit) leaves the previous cache untouched, so
  it still falls back to a known older release rather than doing nothing.
- `UpdateManager.installLatest()` now documents that it installs the last *checked* release rather
  than whatever is newest on GitHub at that moment — the name suggests otherwise and that is what
  made the behaviour above easy to miss.

## [v0.14.2] — 2026-08-28 (no crash on a failing direct video_url / RTSP stream)
Field report (Android 6.0.1 projector): a direct `video_url: "rtsp://…"` crashed the app instantly.
### Fixed
- `VideoView` shows its built-in "Can't play this video" `AlertDialog` on any playback error or stall
  (common with direct `rtsp://` URLs). This overlay runs from a `Service` with no activity window
  token, so `Dialog.show()` threw `WindowManager$BadTokenException` and crashed the app. Added an
  `OnErrorListener` that returns `true` (error handled → no dialog), so a failing/stalling stream can
  no longer crash PiPup — the popup just stays hidden and is removed by its own duration timer.
  Affects any Android version; surfaced by a direct RTSP stream.

## [v0.14.1] — 2026-08-28 (fix Android 6/7 crash on first request)
Field report: on Android 6.0.1 the app crashed at the first HTTP request with
`NoClassDefFoundError: java.lang.BootstrapMethodError` from inside Jackson's `ObjectMapper`.
### Fixed
- `java.lang.BootstrapMethodError` only exists from Android 8.0 (API 26). Jackson references it in
  `ExceptionUtil` from **2.14.0** onward, so `ObjectMapper` fails to load on API 23–25 and crashes the
  request thread (`/state`, `/notify`, …) — which made v0.14.0 unusable on the very Android 6 devices it
  was meant to support. **Jackson pinned back to 2.13.5** (the last line without that reference);
  `kotlin-reflect` pinned to the project Kotlin version so it matches the stdlib. No API change.

## [v0.14.0] — 2026-08-27 (runs on Android 6.0.1 / API 23)
Reported: install failed with `INSTALL_FAILED_OLDER_SDK` on projectors running Android 6.0.1.
### Changed
- **`minSdk` lowered from 24 to 23**, so the app installs on Android 6.0.1 (API 23) — e.g. the
  Android that ships on many projectors.
- **Overlay window type on Android < 8** now uses `TYPE_SYSTEM_ALERT` (draws over other apps with the
  overlay permission and can take input focus, so buttons work) instead of `TYPE_TOAST` (shows but
  never focuses, and was restricted from Android 7.1). No effect on Android 8+ devices, which use
  `TYPE_APPLICATION_OVERLAY`.
- **`leanback` feature is no longer required** and the launcher activity also declares the normal
  `LAUNCHER` category, so plain-Android devices (not just Android TV) install it and get an icon.

The rest of the code was already version-guarded (foreground service, notification channel, screen
wake via the pre-8.1 window flags, direct-boot prefs, self-update). Verified to build; runtime on
Android 6 depends on the device.

## [v0.13.0] — 2026-08-25 (an icon beside the title and message)
Requested (#19): show an icon next to the popup's title/message, notification-style.
### Added
- Optional **`icon`** field (an image URL, loaded like other media) shown beside the title/message block,
  with **`iconPosition`** `left` (default) or `right` and **`iconWidth`** (pixels, default 96). Available
  on both the JSON and multipart `/notify` endpoints. The text now sits in a column next to the icon; the
  media image stays below, and a media-only popup drops the empty header row.

## [v0.12.2] — 2026-08-24 (visible focus on multi-button popups)
Reported (#18): on a popup with multiple buttons, D-pad navigation worked — the correct button fired —
but nothing on screen showed which button was focused, so it looked unresponsive.
### Fixed
- In an overlay window the platform button background carries no focus state, so moving focus with the
  remote was invisible. Each button now has an explicit **focused/unfocused background** (a bright fill
  when focused, a subtle translucent one otherwise) plus a small **scale bump** on focus, and the first
  button takes focus when the popup appears — so there is a highlight from the start.

## [v0.12.1] — 2026-08-24 (a remote-initiated update no longer stalls invisibly)
Field report: pressing Install in Home Assistant for a sleeping Fire TV (Android 9) did nothing visible,
and afterwards it only said an update was already running.
### Fixed
- Android < 12 cannot install without an on-screen confirmation (the install permission does not change
  that). The app already turns that into a popup with a button, but it did **not wake the screen** — so
  on a sleeping TV the confirmation sat on a black screen and the update stalled invisibly. The app now
  **wakes the screen** when a confirmation is pending, so one remote press finishes it.
- The stalled state (`installing: true`) used to linger for 15 minutes after an unconfirmed attempt. The
  pending install is now **released as soon as its confirmation popup goes away** unconfirmed, so the
  update can be retried immediately.
- `/state.update` gained **`pendingUserAction`** (waiting for the on-screen confirmation) and **`silent`**
  (false on Android < 12, where an install cannot complete without a remote press), so a controller can
  say "confirm on the TV" instead of a bare "installing".

## [v0.12.0] — 2026-08-24 (comes back after a silent power-cut boot)
Field report: after a mains power cut and restore, if the TV boots to standby without being turned on
and is later woken over ADB, PiPup never starts — the connectivity sensor stays offline until the app
is opened by hand from the app drawer.
### Fixed
- **Root cause:** `BOOT_COMPLETED` — which the app already listens for to restart itself — is only
  broadcast once the device reaches a fully started, unlocked user session. A TV that boots to standby
  after a power restore never reaches that point, and waking it over ADB does not re-fire the boot
  broadcast, so the service stayed down.
- The boot receiver **and** the service are now `directBootAware` and also listen for
  **`LOCKED_BOOT_COMPLETED`** (plus `QUICKBOOT_POWERON` for OEM fast-boot). These fire in the early
  locked-boot phase, before turn-on, so the service starts on a silent power-restore boot too.
- App preferences (the stable device id and version markers — none of them sensitive) moved to
  **device-protected storage** so they are readable during direct boot; the existing file is migrated
  once, so the device id — and therefore the Home Assistant unique_id — stays the same.

## [v0.11.1] — 2026-08-23 (a Fix button that doesn't lie on locked-down TVs)
Field report from a TCL Smart TV Pro (Android 11): the self-update permission stayed missing no matter
what, and the `/permissions/diagnose` output showed why — `opModes.installPackages: "errored"`.
### Fixed
- When an app-op is in a device-**blocked** state (`errored`/`ignored`) — some TVs lock "install
  unknown apps" for sideloaded apps at the system level, like Samsung's Auto Blocker — the permission
  screen opens but the toggle will not stick. The app no longer offers a Fix button that leads nowhere:
  it shows the **adb command with a "this TV blocks it" note** instead (status screen), and
  `POST /permissions/fix` answers **501** with that reason + command rather than opening a dead screen.
  A neutral `default` op (the normal case) still gets the on-screen Fix button.

## [v0.11.0] — 2026-08-23 (visible updates, and a confirmation that can actually be confirmed)
Field report: pressing Install in Home Assistant made "a screen flash by" on the TV and then nothing.
Diagnosed on hardware: on Android < 12 the installer's confirmation dialog, launched blind from a
background receiver, flashes and vanishes (TCL, Android 11) — the session then waits forever on a
dialog nobody can reach. On Android 12+ the install is silent and over in seconds, so nothing ever
acknowledged the button press.
### Added
- **"Installing PiPup vX…" popup** (with countdown bar) when an update starts via `POST /update` or
  the app's own update popup.
- **Confirmation popup with a button** when the installer demands on-screen confirmation
  (Android < 12): pressing OK launches the system dialog from a *visible window*, so it keeps focus
  instead of flashing away. Repeatable — `POST /update` while a confirmation is pending shows the
  popup again instead of answering "already running".
- **"PiPup updated to vX" popup** after the app replaced itself (screen on only; suppressed on the
  very first run of a version that introduces the marker).
### Notes
- These flows run in the *new* version, so they become visible from the next update cycle onward —
  updating *to* 0.11.0 still uses the old, silent code.

## [v0.10.2] — 2026-08-23 (diagnose: raw app-op modes)
Field follow-up: a TV whose *Install unknown apps* screen shows **Allowed** while the app reports the
self-update permission as MISSING. Those two really can disagree, and the boolean could not say why.
### Added
- `/permissions/diagnose` now reports the **raw app-op modes** (`opModes`) for the install and overlay
  grants. The interesting value is `default` — the state every reinstall resets to, for which
  `canRequestPackageInstalls()` answers **false** on the devices measured here, whatever a Settings
  toggle may show. Also new: `installCheckError` (a swallowed exception in the check used to be
  indistinguishable from a revoked permission), `user` (app-ops are per profile — a Settings screen
  viewed under another profile shows that profile's state) and `targetSdk`.

## [v0.10.1] — 2026-08-22 (security/robustness audit)
Full audit of the fork (all findings verified against a concrete failure scenario before fixing).
### Security
- **Request bodies are now capped at 256 KB.** `/notify` allocated a buffer of whatever
  `Content-Length` claimed — one LAN request with a large header (or an unbounded chunked body) was an
  out-of-memory crash of the service. Verified on hardware: a 900 MB Content-Length now gets HTTP 400
  and the service stays up.
### Fixed
- **Popups longer than ~24.8 days vanished instantly**: the removal delay was computed as `Int * 1000`
  before widening to `Long`, so it overflowed negative and removed the popup immediately.
- **A self-update whose on-TV confirmation was never accepted blocked all future updates** until a
  service restart: the "installing" flag never cleared. It is now a deadline (15 min) — an abandoned
  attempt can be replaced.
- **Every snapshot popup leaked one file descriptor** (`BitmapFactory.decodeStream` does not close its
  stream); a corrupt upload now also gets a clean error instead of a null bitmap.
- Removed the dead `CONNECTIVITY_CHANGE`/`WIFI_STATE_CHANGED` manifest filters: Android has not
  delivered those broadcasts to manifest receivers since API 24/26, so the suggested
  start-on-network-change never happened on any supported device.

## [v0.10.0] — 2026-08-22 (status screen: calm, readable, and honest about what is optional)
All three from one field report (HA forum).
### Changed
- **Screen on/off is no longer presented as a problem.** A TV without the power grants showed a
  permanent yellow *MISSING* with a Fix button — for a feature that is entirely optional — and its
  owner understandably kept pressing it through disables, enables and reboots. The two power routes
  (device admin / accessibility) are now ONE calm line: green *configured (via …)* when either route
  works, neutral *optional, not configured* with a short explanation when neither does. Required
  permissions (overlay, self-update) keep the loud treatment.
- **The permission panel starts mid-screen** instead of at the bottom edge: compact logo/status header,
  and the panel gets the whole lower half, so on most devices nothing needs scrolling.
- **Bigger text** (18sp headline, 15sp explanation, 14sp adb command — was 14/12/11): this is a
  10-foot UI and the old sizes were reported as "very difficult to see".

## [v0.9.1] — 2026-08-19 (device admin: report what is observable)
### Fixed
- `permissions.deviceAdmin` reported `null` on a Fire TV stick (AFTKRT, Android 11) whose admin is
  registered and whose `lockNow()` works — because `hasSystemFeature(FEATURE_DEVICE_ADMIN)` is false
  there. `/state` then contradicted itself: `power.sleepMethod: "device_admin"` next to
  `permissions.deviceAdmin: null`. An active admin is proof and now outranks the flag; `null` means
  only "not active, and no sign the platform supports it".
- The fix button for device admin no longer hides behind that flag either. Measured, the flag is wrong
  in both directions (false where admins register, and reported true on Fire OS 9), so the honest
  filter is the placeholder check that already refuses Fire OS's `CTSDummyDeviceAdminActivity`.

## [v0.9.0] — 2026-08-19 (diagnose why a fix button did not appear)
Answer to a field report that the permission fix "does not work". Two causes, both invisible from the
outside, plus the endpoint to see them.
### Added
- **`GET /permissions/diagnose`** — per permission the intent action, the activity that resolves it,
  whether that activity is a vendor placeholder, whether it is fixable and the adb command; plus
  `sdk`/`device`, `deviceAdminSupported`, `backgroundLaunchExempt`, `activityVisible` and `lastFix`
  (what the previous attempt did and how it ended). Reachable over HTTP, so a bug report can carry facts
  instead of a symptom — the people who hit this are holding a remote, not a shell. The Home Assistant
  integration puts the whole block in its diagnostics download.
- `<queries>` declarations for the four settings intents.
### Fixed
- **A fix requested while the overlay permission was missing did nothing and reported success.** From
  Android 10 on, starting an activity from the background needs an exemption; holding
  `SYSTEM_ALERT_WINDOW` is one, a foreground service explicitly is not — so the permission you most
  want a button for is the one whose absence takes the button away, and the platform drops the launch
  silently. `/permissions/fix` now checks up front and answers **501** with a `reason` naming the way
  out: open PiPup on the TV (a visible window is another exemption) and use the button there, or use
  adb. Verified all three ways on a TCL Google TV.
- **Working screens were reported as unavailable on some devices.** The placeholder check used
  `resolveActivity()`, which on Android 11+ is a query and is filtered by package visibility, while
  `startActivity()` is not. Without `<queries>`, any device whose `forceQueryable` list omits Settings
  hid a perfectly good button. An unresolved intent now counts as *worth trying*; only a recognised
  placeholder (`CTSDummy…`, `frameworkpackagestubs…`) is refused. A Google TV here lists 184
  `forceQueryable` packages including Settings, which is why this never showed up in testing.
- The "is my window visible" check was a boolean set by `MainActivity`, so the wake step — which
  launches `WakeActivity` in front of it — made a fix request refuse itself one step before launching.
  The platform's exemption is per app, so it is now a counter over all activities.

## [v0.8.1] — 2026-08-17 (don't wake the TV for a fix it cannot show)
### Fixed
- `POST /permissions/fix` woke the TV **before** checking whether the requested screen exists on that
  device, so a request that was going to answer 501 anyway still switched a TV on. Seen minutes after
  0.8.0 shipped: a failing `pipup.fix_permission` from Home Assistant, aimed at a Fire TV where the
  overlay screen is a CTS placeholder, woke a TV in another room and left it on. The capability check
  now runs first. Verified on a sleeping Fire TV stick — 501 with the adb command, TV stays asleep.

## [v0.8.0] — 2026-08-17 (permission screen with fix buttons)
### Added
- The status screen on the TV lists every permission with its real state and puts a **Fix** button next
  to the missing ones, jumping straight to the system screen where it is granted — operable with the
  remote, no adb prompt needed.
- `POST /permissions/fix` does the same from a controller: no argument for the app's own overview,
  `?what=next` for the first missing one, `?what=overlay` for a specific one. The TV is woken first.
### Changed
- Placeholder intent handlers are treated as **absent**. Every Android build must resolve these intents
  to pass Google's compatibility suite, so "is there an activity for this?" answers yes even where
  nothing happens (Fire OS returns `CTSDummyIntentHandler`, Google TV `frameworkpackagestubs.Stubs`).
  Where the screen is fake the app shows the adb command instead, `/state` reports it as
  `permissions.fixable`, and `/permissions/fix` answers **501** with the command in its body.
- The app still cannot *grant* anything itself — these are app-ops, shell/system territory. It can only
  walk someone to the exact spot, which was the missing half.

## [v0.7.0] — 2026-08-17 (border styling, screen on/off, installers)
### Added
- **Custom border styling** on `/notify`: `borderColor`, `borderWidth`, `cornerRadius`. Each overrides
  *its part* of the `urgency` preset, so `urgency: critical` + `borderWidth: 2` is a thin red border and
  `borderWidth: 0` removes the preset's frame. `cornerRadius` works on borderless popups too.
- **Screen on/off** — `POST /power?state=on|off|toggle`. No second integration (ADB, HDMI-CEC) for
  "wake the TV, then show something". *on* works out of the box; *off* needs a one-time grant per device
  (device admin, or an accessibility fallback for boxes without the device-admin feature).
  `/state` publishes `power.canSleep` and `power.sleepMethod`; `/power` answers **501** where the device
  cannot, so a client can hide the control instead of offering a dead one.
- **Permission reporting** in `/state` (`permissions.overlay`, `installPackages`, vendor `autoStart`,
  `deviceAdmin`, `accessibility`) plus a warning on the TV's status screen when the overlay permission is
  missing — until now that failure was invisible: every popup was answered with HTTP 200 and nothing
  appeared.
- **Installers** `install.sh` / `install.ps1` with `--power`, `--accessibility` and a TCL `--wake` flag.
### Changed
- The multipart path learned `borderColor`/`borderWidth`/`cornerRadius` plus `urgency` and `showProgress`,
  which it silently ignored before, so uploaded snapshots can be styled too.
- An unparseable color falls back to its default instead of dropping the whole popup.
### Notes
- Verified on hardware: a Fire TV stick (Fire OS, Android 9) sleeps via device admin; a Nokia Streaming
  Box 8010 (Android 14) has no device-admin feature at all and sleeps via the accessibility route.
- If you script the accessibility grant yourself: **append** to `enabled_accessibility_services`, don't
  overwrite it — replacing the value disables other accessibility services.

## [v0.6.2] — 2026-07-28 (the service restarts itself after an update)
### Fixed
- The app listens for `MY_PACKAGE_REPLACED`, so the service comes back by itself after a self-update
  instead of staying down until someone opened the app.

## [v0.6.1] — 2026-07-27 (crash fix on repeated start requests)
### Fixed
- `startForeground()` is now called on *every* start command, not just the first — Android kills a
  foreground service that skips it.

## [v0.6.0] — 2026-07-27 (self-update from GitHub releases)
### Added
- The app can update itself from the GitHub releases of this fork.

## [v0.5.0] — 2026-07-27 (status screen & last popup in /state)
### Added
- A status screen on the TV, and the last popup exposed in `/state`.

## [v0.4.0] — 2026-07-26 (lazy TTS & robust webserver start)
### Fixed
- TTS is initialised lazily and the webserver survives a rough start.

## [v0.3.2] — 2026-07-19 (thread-safety & callback fixes)
### Fixed
- Thread-safety around the popup queue and the button callbacks.

## [v0.3.1] · [v0.3.0] — 2026-07-12
### Added
- Popup buttons, progress bar and the `urgency` presets (`info`/`warning`/`critical`).

## [v0.2.0] – [v0.2.6] — 2026-07-03 … 2026-07-11
### Added
- The first fork releases: `/state` endpoint with popup visibility and screen state, a popup counter,
  the dismiss watchdog (`watchdogCleanups`), and the groundwork the later versions build on.

[v1.3.0-beta.2]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.3.0-beta.2
[v1.3.0-beta.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.3.0-beta.1
[v1.2.1-beta.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.2.1-beta.1
[v1.2.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.2.0
[v1.2.0-beta.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.2.0-beta.1
[v1.1.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.1.0
[v1.1.0-beta.8]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.1.0-beta.8
[v1.1.0-beta.7]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.1.0-beta.7
[v1.1.0-beta.6]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.1.0-beta.6
[v1.1.0-beta.5]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.1.0-beta.5
[v1.1.0-beta.4]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.1.0-beta.4
[v1.1.0-beta.3]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.1.0-beta.3
[v1.1.0-beta.2]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.1.0-beta.2
[v1.1.0-beta.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.1.0-beta.1
[v1.0.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.0.0
[v1.0.0-beta.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v1.0.0-beta.1
[v0.33.0-beta.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.33.0-beta.1
[v0.32.0-beta.5]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.32.0-beta.5
[v0.32.0-beta.4]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.32.0-beta.4
[v0.32.0-beta.3]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.32.0-beta.3
[v0.32.0-beta.2]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.32.0-beta.2
[v0.32.0-beta.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.32.0-beta.1
[v0.31.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.31.0
[v0.30.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.30.1
[v0.30.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.30.0
[v0.29.2]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.29.2
[v0.29.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.29.1
[v0.29.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.29.0
[v0.28.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.28.0
[v0.27.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.27.0
[v0.26.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.26.1
[v0.26.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.26.0
[v0.25.2]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.25.2
[v0.25.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.25.1
[v0.25.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.25.0
[v0.24.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.24.0
[v0.23.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.23.0
[v0.22.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.22.0
[v0.21.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.21.1
[v0.21.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.21.0
[v0.20.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.20.1
[v0.20.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.20.0
[v0.19.3]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.19.3
[v0.19.2]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.19.2
[v0.19.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.19.1
[v0.19.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.19.0
[v0.18.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.18.1
[v0.18.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.18.0
[v0.17.2]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.17.2
[v0.17.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.17.1
[v0.17.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.17.0
[v0.16.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.16.0
[v0.15.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.15.1
[v0.15.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.15.0
[v0.14.3]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.14.3
[v0.14.2]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.14.2
[v0.14.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.14.1
[v0.14.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.14.0
[v0.13.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.13.0
[v0.12.2]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.12.2
[v0.12.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.12.1
[v0.12.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.12.0
[v0.11.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.11.1
[v0.11.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.11.0
[v0.10.2]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.10.2
[v0.10.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.10.1
[v0.10.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.10.0
[v0.9.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.9.1
[v0.9.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.9.0
[v0.8.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.8.1
[v0.8.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.8.0
[v0.7.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.7.0
[v0.6.2]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.6.2
[v0.6.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.6.1
[v0.6.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.6.0
[v0.5.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.5.0
[v0.4.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.4.0
[v0.3.2]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.3.2
[v0.3.1]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.3.1
[v0.3.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.3.0
[v0.2.6]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.2.6
[v0.2.0]: https://github.com/mhoogenbosch/PiPup/releases/tag/v0.2.0
