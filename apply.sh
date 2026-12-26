#!/usr/bin/env bash
# Changes the television in steps. Each one writes down first how it was, in state/, and restore.sh puts it back.
set -euo pipefail
cd "$(dirname "$0")"
source ./lib.sh

usage() {
    cat >&2 <<EOF
Usage: apply.sh <address> home            install the home screen and turn off Google's
       apply.sh <address> clock           clock after 5 minutes without use, standby one hour later
       apply.sh <address> off <list>...   turn off the packages of packages/<list>.txt

Lists: $(cd packages && ls -- *.txt | sed 's/\.txt$//' | tr '\n' ' ')
EOF
    exit 2
}

# Google's home screen is the only one this has been tried with. LAUNCHER=<package> insists on another.
launcher="${LAUNCHER:-com.google.android.tvlauncher}"

take_over() {
    tv am start -W -n "$app/.Home" | grep 'Status: ok' >/dev/null &&
        tv pm disable-user --user 0 "$launcher" >/dev/null &&
        tv cmd package set-home-activity "$app/.Home" >/dev/null &&
        home_is "$app" &&
        tv pidof "$app" >/dev/null
}

change_setting() {
    local was
    was="$(tv settings get "$1" "$2")"
    remember "setting $1 $2" "$was"
    tv settings put "$1" "$2" "$3"
}

home() {
    [ -f out/home.apk ] || die "There is no out/home.apk. Run ./build.sh first."
    local before
    before="$(home_now)"
    # If it is already written down, this is an update or a second try, and whatever answers now does not matter.
    if ! noted home; then
        case "${before%%/*}" in
        "$launcher") ;;
        "$app") die "$note does not say which home screen was here before tv-home. Nothing has been changed." ;;
        android | *settings* | *systemui*) die "The home screen of this television is $before, which cannot be turned off. Nothing has been changed." ;;
        *) die "The home screen of this television is $before, and this has only been tried with $launcher. Nothing has been changed.
To go on at your own risk: LAUNCHER=${before%%/*} ./apply.sh $target home" ;;
        esac
        remember home "$before"
    fi
    before="$(sed -n 's/^home=//p' "$note")"
    launcher="${before%%/*}"
    remember "package $launcher" enabled
    adb -s "$target" install -r out/home.apk
    take_over && return
    tv pm enable --user 0 "$launcher" || true
    tv cmd package set-home-activity "'$before'" || true
    if home_is "$launcher"; then die "The new home screen did not take over, so the previous one is back. ./restore.sh $target undoes the rest."; fi
    die "The new home screen did not take over, and the previous one does not answer yet either.
Do not uninstall anything. Check the connection and run this again, or ./restore.sh $target."
}

clock() {
    listed "$app" "$(tv pm list packages --user 0)" || die "The clock is part of the app: run ./apply.sh $target home first."
    change_setting secure screensaver_components "$app/.Dream"
    change_setting system screen_off_timeout 300000
    change_setting secure sleep_timeout 3900000 # counts from the last use, so 5 minutes and one hour
}

off() {
    [ $# -gt 0 ] || usage
    local list name now installed disabled failed=0
    for list; do [ -f "packages/$list.txt" ] || die "There is no packages/$list.txt. Nothing has been changed."; done
    now="$(home_now)"
    installed="$(tv pm list packages --user 0)"
    disabled="$(tv pm list packages -d --user 0)"
    for list; do
        while read -r name _ || [ -n "$name" ]; do
            case "$name" in '' | '#'*) continue ;; esac
            if ! listed "$name" "$installed"; then echo "not here     $name"
            elif listed "$name" "$disabled"; then echo "already off  $name"
            elif [ "$name" = "${now%%/*}" ]; then echo "left on      $name (it is the home screen)"
            else
                remember "package $name" enabled
                tv pm disable-user --user 0 "$name" >/dev/null 2>&1 || true
                if listed "$name" "$(tv pm list packages -d --user 0)"; then echo "off          $name"
                else echo "FAILED       $name"; failed=1; fi
            fi
        done <"packages/$list.txt"
        # Spotify counts as playing even when paused, and then the home screen cannot close it.
        if [ "$list" = chromecast ] && listed com.spotify.tv.android "$installed"; then
            local mode
            mode="$(tv cmd appops get com.spotify.tv.android START_FOREGROUND | sed -n 's/^START_FOREGROUND: \([a-z]*\).*/\1/p')"
            remember "appop com.spotify.tv.android START_FOREGROUND" "${mode:-default}"
            tv cmd appops set com.spotify.tv.android START_FOREGROUND ignore
        fi
    done
    [ $failed = 0 ] || die "The television refused to turn some of them off. The rest is done."
}

[ $# -ge 2 ] || usage
step="$2"
case "$step" in home | clock | off) ;; *) usage ;; esac
connect "$1"
shift 2
# Without this, our own changes would be written down as the original state.
if [ ! -f "$note" ] && home_is "$app"; then
    die "This television already has tv-home, but $note, the note of how it was before, is not here. Nothing has been changed.
Copy it from wherever you ran apply.sh, or see \"Without the note\" in README.md."
fi
"$step" "$@"
echo "Done. Wait at least 15 seconds before restarting the television or cutting its power: Android saves this late."
