#!/usr/bin/env bash
# Tries apply.sh and restore.sh against a false adb: whatever they change has to come back. It touches no television.
set -euo pipefail
cd "$(dirname "$0")/.."
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
export PATH="$PWD/test/bin:$PATH" SETTLE=0

launcher=com.google.android.tvlauncher
note=state/TEST.txt

# A new television, and a copy of the scripts without anybody's notes.
fresh() {
    rm -rf "$work/tv" "$work/repo"
    mkdir -p "$work/tv/settings" "$work/tv/appops" "$work/repo/out"
    cp -R apply.sh restore.sh lib.sh packages "$work/repo/"
    touch "$work/repo/out/home.apk"
    export TV="$work/tv"
    : >"$TV/fail"
    printf '%s on\n' $launcher com.google.android.tvrecommendations com.google.android.backdrop com.google.android.katniss \
        com.xiaomi.mitv.updateservice com.google.android.apps.mediashell com.spotify.tv.android com.example.films >"$TV/packages"
    echo "com.google.android.feedback off" >>"$TV/packages" # turned off by its owner, before us
    echo "$launcher/.MainActivity" >"$TV/home"
    echo 'com.google.android.backdrop/.Backdrop$One' >"$TV/settings/secure.screensaver_components"
    echo 600000 >"$TV/settings/system.screen_off_timeout"
}
run() { (cd "$work/repo" && "./$1" 192.0.2.10 "${@:2}") >"$work/output" 2>&1; }
all() { run apply.sh home && run apply.sh clock && run apply.sh off android-tv xiaomi chromecast xiaomi-updates; }
# Everything there is to know about the television, in order. A permission that was never set is the same as "default".
picture() {
    sort "$TV/packages"; cat "$TV/home"
    (cd "$TV/settings" && grep -H . ./* | sort)
    sed 's/^START_FOREGROUND: default$//; /^$/d' "$TV"/appops/* 2>/dev/null || true
}
is() { if [ "$2" = "$3" ]; then echo "ok    $1"; else echo "WRONG $1"; diff <(echo "$2") <(echo "$3") || true; cat "$work/output"; exit 1; fi; }
fails() { if run "${@:2}"; then is "$1" "it failed" "it went ahead"; fi; }
state_of() { sed -n "s/^$1 //p" "$TV/packages"; }

fresh; before="$(picture)"
all
is "the new home screen answers" "$(cat "$TV/home")" si.jorgex.home/.Home
is "Google's is off" "$(state_of $launcher)" off
is "what is on the lists is off" "$(state_of com.google.android.katniss)" off
is "what is not on the lists stays on" "$(state_of com.example.films)" on
all
run restore.sh
is "applying twice and restoring once leaves it as it was" "$before" "$(picture)"
is "the note is put away" "$(ls "$work/repo/state")" TEST.txt.done

fresh; before="$(picture)"
run apply.sh home
echo 'disable-user .*katniss' >"$TV/fail"
fails "a package that refuses is reported" apply.sh off android-tv
is "the packages after it are done" "$(state_of com.google.android.backdrop)" off
: >"$TV/fail"
run restore.sh
is "and it can be undone" "$before" "$(picture)"

fresh; before="$(picture)"
echo 'set-home-activity si.jorgex' >"$TV/fail"
fails "taking over the home screen can fail" apply.sh home
is "and then Google's is back" "$(state_of $launcher)" on
: >"$TV/fail"
run restore.sh
is "and it can be undone" "$before" "$(picture)"

fresh; before="$(picture)"
printf '%s\n' 'set-home-activity' 'pm enable' >"$TV/fail" # as if the connection were lost right after turning Google's off
fails "being cut off halfway is reported" apply.sh home
is "without saying that Google's is back" "$(grep -c 'does not answer yet' "$work/output")" 1
echo android/com.android.internal.app.ResolverActivity >"$TV/home"
: >"$TV/fail"
run apply.sh home
is "and trying again works" "$(cat "$TV/home")" si.jorgex.home/.Home
run restore.sh
is "and it can be undone" "$before" "$(picture)"

fresh; before="$(picture)"
all
echo "pm enable .*$launcher" >"$TV/fail"
fails "restoring stops if Google's home screen does not come back" restore.sh
is "and the new one stays installed" "$(state_of si.jorgex.home)" on
is "and the note stays" "$(ls "$work/repo/state")" TEST.txt
: >"$TV/fail"
run restore.sh
is "and trying again works" "$before" "$(picture)"

fresh
all
rm "$work/repo/$note"; before="$(picture)"
fails "without the note, nothing is applied" apply.sh clock
fails "without the note, nothing is restored" restore.sh
is "and nothing changes" "$before" "$(picture)"

fresh
echo "com.example.home on" >>"$TV/packages"; echo "com.example.home/.Main" >"$TV/home"; sed -i.bak "/^$launcher /d" "$TV/packages"
before="$(picture)"
fails "an unknown home screen is left alone" apply.sh home
is "and nothing changes" "$before" "$(picture)"

fresh
echo com.example.films/.Home >"$TV/home"; sed -i.bak "/^$launcher /d" "$TV/packages"
echo com.example.films >"$work/repo/packages/mine.txt"
run apply.sh off mine
is "a list cannot turn off the home screen in use" "$(state_of com.example.films)" on
fails "a list that does not exist changes nothing" apply.sh off android-tv nothing
is "not even the ones before it" "$(state_of com.google.android.katniss)" on
echo "All good."
