# Shared by apply.sh and restore.sh: finds the television and keeps the note of how it was.
app=si.jorgex.home

die() { printf '%s\n' "$*" >&2; exit 1; }

# Runs something on the television. Without input, so that it never eats the lines a loop is reading.
tv() { adb -s "$target" shell "$@" </dev/null | tr -d '\r'; }

# Takes an address (port 5555 unless it says otherwise) or the serial of something adb already sees.
connect() {
    command -v adb >/dev/null || die "adb is missing. It comes with the Android SDK platform tools."
    target="$1"
    if [ "$(adb -s "$target" get-state 2>/dev/null)" != device ]; then
        case "$target" in *:*) ;; *) target="$target:5555" ;; esac
        adb connect "$target" >/dev/null || true
        [ "$(adb -s "$target" get-state 2>/dev/null)" = device ] ||
            die "No answer from $target. It has to be on, with network debugging enabled and this computer accepted on its screen."
    fi
    local serial
    serial="$(tv getprop ro.serialno | tr -cd 'A-Za-z0-9._-')"
    note="state/${serial:-$(printf %s "$target" | tr -c 'A-Za-z0-9.-' _)}.txt"
}

# The app that answers the home button.
home_now() { tv cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME | tail -n 1; }
home_is() { local now; now="$(home_now)"; [ "${now%%/*}" = "$1" ]; }

# Is this package in a list made by `pm list packages`? Reads the whole list: with pipefail, stopping early is an error.
listed() { printf '%s\n' "$2" | grep -xF "package:$1" >/dev/null; }

# The note has one `what=how it was` per line.
noted() { [ -f "$note" ] && cut -d= -f1 "$note" | grep -xF -- "$1" >/dev/null; }

# Only the first time counts. On a second run, how the television is now is our doing.
remember() {
    noted "$1" && return
    mkdir -p state
    printf '%s=%s\n' "$1" "$2" >>"$note"
}
