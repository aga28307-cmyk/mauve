#!/usr/bin/env bash
set -euo pipefail

export THEOS="${THEOS:-$HOME/theos}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BUILD_DIR="$HOME/build/Mauve-iOS9"

if [ ! -d "$THEOS" ]; then
  echo "ERROR: THEOS not found at $THEOS" >&2
  exit 1
fi

echo "==> Syncing project to $BUILD_DIR (ext4)..."
mkdir -p "$BUILD_DIR"
rsync -rt --delete --chmod=Du=rwx,Dg=rx,Do=rx,Fu=rw,Fg=r,Fo=r \
  --exclude 'packages/' \
  --exclude 'repo/' \
  --exclude '.theos/' \
  --exclude 'obj/' \
  "$SCRIPT_DIR/" "$BUILD_DIR/"

cd "$BUILD_DIR"

# Normalize line endings and permissions (avoid NTFS 777 breaking dpkg-deb)
find layout -type d -exec chmod 0755 {} +
find layout -type f -exec chmod 0644 {} +
sed -i 's/\r$//' control layout/DEBIAN/postinst layout/DEBIAN/postrm
chmod 0755 layout/DEBIAN/postinst layout/DEBIAN/postrm

echo "==> Building Mauve.app (.deb) with Theos..."
make clean package FINALPACKAGE=1

DEB_FILE="$(ls -t packages/*.deb | head -n 1)"
if [ -z "$DEB_FILE" ] || [ ! -f "$DEB_FILE" ]; then
  echo "ERROR: No .deb produced in $BUILD_DIR/packages" >&2
  exit 1
fi

echo "==> Copying $(basename "$DEB_FILE") to $SCRIPT_DIR/packages/..."
mkdir -p "$SCRIPT_DIR/packages"
rm -f "$SCRIPT_DIR/packages/"*.deb
cp -f "$DEB_FILE" "$SCRIPT_DIR/packages/"

PKG_VERSION="$(sed -n 's/^Version:[[:space:]]*//p' control | head -n 1)"

echo "==> Generating Cydia repo (version $PKG_VERSION)..."
REPO_STAGE="$BUILD_DIR/repo_stage"
rm -rf "$REPO_STAGE"
mkdir -p "$REPO_STAGE/debs" "$REPO_STAGE/depictions"
cp -f "$DEB_FILE" "$REPO_STAGE/debs/"
cp -f "$BUILD_DIR/Resources/Icon-76@2x.png" "$REPO_STAGE/CydiaIcon.png"
cp -f "$BUILD_DIR/cydia/index.html" "$REPO_STAGE/index.html"
sed "s/__VERSION__/$PKG_VERSION/g" "$BUILD_DIR/cydia/depictions/com.alex.mauve.html" > "$REPO_STAGE/depictions/com.alex.mauve.html"

(
  cd "$REPO_STAGE"
  dpkg-scanpackages -m debs /dev/null > Packages
  bzip2 -kf Packages
  gzip -n -kf Packages
  cat > Release <<EOF
Origin: Mauve
Label: Mauve
Suite: stable
Version: $PKG_VERSION
Codename: ios
Architectures: iphoneos-arm
Components: main
Description: Mauve Cinema для iPad (iOS 9) — установка и обновления
EOF
)

mkdir -p "$SCRIPT_DIR/repo"
rsync -a --delete "$REPO_STAGE/" "$SCRIPT_DIR/repo/"

echo "==> Done! Built: $SCRIPT_DIR/packages/$(basename "$DEB_FILE")"
echo "==> Repo ready at: $SCRIPT_DIR/repo"
