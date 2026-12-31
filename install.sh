#!/usr/bin/env bash
#
# PiPup installer: does the whole sideload dance for one or more Android TVs, including
# the app-ops an app is not allowed to grant itself.
#
#   ./install.sh 192.168.1.10 192.168.1.11
#   ./install.sh --power --apk PiPup.apk 192.168.1.10
#
# Without --apk the latest release APK is downloaded from GitHub.
#
# Why a script and not something inside the app: SYSTEM_ALERT_WINDOW and
# REQUEST_INSTALL_PACKAGES are app-ops, and only adb/shell or the system can set them.
# Every reinstall resets them, which is exactly the trap this script exists to avoid.

set -uo pipefail

PACKAGE="nl.rogro82.pipup"
ADMIN_COMPONENT="$PACKAGE/.AdminReceiver"
ACCESSIBILITY_COMPONENT="$PACKAGE/$PACKAGE.PiPupAccessibilityService"
CONTROL_COMPONENT="$PACKAGE/$PACKAGE.PiPupControlService"
MEDIA_COMPONENT="$PACKAGE/$PACKAGE.MediaListenerService"
REPO="mhoogenbosch/PiPup"
PORT=7979

APK=""
GRANT_POWER=0
GRANT_ACCESSIBILITY=0
NO_ACCESSIBILITY=0
FORCE_UNINSTALL=0
WAKE=0
GRANT_MEDIA=0
CLICK_PACKAGES=""
CLICK_SET=0
NO_CLICK=0
GRANT_APPS=0
GRANT_WATCH_NEXT=0
SCREEN=0
SCREEN_TOKEN=""
NO_SCREEN=0
DEVICES=()

usage() {
    cat <<EOF
Usage: $0 [options] <tv-ip[:port]> [tv-ip ...]

Options:
  --apk <file>        APK to install (default: download the latest release)
  --power             also grant device admin, so POST /power?state=off works
  --accessibility     also enable the app's accessibility service: the screen-off
                      fallback where device admin cannot reach standby. On TCL
                      Google TVs this is ON BY DEFAULT, because a system-bound
                      accessibility service is what keeps the process alive there
                      (oom_score_adj 100, out of the vendor guard's reach)
  --no-accessibility  do not enable it, not even on TCL
  --media             give access to the active media sessions (app >= 1.0.0):
                      GET /media shows what plays in any app, POST /media/seek
                      jumps to a time. Ignored by Android on low-RAM devices
  --click <packages>  let PiPup press buttons in these apps (comma-separated, e.g.
                      com.plexapp.android; app >= 1.0.0): enables the separate
                      "PiPup control" accessibility service and sets the list.
                      Other apps stay refused
  --no-click          switch the control service off and clear that list (that
                      also stops the screenshot, unless --screen is given too)
  --apps              give usage access (app >= 1.0.0): /state then says which app
                      is in front, also when nothing plays. Package names only
  --watch-next        let PiPup read the Watch Next row (app >= 1.1.0-beta.5, needs
                      --apps too): /media then has the title, episode and poster of
                      the app in front when it publishes no media session (Plex)
  --screen            switch GET /screen.jpg on (app >= 1.0.0, Android 11+): a
                      picture of the screen for a request that carries the token.
                      Enables the "PiPup control" service and sets a new random
                      token, which is printed once. Off by default
  --screen-token <t>  like --screen, with your own token (16-128 of A-Z a-z 0-9 _ -)
  --no-screen         switch the screenshot off (clears the token)
  --force-uninstall   uninstall first when the signature differs
                      (WARNING: wipes the app's stable device id, so Home Assistant
                      sees a new device)
  --wake              wake the TV and start the app in the foreground instead of
                      starting the service in the background. Needed on TCL Google
                      TVs, whose vendor guard freezes a background-started service;
                      elsewhere it just switches the TV on for no reason
  -h, --help          this text

Requires adb on your PATH, and adb debugging enabled on the TV.
EOF
}

log()  { printf '%s\n' "$*"; }
ok()   { printf '  \033[32m✓\033[0m %s\n' "$*"; }
warn() { printf '  \033[33m!\033[0m %s\n' "$*"; }
err()  { printf '  \033[31m✗\033[0m %s\n' "$*"; }

while [ $# -gt 0 ]; do
    case "$1" in
        --apk)              APK="${2:?--apk needs a file}"; shift 2 ;;
        --power)            GRANT_POWER=1; shift ;;
        --accessibility)    GRANT_ACCESSIBILITY=1; shift ;;
        --no-accessibility) NO_ACCESSIBILITY=1; shift ;;
        --force-uninstall)  FORCE_UNINSTALL=1; shift ;;
        --wake)             WAKE=1; shift ;;
        --media)            GRANT_MEDIA=1; shift ;;
        --click)            CLICK_PACKAGES="${2?--click needs a package list}"; CLICK_SET=1; shift 2 ;;
        --no-click)         NO_CLICK=1; shift ;;
        --apps)             GRANT_APPS=1; shift ;;
        --watch-next)       GRANT_WATCH_NEXT=1; shift ;;
        --screen)           SCREEN=1; shift ;;
        --screen-token)     SCREEN_TOKEN="${2:?--screen-token needs a token}"; SCREEN=1; shift 2 ;;
        --no-screen)        NO_SCREEN=1; shift ;;
        -h|--help)          usage; exit 0 ;;
        -*)                 err "unknown option: $1"; usage; exit 2 ;;
        *)                  DEVICES+=("$1"); shift ;;
    esac
done

if [ ${#DEVICES[@]} -eq 0 ]; then
    usage
    exit 2
fi
# the list goes into a remote shell command: package names only
case "$CLICK_PACKAGES" in
    *[!A-Za-z0-9._,]*) err "--click: only package names, separated by commas"; exit 2 ;;
esac
# the token goes into a remote shell command too, and the app accepts nothing else
if [ "$SCREEN" -eq 1 ] && [ "$NO_SCREEN" -eq 1 ]; then
    err "--screen and --no-screen together"; exit 2
fi
if [ -n "$SCREEN_TOKEN" ]; then
    case "$SCREEN_TOKEN" in
        *[!A-Za-z0-9_-]*) err "--screen-token: only A-Z a-z 0-9 _ -"; exit 2 ;;
    esac
    if [ ${#SCREEN_TOKEN} -lt 16 ] || [ ${#SCREEN_TOKEN} -gt 128 ]; then
        err "--screen-token: 16 to 128 characters"; exit 2
    fi
fi

# Whether the ':'-separated list $1 holds component $2, in the full (pkg/pkg.Cls) or the
# short (pkg/.Cls) form. Matches the whole component: since 1.0.0 PiPup has two
# accessibility services, and one being on must not read as the other being on.
has_component() {
    local short="${2/\/$PACKAGE./\/.}"
    case ":$1:" in
        *":$2:"*|*":$short:"*) return 0 ;;
    esac
    return 1
}

# A component list without empty and "null" entries. `settings get` prints null when the
# setting is unset, and a hand-written append (readme before 1.0.0) kept it: null:pkg/...
clean_components() {
    printf '%s' "$1" | tr ':' '\n' | grep -vx -e '' -e 'null' | paste -sd: -
}

# Add accessibility service $2 (label $3) to the enabled list on device $1.
enable_accessibility() {
    local current merged
    current=$(adb -s "$1" shell "settings get --user 0 secure enabled_accessibility_services" 2>/dev/null | tr -d '\r')
    if has_component "$current" "$2"; then
        ok "$3 already enabled"
        return
    fi
    current=$(clean_components "$current")
    case "$current" in
        "") merged="$2" ;;
        *)  merged="$current:$2" ;;
    esac
    adb -s "$1" shell "settings put --user 0 secure enabled_accessibility_services $merged" >/dev/null 2>&1
    adb -s "$1" shell "settings put --user 0 secure accessibility_enabled 1" >/dev/null 2>&1
    ok "$3 enabled"
}

# Remove accessibility service $2 (label $3) from the enabled list on device $1.
disable_accessibility() {
    local current short kept
    current=$(adb -s "$1" shell "settings get --user 0 secure enabled_accessibility_services" 2>/dev/null | tr -d '\r')
    if ! has_component "$current" "$2"; then
        ok "$3 already off"
        return
    fi
    short="${2/\/$PACKAGE./\/.}"
    kept=$(clean_components "$current" | tr ':' '\n' | grep -vxF -e "$2" -e "$short" | paste -sd: -)
    if [ -z "$kept" ]; then
        adb -s "$1" shell "settings delete --user 0 secure enabled_accessibility_services" >/dev/null 2>&1
    else
        adb -s "$1" shell "settings put --user 0 secure enabled_accessibility_services $kept" >/dev/null 2>&1
    fi
    ok "$3 switched off"
}

command -v adb >/dev/null 2>&1 || { err "adb not found on PATH"; exit 1; }

# ---------------------------------------------------------------- APK

if [ -z "$APK" ]; then
    if [ -f PiPup.apk ]; then
        APK="PiPup.apk"
        log "Using ./PiPup.apk"
    else
        command -v curl >/dev/null 2>&1 || { err "need curl to download the APK, or pass --apk"; exit 1; }
        log "Downloading the latest release from github.com/$REPO ..."
        url=$(curl -fsSL "https://api.github.com/repos/$REPO/releases/latest" \
              | grep -o '"browser_download_url": *"[^"]*\.apk"' | head -1 | cut -d'"' -f4)
        [ -n "$url" ] || { err "could not find an APK in the latest release"; exit 1; }
        curl -fsSL -o PiPup.apk "$url" || { err "download failed"; exit 1; }
        APK="PiPup.apk"
        ok "downloaded $(basename "$url")"
    fi
fi
[ -f "$APK" ] || { err "APK not found: $APK"; exit 1; }

# ---------------------------------------------------------------- per device

failed=0

for device in "${DEVICES[@]}"; do
    case "$device" in
        *:*) target="$device"; host="${device%%:*}" ;;
        *)   target="$device:5555"; host="$device" ;;
    esac

    log ""
    log "=== $target ==="

    if ! adb connect "$target" 2>&1 | grep -qE 'connected to'; then
        err "cannot connect (adb debugging on? authorised on the TV?)"
        failed=$((failed + 1))
        continue
    fi
    adb -s "$target" wait-for-device

    # install; a signature clash means a differently-signed build (e.g. the Play Store
    # version) is installed and Android refuses to replace it in place
    out=$(adb -s "$target" install -r "$APK" 2>&1)
    if printf '%s' "$out" | grep -q 'INSTALL_FAILED_UPDATE_INCOMPATIBLE\|signatures do not match'; then
        if [ "$FORCE_UNINSTALL" -eq 1 ]; then
            warn "different signature: uninstalling first (device id is lost)"
            adb -s "$target" uninstall "$PACKAGE" >/dev/null 2>&1
            out=$(adb -s "$target" install -r "$APK" 2>&1)
        else
            err "another build of $PACKAGE is installed (different signature)."
            err "re-run with --force-uninstall, or: adb -s $target uninstall $PACKAGE"
            failed=$((failed + 1))
            continue
        fi
    fi
    if ! printf '%s' "$out" | grep -q 'Success'; then
        err "install failed: $(printf '%s' "$out" | tr '\n' ' ')"
        failed=$((failed + 1))
        continue
    fi
    ok "installed $(basename "$APK")"

    # The two app-ops that a reinstall resets and the app cannot set itself. --user 0:
    # without it appops takes the profile on screen, a kids profile for instance (#126).
    adb -s "$target" shell "appops set --user 0 $PACKAGE SYSTEM_ALERT_WINDOW allow" >/dev/null 2>&1 \
        && ok "overlay permission granted" || err "could not grant SYSTEM_ALERT_WINDOW"
    adb -s "$target" shell "appops set --user 0 $PACKAGE REQUEST_INSTALL_PACKAGES allow" >/dev/null 2>&1 \
        && ok "self-update permission granted" || warn "could not grant REQUEST_INSTALL_PACKAGES"

    # TCL only: lets Android restart the service after a low-memory kill. Every other
    # brand answers "Unknown operation string", which is fine - nothing to grant there.
    autostart=$(adb -s "$target" shell "cmd appops set --user 0 $PACKAGE android:auto_start allow" 2>&1)
    if printf '%s' "$autostart" | grep -q 'Unknown operation string'; then
        log "  · no vendor auto-start op on this device (normal outside TCL)"
    else
        ok "auto-start op granted (TCL)"
        # TCL: the vendor guard kills and freezes background apps, and the one state
        # it leaves alone is a process with a system-bound service. Enabling the app's
        # (otherwise dormant) accessibility service does exactly that: oom_score_adj
        # 100, "visible". Measured on a TCL Google TV (Android 11) and confirmed by a
        # second owner whose TV had been dropping off for weeks (issue #38).
        if [ "$NO_ACCESSIBILITY" -eq 1 ]; then
            log "  · TCL: accessibility keep-alive skipped (--no-accessibility)"
        elif [ "$GRANT_ACCESSIBILITY" -eq 0 ]; then
            log "  · TCL: enabling the accessibility service (keeps the process alive; --no-accessibility to skip)"
            GRANT_ACCESSIBILITY=1
        fi
    fi

    if [ "$GRANT_POWER" -eq 1 ]; then
        # NB: do not trust this command's output. On devices without the device-admin
        # feature (a fair number of Android TV boxes) `dpm set-active-admin` reports
        # `Success` while registering nothing at all - seen on both a Nokia Streaming
        # Box 8010 and a TCL Google TV. The real check is /state below.
        admin=$(adb -s "$target" shell "dpm set-active-admin $ADMIN_COMPONENT" 2>&1)
        if printf '%s' "$admin" | grep -qi 'Success\|now an active admin'; then
            log "  · device admin requested (verifying below)"
        else
            warn "device admin refused: $(printf '%s' "$admin" | tr '\n' ' ')"
        fi
    fi

    if [ "$GRANT_ACCESSIBILITY" -eq 1 ]; then
        enable_accessibility "$target" "$ACCESSIBILITY_COMPONENT" "accessibility fallback"
    fi

    # 1.0.0 (#83): media sessions. Android lists them for an app whose notification
    # listener is enabled; PiPup's listener reads no notifications.
    if [ "$GRANT_MEDIA" -eq 1 ]; then
        sdk=$(adb -s "$target" shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r')
        if [ "${sdk:-0}" -ge 26 ]; then
            adb -s "$target" shell "cmd notification allow_listener $MEDIA_COMPONENT" >/dev/null 2>&1
        else
            # Android < 8 has no `cmd notification allow_listener`; there the setting itself
            # is the list (from 8 on it is only a mirror, so it is not written there)
            listeners=$(adb -s "$target" shell "settings get --user 0 secure enabled_notification_listeners" 2>/dev/null | tr -d '\r')
            if ! has_component "$listeners" "$MEDIA_COMPONENT"; then
                case "$listeners" in
                    null|"") merged="$MEDIA_COMPONENT" ;;
                    *)       merged="$listeners:$MEDIA_COMPONENT" ;;
                esac
                adb -s "$target" shell "settings put --user 0 secure enabled_notification_listeners $merged" >/dev/null 2>&1
            fi
        fi
        if [ "$(adb -s "$target" shell getprop ro.config.low_ram 2>/dev/null | tr -d '\r')" = "true" ]; then
            warn "low-RAM device: Android gives no app access to media sessions here"
        else
            log "  · media session access requested (verifying below)"
        fi
    fi

    # 1.0.0 (#88): usage access, for `foreground` in /state. A TV has no screen for it.
    if [ "$GRANT_APPS" -eq 1 ]; then
        adb -s "$target" shell "appops set --user 0 $PACKAGE GET_USAGE_STATS allow" >/dev/null 2>&1 \
            && log "  · usage access requested (verifying below)" || warn "could not grant GET_USAGE_STATS"
    fi

    # 1.1.0-beta.5 (#95): READ_TV_LISTINGS, for the Watch Next row of other apps.
    if [ "$GRANT_WATCH_NEXT" -eq 1 ]; then
        adb -s "$target" shell "pm grant $PACKAGE android.permission.READ_TV_LISTINGS" >/dev/null 2>&1 \
            && log "  · Watch Next access requested (verifying below)" || warn "could not grant READ_TV_LISTINGS (app older than 1.1.0-beta.5?)"
    fi

    # 1.0.0 (#83): the separate "PiPup control" service and the apps it may press in.
    # The list can only be set like this (adb), never over the LAN.
    # 1.0.0 (#89): the same service takes the picture for GET /screen.jpg.
    if [ "$CLICK_SET" -eq 1 ] || [ "$SCREEN" -eq 1 ]; then
        current=$(adb -s "$target" shell "settings get --user 0 secure enabled_accessibility_services" 2>/dev/null | tr -d '\r')
        if has_component "$current" "$CONTROL_COMPONENT"; then
            # Switch it off and on again. After an app update Android keeps binding an
            # enabled service with the old version's capabilities: beta.1 -> beta.2 had no tap.
            # The same goes for the screenshot capability.
            disable_accessibility "$target" "$CONTROL_COMPONENT" "control service, restarting:"
            sleep 2
        fi
        enable_accessibility "$target" "$CONTROL_COMPONENT" "control service"
    elif [ "$NO_CLICK" -eq 1 ]; then
        disable_accessibility "$target" "$CONTROL_COMPONENT" "control service"
    fi
    [ "$NO_CLICK" -eq 1 ] && CLICK_PACKAGES=""
    if [ "$CLICK_SET" -eq 1 ] || [ "$NO_CLICK" -eq 1 ]; then
        result=$(adb -s "$target" shell "am broadcast -f 0x20 -n $PACKAGE/.ControlConfigReceiver -a $PACKAGE.SET_CLICK_PACKAGES --es packages '$CLICK_PACKAGES'" 2>&1 | tr -d '\r')
        if printf '%s' "$result" | grep -q 'result=1'; then
            allowed=$(printf '%s' "$result" | grep -o 'data="[^"]*"' | cut -d'"' -f2)
            ok "click allowed in: ${allowed:-no app}"
        else
            err "could not set the click list (app older than 1.0.0?): $(printf '%s' "$result" | tr '\n' ' ')"
        fi
    fi

    # 1.0.0 (#89): the token that switches GET /screen.jpg on; empty switches it off.
    # Like the click list it can only be set like this (adb), never over the LAN.
    if [ "$SCREEN" -eq 1 ] || [ "$NO_SCREEN" -eq 1 ]; then
        token=""
        if [ "$SCREEN" -eq 1 ]; then
            token="$SCREEN_TOKEN"
            [ -n "$token" ] || token=$(LC_ALL=C tr -dc 'A-Za-z0-9' </dev/urandom | head -c 32)
            sdk=$(adb -s "$target" shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r')
            [ "${sdk:-0}" -ge 30 ] || warn "Android older than 11: this TV cannot take a screenshot"
        fi
        result=$(adb -s "$target" shell "am broadcast -f 0x20 -n $PACKAGE/.ControlConfigReceiver -a $PACKAGE.SET_SCREEN_TOKEN --es token '$token'" 2>&1 | tr -d '\r')
        case "$result" in
            *'data="on"'*)
                ok "screenshot on: GET http://$host:$PORT/screen.jpg"
                if [ -z "$SCREEN_TOKEN" ]; then
                    log "    token (shown once, keep it): $token"
                    log "    curl -H 'X-PiPup-Token: $token' -o screen.jpg http://$host:$PORT/screen.jpg"
                fi ;;
            *'data="off"'*) ok "screenshot off" ;;
            *) err "could not set the screenshot token (app older than 1.0.0?): $(printf '%s' "$result" | tr '\n' ' ')" ;;
        esac
    fi

    # Bring the service up. Deliberately NOT via the activity by default: a
    # foreground-service start does not touch what is on screen, while waking a
    # sleeping TV to install an app is exactly what you do not want on a set of
    # them at once. --wake is for TCL Google TVs, where the vendor guard freezes a
    # service that was started from the background - there the activity path is the
    # working one, and a dreaming device needs the key event first or `am start` hangs.
    if [ "$WAKE" -eq 1 ]; then
        adb -s "$target" shell "input keyevent KEYCODE_WAKEUP" >/dev/null 2>&1
        adb -s "$target" shell "input keyevent KEYCODE_HOME" >/dev/null 2>&1
        adb -s "$target" shell "am start -n $PACKAGE/.MainActivity" >/dev/null 2>&1
    else
        adb -s "$target" shell "am start-foreground-service -n $PACKAGE/.PiPupService" >/dev/null 2>&1
    fi

    # Verify from this machine rather than from the TV: Android TVs have no curl.
    state=""
    if command -v curl >/dev/null 2>&1; then
        for _ in 1 2 3 4 5 6 7 8 9 10; do
            state=$(curl -fsS --max-time 2 "http://$host:$PORT/state" 2>/dev/null) && break
            sleep 1
        done
    fi
    if [ -n "$state" ]; then
        version=$(printf '%s' "$state" | grep -o '"version":"[^"]*"' | cut -d'"' -f4)
        # Anchored on "permissions": since app 0.8.0 there is a second "overlay" key
        # inside "fixable", and a loose match returned both values at once.
        overlay=$(printf '%s' "$state" \
            | grep -o '"permissions":{"overlay":[a-z]*' | cut -d: -f3)
        ok "running: v${version:-?} on http://$host:$PORT (overlay=${overlay:-?})"
        [ "${overlay:-}" = "true" ] || err "overlay permission still missing - popups will stay invisible"

        if [ "$GRANT_MEDIA" -eq 1 ]; then
            if printf '%s' "$state" | grep -q '"media":{"access":true'; then
                ok "media sessions readable (GET /media)"
            else
                warn "media sessions NOT readable yet: $(printf '%s' "$state" | grep -o '"media":{"access":false,"reason":"[^"]*"' | cut -d'"' -f8)"
            fi
        fi

        if [ "$GRANT_APPS" -eq 1 ]; then
            if printf '%s' "$state" | grep -q '"usage":true'; then
                ok "app in front readable (foreground in /state)"
            else
                warn "usage access NOT granted (app older than 1.0.0, or this Android refuses it)"
            fi
        fi

        if [ "$GRANT_WATCH_NEXT" -eq 1 ]; then
            if printf '%s' "$state" | grep -q '"tvListings":true'; then
                ok "Watch Next readable"
            else
                warn "Watch Next access NOT granted (app older than 1.1.0-beta.5, or this Android refuses it)"
            fi
        fi

        if [ "$SCREEN" -eq 1 ]; then
            if printf '%s' "$state" | grep -q '"screen":true'; then
                ok "screenshot available"
            else
                warn "screenshot NOT available: $(printf '%s' "$state" | grep -o '"screenUnavailable":"[^"]*"' | cut -d'"' -f4)"
            fi
        fi

        if [ "$GRANT_POWER" -eq 1 ] || [ "$GRANT_ACCESSIBILITY" -eq 1 ]; then
            can_sleep=$(printf '%s' "$state" | grep -o '"canSleep":[a-z]*' | cut -d: -f2)
            method=$(printf '%s' "$state" | grep -o '"sleepMethod":"[^"]*"' | cut -d'"' -f4)
            if [ "${can_sleep:-}" = "true" ]; then
                ok "screen off available via ${method:-?}"
            else
                warn "screen off NOT available: this device has no working device-admin"
                warn "feature (the dpm command reports Success anyway). Re-run with"
                warn "--accessibility to use the fallback route instead."
            fi
        fi
    else
        warn "no answer on http://$host:$PORT/state yet; open the app once on the TV"
    fi

    adb disconnect "$target" >/dev/null 2>&1
done

log ""
if [ "$failed" -gt 0 ]; then
    err "$failed of ${#DEVICES[@]} device(s) failed"
    exit 1
fi
ok "done: ${#DEVICES[@]} device(s)"
