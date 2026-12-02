#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build
work=$(mktemp -d "$PWD/build/stage.XXXXXX")
trap 'rm -rf "$work"' EXIT
app="$work/volume/CheerControl.app"
mkdir -p "$app/Contents/MacOS" "$app/Contents/Resources" "$work/AppIcon.iconset"
cp Info.plist "$app/Contents/Info.plist"
cp ../app/src/main/res/drawable-nodpi/cheerplay.png "$app/Contents/Resources/"
for arch in arm64 x86_64; do
    xcrun swiftc -O -parse-as-library -target "$arch-apple-macos13.0" Sources/*.swift -o "$work/$arch"
done
lipo -create "$work/arm64" "$work/x86_64" -output "$app/Contents/MacOS/CheerControl"
xcrun swift make-icon.swift "$work/icon.png"
for size in 16 32 128 256 512; do
    sips -z "$size" "$size" "$work/icon.png" --out "$work/AppIcon.iconset/icon_${size}x${size}.png" >/dev/null
    double=$((size*2))
    sips -z "$double" "$double" "$work/icon.png" --out "$work/AppIcon.iconset/icon_${size}x${size}@2x.png" >/dev/null
done
iconutil -c icns "$work/AppIcon.iconset" -o "$app/Contents/Resources/AppIcon.icns"
codesign --force --sign - --timestamp=none "$app"
codesign --verify --deep --strict "$app"
ln -s /Applications "$work/volume/Applications"
hdiutil create -quiet -volname CheerControl -srcfolder "$work/volume" -format UDZO "$work/CheerControl.dmg"
hdiutil verify -quiet "$work/CheerControl.dmg"
ditto "$app" build/CheerControl.app
codesign --verify --deep --strict build/CheerControl.app
mv -f "$work/CheerControl.dmg" build/CheerControl-macOS-1.0.0.dmg
echo "$PWD/build/CheerControl-macOS-1.0.0.dmg"
