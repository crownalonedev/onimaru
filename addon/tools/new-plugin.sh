#!/usr/bin/env bash
# Makes a new plugin, or puts the framework into one that exists.
#   new-plugin.sh <folder> <PluginName> <package>
#   new-plugin.sh --libs <existing plugin folder>
#   new-plugin.sh --build-command
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

build_command() {
  # Gradle itself needs Java 17 or newer, and the plugin is built with 21. The java on the PATH is often older.
  for j in "${JAVA_HOME:-}" "$HOME"/.jdks/*21* /usr/lib/jvm/*21* /Library/Java/JavaVirtualMachines/*21*/Contents/Home "/c/Program Files/Eclipse Adoptium/"*21* "/c/Program Files/Java/"*21*; do
    if [ -x "$j/bin/java" ] || [ -x "$j/bin/java.exe" ]; then
      case "$("$j/bin/java" -version 2>&1 | head -1)" in *'"21'*) echo "Build it with: JAVA_HOME=\"$j\" ./gradlew build"; return;; esac
    fi
  done
  echo "Java 21 wasn't found. Install it (adoptium.net), then run ./gradlew build with JAVA_HOME pointing at it."
}

if [ "${1:-}" = "--build-command" ]; then build_command; exit 0; fi

if [ "${1:-}" = "--libs" ]; then
  [ -d "${2:-}" ] || { echo "No folder at: ${2:-}" >&2; exit 1; }
  mkdir -p "$2/libs"; rm -rf "$2/libs/onimaru"; cp -r "$here/template/libs/onimaru" "$2/libs/"
  echo "Onimaru is now in $2/libs."; build_command; exit 0
fi

[ $# -eq 3 ] || { echo "Usage: new-plugin.sh <folder> <PluginName> <package>" >&2; exit 1; }
folder="$1" name="$2" package="$3"
[[ "$name" =~ ^[A-Z][A-Za-z0-9]*$ ]] || { echo "The plugin name must look like CoolKits, not: $name" >&2; exit 1; }
[[ "$package" =~ ^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$ ]] || { echo "The package must look like com.example.coolkits, not: $package" >&2; exit 1; }
[[ "$package" != onimaru* ]] || { echo "The package can't start with onimaru." >&2; exit 1; }
[ -z "$(ls -A "$folder" 2>/dev/null)" ] || { echo "That folder isn't empty: $folder" >&2; exit 1; }

mkdir -p "$folder"; cp -r "$here/template/." "$folder/"; cd "$folder"
mv gitignore .gitignore
path="${package//.//}" lower="$(printf %s "$name" | tr '[:upper:]' '[:lower:]')"
for side in main test; do mkdir -p "src/$side/java/$path"; mv "src/$side/java/PACKAGE/"* "src/$side/java/$path/"; rmdir "src/$side/java/PACKAGE"; done
mv "src/main/java/$path/NAME.java" "src/main/java/$path/$name.java"
grep -rlE "NAME|PACKAGE|LOWER" src *.kts | while read -r f; do sed -i.old -e "s/PACKAGE/$package/g" -e "s/NAME/$name/g" -e "s/LOWER/$lower/g" "$f"; rm "$f.old"; done
chmod +x gradlew

echo "Made $name in $(pwd)"
build_command
