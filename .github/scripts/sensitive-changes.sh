#!/usr/bin/env bash
# Lists the parts of a pull request that can change what the app is allowed to do, or what
# runs during the build, so they get a careful review. It doesn't fail the check: it adds
# warnings to the pull request and a list to the job summary.
#
#   sensitive-changes.sh <base-sha> <head-sha>
set -euo pipefail

base="$1"
head="$2"
range="$(git merge-base "$base" "$head")..$head"
summary="${GITHUB_STEP_SUMMARY:-/dev/stdout}"
found=0

flag() { # flag <file> <message>
    found=1
    echo "::warning file=$1::$2"
    echo "- \`$1\`: $2" >> "$summary"
}

echo "## Security-sensitive changes" >> "$summary"

while IFS= read -r file; do
    case "$file" in
        */AndroidManifest.xml)
            added="$(git diff "$range" -- "$file" | grep '^+' | grep -v '^+++' || true)"
            if grep -qE 'uses-permission|permission ' <<< "$added"; then
                flag "$file" "adds or changes permissions"
            fi
            if grep -qE 'exported="true"|<intent-filter|<provider|<receiver|<service' <<< "$added"; then
                flag "$file" "exposes components to other apps"
            fi
            if grep -qE '<queries|<package|QUERY_ALL_PACKAGES' <<< "$added"; then
                flag "$file" "changes which apps Sonet can see"
            fi
            if grep -qE 'usesCleartextTraffic|networkSecurityConfig|allowBackup|debuggable' <<< "$added"; then
                flag "$file" "changes network, backup or debug settings"
            fi
            ;;
        gradle/libs.versions.toml|*.gradle.kts|gradle.properties|gradle/wrapper/*)
            flag "$file" "changes dependencies or the build" ;;
        .github/*)
            flag "$file" "changes CI, release or review automation" ;;
        *proguard*|*.pro)
            flag "$file" "changes code shrinking rules" ;;
        app/src/main/res/xml/*)
            flag "$file" "changes app configuration (backup, network or similar)" ;;
        *.jar|*.so|*.aar|*.apk|*.jks|*.keystore)
            flag "$file" "adds a binary or key file" ;;
    esac
done < <(git diff --name-only "$range")

# New code that reaches outside the app.
added_code="$(git diff "$range" -- '*.kt' '*.java' | grep '^+' | grep -v '^+++' || true)"
patterns=(
    'java\.net\.|okhttp|HttpURLConnection|Socket\('       "network access"
    'WebView|addJavascriptInterface'                      "a WebView"
    'Runtime\.getRuntime|ProcessBuilder|DexClassLoader'   "running code or commands"
    'getMethod\(|getDeclaredMethod|Class\.forName'        "reflection"
    'sendBroadcast|startService|bindService'              "talking to other apps"
    'MODE_WORLD|openFileOutput|getExternalStorage'        "file storage outside the app"
    'Log\.[dviwe]\('                                      "new logging (check nothing personal is logged)"
)
for (( i = 0; i < ${#patterns[@]}; i += 2 )); do
    if grep -qE "${patterns[i]}" <<< "$added_code"; then
        found=1
        echo "::warning::New code uses ${patterns[i + 1]}"
        echo "- New code uses ${patterns[i + 1]}" >> "$summary"
    fi
done

if (( found == 0 )); then
    echo "Nothing security-sensitive changed." >> "$summary"
fi
