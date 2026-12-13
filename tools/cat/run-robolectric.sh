#!/usr/bin/env bash
# Run the native-graphics integration tests in an isolated copy.
set -euo pipefail
project_dir="$(cd "$(dirname "$0")/../.." && pwd)"
run_dir="$(mktemp -d)"
trap 'rm -rf "$run_dir"' EXIT
mkdir -p "$run_dir/app"
cp "$project_dir"/{settings.gradle.kts,build.gradle.kts,gradle.properties,gradlew} "$run_dir/"
cp -R "$project_dir/gradle" "$run_dir/gradle"
cp "$project_dir/app/build.gradle.kts" "$run_dir/app/"
cp -R "$project_dir/app/src" "$run_dir/app/src"
mkdir -p "$run_dir/app/src/test/java/app/swiss/baccarat"
cp "$project_dir"/tools/cat/tests/*.kt "$run_dir/app/src/test/java/app/swiss/baccarat/"
cat >> "$run_dir/app/build.gradle.kts" <<'GRADLE'

android.testOptions.unitTests.isIncludeAndroidResources = true
android.testOptions.unitTests.all {
    System.getenv("CAT_ROBOLECTRIC_ANDROID_DIR")?.let { path ->
        it.systemProperty("robolectric.dependency.dir", path)
    }
    System.getenv("CAT_PROOFS_DIR")?.let { path -> it.systemProperty("cat.proofs.dir", path) }
    it.maxHeapSize = "1536m"
}
dependencies { testImplementation("org.robolectric:robolectric:4.14.1") }
GRADLE
cd "$run_dir"
"${CAT_GRADLE_BIN:-./gradlew}" --max-workers=2 testDebugUnitTest --tests '*CatScan*' --tests '*CatInteractionTest*' "$@"
