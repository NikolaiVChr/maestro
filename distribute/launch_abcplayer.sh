#!/usr/bin/env sh
#
# AbcPlayer launcher for macOS and Linux.
# Uses the user's installed Java (the bundled runtime/ is Windows-only).

MIN_JAVA=21   # lowest Java feature release AbcPlayer needs: set to what the jar targets
MAX_JAVA=25   # since we patch jdk we cannot risk use newer java than this

# Report an error on stderr and stop
die() {
    printf 'AbcPlayer: %s\n' "$1" >&2
    exit 1
}

# Print the feature release of a java binary (8, 17, 21, ...), or 0 if unknown
java_major() {
    v=$("$1" -version 2>&1 | awk -F'"' '/^[^ ]+ version "/ { print $2; exit }')
    case $v in 1.*) v=${v#1.} ;; esac      # 1.8.0_402 -> 8.0_402
    v=${v%%[!0-9]*}                        # 21.0.2 -> 21, 25-ea -> 25
    echo "${v:-0}"
}

# True if $1 belongs to a Linux headless JRE (e.g. Debian's openjdk-21-jre-headless),
# which lacks the X11 AWT library a GUI needs
is_headless() {
    [ "$(uname)" = Linux ] || return 1
    r=$(readlink -f "$1" 2>/dev/null) || r=$1   # /usr/bin/java -> /usr/lib/jvm/.../bin/java
    [ ! -e "${r%/bin/java}/lib/libawt_xawt.so" ]
}

# Set JAVA to the newest of the given java binaries within MIN_JAVA..MAX_JAVA.
# Binaries outside the range, or headless, are recorded in REJECTED. Non-existent
# paths (such as an unmatched glob) are skipped.
try_java() {
    best=
    best_major=0
    for j in "$@"; do
        [ -x "$j" ] || continue
        m=$(java_major "$j")
        if [ "$m" -lt "$MIN_JAVA" ] || [ "$m" -gt "$MAX_JAVA" ]; then
            REJECTED="$REJECTED, $j (Java $m)"
        elif is_headless "$j"; then
            REJECTED="$REJECTED, $j (Java $m, headless)"
        elif [ "$m" -gt "$best_major" ]; then
            best=$j
            best_major=$m
        fi
    done
    [ -n "$best" ] || return 1
    JAVA=$best
}

# Follow symlinks to this script, so a link to it (e.g. ~/bin/abcplayer) also works.
# Plain readlink (no -f) exists on both macOS and Linux.
SELF=$0
while [ -L "$SELF" ]; do
    LINK=$(readlink "$SELF") || break
    case $LINK in
        /*) SELF=$LINK ;;                          # absolute link target
        *)  SELF=$(dirname -- "$SELF")/$LINK ;;    # relative to the link's own directory
    esac
done

# Get the directory where this script is located ($0 is POSIX; works on macOS and Linux)
# CDPATH= stops cd from resolving a relative dirname against the user's CDPATH;
# -P resolves ".." physically, as the kernel does for the relative link targets above
SCRIPT_DIR="$(CDPATH= cd -P -- "$(dirname -- "$SELF")" && pwd -P)" || die "Cannot determine the script directory."

# Go one directory up from the script (the app root)
cd "$SCRIPT_DIR/.." || die "Cannot change to the application directory."
[ -f app/AbcPlayer.jar ] || die "app/AbcPlayer.jar not found in $(pwd)."

# Find a suitable Java, in order of preference
JAVA=
REJECTED=

# 1. Explicit JAVA_HOME
[ -n "$JAVA_HOME" ] && try_java "$JAVA_HOME/bin/java"

# 2. macOS: ask the system for each acceptable version, newest first
#    (java_home -v matches exact or open-ended versions only, not ranges)
if [ -z "$JAVA" ] && [ -x /usr/libexec/java_home ]; then
    n=$MAX_JAVA
    while [ -z "$JAVA" ] && [ "$n" -ge "$MIN_JAVA" ]; do
        h=$(/usr/libexec/java_home -v "$n" 2>/dev/null) && try_java "$h/bin/java"
        n=$((n - 1))
    done
fi

# 3. java on PATH (skipping the macOS /usr/bin/java stub, which only prompts to install a JDK)
if [ -z "$JAVA" ]; then
    p=$(command -v java 2>/dev/null)
    if [ -n "$p" ] && ! { [ "$(uname)" = Darwin ] && [ "$p" = /usr/bin/java ]; }; then # Darwin means macOS
        try_java "$p"
    fi
fi

# 4. SDKMAN, all installed candidates (its PATH setup lives in ~/.bashrc, which GUI launches don't read)
[ -z "$JAVA" ] && try_java "$HOME"/.sdkman/candidates/java/*/bin/java

# 5. Linux distro JDKs (Debian/Ubuntu, Fedora, Arch, ...), where several versions often coexist
[ -z "$JAVA" ] && try_java /usr/lib/jvm/*/bin/java

# 6. macOS Homebrew keg-only JDKs (openjdk@21 etc. are not linked onto PATH by default)
[ -z "$JAVA" ] && try_java /opt/homebrew/opt/openjdk*/bin/java /usr/local/opt/openjdk*/bin/java

if [ -z "$JAVA" ]; then
    if [ -n "$REJECTED" ]; then
        die "Java $MIN_JAVA to $MAX_JAVA is required. Found only unsupported versions: ${REJECTED#, }"
    fi
    die "Java $MIN_JAVA to $MAX_JAVA is required but none was found. Install a JDK 25 (or 21)."
fi

# Launch AbcPlayer
exec "$JAVA" --patch-module java.desktop=app/java.midi.patch.jar \
     --enable-native-access=ALL-UNNAMED \
     --add-exports=java.desktop/com.sun.media.sound=ALL-UNNAMED \
     -jar app/AbcPlayer.jar