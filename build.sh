#!/bin/bash
# Builds and signs the app with a JDK, aapt2, dx or d8, zipalign, apksigner and an Android framework jar. No Gradle.
# Settings come from the environment or from local.env, which is not in the repository:
#   APP_ID (package name to install as)  KEYSTORE  KEYPASS_FILE  KEYALIAS  ANDROID_JAR  FRAMEWORK_RES
# Every build works in a fresh temporary folder. The finished app is copied to build/app.apk.
set -e; cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS; [ -f local.env ] && . ./local.env
O=$(mktemp -d /tmp/vantage-build.XXXXXX); mkdir -p build $O/cls $O/dex $O/assets; APP_ID=${APP_ID:-app.vantage}
CATALOG=${CATALOG:-catalog/catalog.json}; python3 -c "import json,sys; json.dump(json.load(open(sys.argv[1])),open(sys.argv[2],'w'),ensure_ascii=False,separators=(',',':'))" $CATALOG $O/assets/catalog.json; P=${PREVIEWS:-catalog/p}; [ -d $P ] && cp -r $P $O/assets/p || true
aapt2 compile --dir app/res -o $O/res.zip
aapt2 link -o $O/base.apk -I ${FRAMEWORK_RES:-$ANDROID_JAR} --manifest app/AndroidManifest.xml -A $O/assets --rename-manifest-package $APP_ID --auto-add-overlay $O/res.zip --java $O/gen --min-sdk-version 28 --target-sdk-version 35 -0 webp
javac -nowarn --release 8 -cp $ANDROID_JAR -d $O/cls $(find app/src $O/gen -name '*.java') 2>&1 | grep -v "^warning\|^[0-9]* warn\|^Note" || true
[ -f $O/cls/app/vantage/Main.class ]
if command -v d8 >/dev/null; then (cd $O/cls && jar cf ../cls.jar .) && d8 --release --min-api 28 --lib $ANDROID_JAR --output $O/dex $O/cls.jar; else dalvik-exchange --dex --min-sdk-version=28 --output=$O/dex/classes.dex $O/cls; fi
(cd $O/dex && zip -q -X ../base.apk classes.dex); zipalign -f -p 4 $O/base.apk $O/aligned.apk
if [ -z "$KEYSTORE" ]; then KEYSTORE=$O/throwaway.keystore; KEYPASS_FILE=$O/throwaway.pass; KEYALIAS=test; echo throwaway > $KEYPASS_FILE; keytool -genkeypair -keystore $KEYSTORE -storepass:file $KEYPASS_FILE -keypass:file $KEYPASS_FILE -alias test -keyalg RSA -keysize 2048 -validity 3650 -dname CN=test >/dev/null 2>&1; fi
apksigner sign --ks "$KEYSTORE" --ks-key-alias "${KEYALIAS:-test}" --ks-pass file:"$KEYPASS_FILE" --min-sdk-version 28 --out $O/app.apk $O/aligned.apk; apksigner verify --min-sdk-version 28 $O/app.apk; cp $O/app.apk build/app.apk; ls -la build/app.apk
