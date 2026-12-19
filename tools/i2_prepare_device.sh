#!/bin/sh
# Menyiapkan Realme X untuk uji Iterasi 2. Aman diulang. Tidak menghapus apa pun di HP selain folder uji /sdcard/BVTest/i2.
#   sh tools/i2_prepare_device.sh SERIAL TAKEOUT_DIR
# Hasil: manifest takeout di reports/manifests, dataset di /sdcard/BVTest/i2, manifest di /sdcard/Download, APK debug terpasang (install -r,
# data app dipertahankan), cadangan DB lama di reports/device-backup.
set -e
DEV=${1:?serial}; TAKEOUT=${2:?folder Takeout}
cd "$(dirname "$0")/.."
STAGE=$(mktemp -d)
M=$(ls reports/manifests/takeout_*.bvm 2>/dev/null | tail -1 || true)
if [ -z "$M" ]; then python3 -I tools/bv_ref.py "$TAKEOUT" reports/manifests --label takeout; M=$(ls reports/manifests/takeout_*.bvm | tail -1); fi
mkdir -p reports/i2 reports/device-backup
python3 -I tools/i2_dataset.py "$TAKEOUT" "$M" "$STAGE/i2" reports/i2/ground-truth.json
for f in backup_verifier.db backup_verifier.db-wal backup_verifier.db-shm; do
  adb -s "$DEV" exec-out run-as com.diajarkoding.backupverifier cat databases/$f > "reports/device-backup/$(date +%Y%m%dT%H%M%S)-$f" 2>/dev/null || true
done
adb -s "$DEV" shell rm -rf /sdcard/BVTest/i2
adb -s "$DEV" shell mkdir -p /sdcard/BVTest/i2
adb -s "$DEV" push "$STAGE/i2/." /sdcard/BVTest/i2/
adb -s "$DEV" push "$M" /sdcard/Download/
./gradlew :app:assemblePersonalDebug -q
adb -s "$DEV" install -r app/build/outputs/apk/personal/debug/app-personal-debug.apk
rm -rf "$STAGE"
echo "Siap. Lanjutkan dengan docs/pengujian-iterasi-2.md"
