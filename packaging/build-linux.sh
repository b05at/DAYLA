#!/bin/sh
# Baut dayla .deb und .rpm, die die Java-Laufzeit der Distribution verwenden.
# Aufruf: sh packaging/build-linux.sh VERSION [LIBDIR] [OUTDIR]
#   LIBDIR: Ordner mit allen .jar-Dateien (Standard: desktop/build/linux/lib, aus ./gradlew :desktop:linuxLib)
set -eu
VER="$1"
LIBDIR="${2:-desktop/build/linux/lib}"
OUT="${3:-dist}"
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$(cd "$HERE/.." && pwd)
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
mkdir -p "$OUT"; OUT=$(cd "$OUT" && pwd)

# ---- gemeinsamer Dateibaum ----
T="$WORK/tree"
install -d "$T/usr/share/dayla/lib" "$T/usr/bin" "$T/usr/share/applications" \
           "$T/usr/share/icons/hicolor/256x256/apps" "$T/usr/share/icons/hicolor/512x512/apps" \
           "$T/usr/share/doc/dayla"
install -m 644 "$LIBDIR"/*.jar "$T/usr/share/dayla/lib/"
install -m 755 "$HERE/dayla.sh" "$T/usr/bin/dayla"
install -m 644 "$HERE/dayla.desktop" "$T/usr/share/applications/dayla.desktop"
install -m 644 "$ROOT/desktop/src/main/resources/dayla.png" "$T/usr/share/icons/hicolor/256x256/apps/dayla.png"
install -m 644 "$ROOT/desktop/icon.png" "$T/usr/share/icons/hicolor/512x512/apps/dayla.png"
printf 'DAYLA %s – https://github.com/b05at/DAYLA\n' "$VER" > "$T/usr/share/doc/dayla/README"

SUMMARY="Kalender-Dashboard mit Wetter und Müllkalender"
DESC="DAYLA zeigt Uhr, Datum, Monatskalender (CalDAV, Google-Kalender über iCal-Adresse), Wetter und die nächste Müllabfuhr als Vollbild-Dashboard."

# ---- .deb ----
D="$WORK/deb"; cp -a "$T" "$D"; install -d "$D/DEBIAN"
SIZE=$(du -sk "$D/usr" | cut -f1)
cat > "$D/DEBIAN/control" <<CTL
Package: dayla
Version: $VER
Architecture: amd64
Maintainer: b05at <b05at@users.noreply.github.com>
Installed-Size: $SIZE
Section: utils
Priority: optional
Depends: default-jre (>= 2:1.17) | openjdk-25-jre | openjdk-21-jre | openjdk-17-jre
Homepage: https://github.com/b05at/DAYLA
Description: $SUMMARY
 $DESC
CTL
for s in postinst postrm; do
cat > "$D/DEBIAN/$s" <<'SCR'
#!/bin/sh
set -e
command -v update-desktop-database >/dev/null 2>&1 && update-desktop-database -q /usr/share/applications || true
command -v gtk-update-icon-cache >/dev/null 2>&1 && gtk-update-icon-cache -q -t -f /usr/share/icons/hicolor || true
exit 0
SCR
chmod 755 "$D/DEBIAN/$s"
done
dpkg-deb --root-owner-group -Zxz --build "$D" "$OUT/DAYLA-$VER-linux-amd64.deb"

# ---- .rpm ----
if command -v rpmbuild >/dev/null 2>&1; then
R="$WORK/rpm"; mkdir -p "$R/SPECS" "$R/BUILD" "$R/RPMS" "$R/SOURCES" "$R/SRPMS"
cat > "$R/SPECS/dayla.spec" <<SPEC
Name:           dayla
Version:        $VER
Release:        1
Summary:        $SUMMARY
License:        Proprietary
URL:            https://github.com/b05at/DAYLA
BuildArch:      x86_64
AutoReqProv:    no
Requires:       (java-25-openjdk or java-21-openjdk or java-17-openjdk or java-latest-openjdk)

%global debug_package %{nil}
%global __os_install_post %{nil}

%description
$DESC

%install
mkdir -p %{buildroot}
cp -a $T/. %{buildroot}/

%post
update-desktop-database -q /usr/share/applications >/dev/null 2>&1 || :
gtk-update-icon-cache -q -t -f /usr/share/icons/hicolor >/dev/null 2>&1 || :

%postun
update-desktop-database -q /usr/share/applications >/dev/null 2>&1 || :
gtk-update-icon-cache -q -t -f /usr/share/icons/hicolor >/dev/null 2>&1 || :

%files
/usr/bin/dayla
/usr/share/dayla
/usr/share/applications/dayla.desktop
/usr/share/icons/hicolor/256x256/apps/dayla.png
/usr/share/icons/hicolor/512x512/apps/dayla.png
%doc /usr/share/doc/dayla/README
SPEC
rpmbuild --define "_topdir $R" -bb "$R/SPECS/dayla.spec" >/dev/null
cp "$R"/RPMS/x86_64/*.rpm "$OUT/DAYLA-$VER-linux-x86_64.rpm"
else
echo "rpmbuild fehlt – .rpm übersprungen" >&2
fi
ls -la "$OUT"
