#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
export MACOSX_DEPLOYMENT_TARGET=14.0
mkdir -p .build dist
b=$(mktemp -d /private/tmp/opd-mac.XXXXXX)
app="$b/volume/OpenPadDisplay.app"
bin="$app/Contents/MacOS"
res="$app/Contents/Resources"
mkdir -p "$bin" "$res" "$b/App.iconset"
cp macos/Info.plist "$app/Contents/"
cp -R LICENSES "$res/"
cp LICENSE "$res/"
swift scripts/icon.swift "$b/App.iconset"
iconutil -c icns "$b/App.iconset" -o "$res/OpenPadDisplay.icns"
go build -trimpath -ldflags="-s -w" -o "$bin/Host" macos/host/host.go
clang -O2 -fobjc-arc -framework Foundation -framework IOBluetooth macos/Radio.m -o "$bin/Radio"
clang -O2 -fobjc-arc -framework AppKit macos/Display.m -o "$bin/Display"
swiftc -O -parse-as-library macos/AVC.swift -o "$bin/AVC"
swiftc -O macos/Control.swift -o "$bin/Control"
swiftc -O macos/main.swift -o "$bin/OpenPadDisplay"
xattr -cr "$app"
for f in "$bin"/*; do codesign --force -s - "$f"; done
codesign --force -s - "$app"
codesign --verify --strict --deep "$app"
ln -s /Applications "$b/volume/Applications"
hdiutil create -quiet -ov -volname OpenPadDisplay -srcfolder "$b/volume" -format UDZO dist/OpenPadDisplay.dmg
echo "$app" > .build/current-app
