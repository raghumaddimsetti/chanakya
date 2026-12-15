#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
case "${ASTRA_ORIGIN:-}" in
 https://?*) ;;
 *) echo 'Set ASTRA_ORIGIN to the deployed HTTPS account server.' >&2; exit 1;;
esac
python -B business/preflight.py
(cd business && python -B -m unittest)
(cd server && python -B -m unittest)
sh gradlew :app:bundlePlayRelease "-PastraOrigin=$ASTRA_ORIGIN"
echo 'Inspect the unsigned AAB under app/build/outputs/bundle/playRelease. Sign with your own upload key.'
