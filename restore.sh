#!/usr/bin/env bash
# Puts the television back as apply.sh found it, following the note it left in state/.
# Usage: restore.sh <address> [note]
set -euo pipefail
cd "$(dirname "$0")"
source ./lib.sh

[ $# -ge 1 ] || die "Usage: restore.sh <address> [note]"
connect "$1"
note="${2:-$note}"
[ -f "$note" ] || die "There is no $note, the note of how this television was. Nothing has been changed.
See \"Without the note\" in README.md."

installed="$(tv pm list packages --user 0)"
failed=0
home=
try() { "$@" >/dev/null || { echo "FAILED  ${*:2}" >&2; failed=1; }; }

while IFS='=' read -r what was; do
    read -r kind a b <<<"$what"
    case "$kind" in
    home) home="$was" ;;
    package)
        if listed "$a" "$installed"; then try tv pm enable --user 0 "$a"; else echo "no longer here  $a"; fi ;;
    setting)
        if [ -z "$was" ] || [ "$was" = null ]; then try tv settings delete "$a" "$b"
        else try tv settings put "$a" "$b" "'$was'"; fi ;; # quoted again for the shell of the television
    appop) if listed "$a" "$installed"; then try tv cmd appops set "$a" "$b" "$was"; fi ;;
    esac
done <"$note"

if [ -n "$home" ]; then
    tv cmd package set-home-activity "'$home'" >/dev/null || true
    if ! home_is "${home%%/*}"; then
        # With a third home screen installed, Android may be left asking which one to use. Changing it twice settles it.
        tv cmd package set-home-activity "$app/.Home" >/dev/null || true
        sleep "${SETTLE:-3}"
        tv cmd package set-home-activity "'$home'" >/dev/null || true
    fi
    if ! home_is "${home%%/*}" || listed "${home%%/*}" "$(tv pm list packages -d --user 0)"; then
        die "The previous home screen, $home, does not answer, so tv-home stays installed. Run this again."
    fi
    # Android takes some ten seconds to save that it is back on. Without the wait, a power cut now could leave no home screen.
    sleep "${SETTLE:-15}"
fi
if listed "$app" "$installed"; then
    if home_is "$app"; then die "tv-home is still the home screen, so it stays installed."; fi
    try adb -s "$target" uninstall "$app"
fi

[ $failed = 0 ] || die "Something could not be undone. The note is still in $note: run this again."
mv -f "$note" "$note.done"
echo "Done: the television is as it was. The note is now $note.done"
