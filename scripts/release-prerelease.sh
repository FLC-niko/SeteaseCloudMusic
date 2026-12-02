#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

usage() {
  cat <<'EOF'
Usage: ./scripts/release-prerelease.sh [OPTIONS]

Build, verify, and stage the signed Android Release APK for the current versionName
in app/build.gradle.kts. By default, nothing is committed, tagged, or pushed.

Options:
  --publish            Create/push git tag and publish a GitHub Pre-release via gh
  --remote <name>      Git remote to push tag & publish release to (default: origin)
  --skip-build         Skip Gradle build when using --publish (requires staged APK)
  -h, --help           Show this help message
EOF
}

PUBLISH=false
REMOTE="origin"
SKIP_BUILD=false

while [[ $# -gt 0 ]]; do
  case "$1" in
    --publish)
      PUBLISH=true
      shift
      ;;
    --remote)
      if [[ $# -lt 2 ]]; then
        echo "Error: --remote requires a remote name" >&2
        exit 1
      fi
      REMOTE="$2"
      shift 2
      ;;
    --skip-build)
      SKIP_BUILD=true
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      usage >&2
      exit 1
      ;;
  esac
done

# Extract versionName and versionCode from app/build.gradle.kts
VERSION_NAME="$(sed -nE 's/^[[:space:]]*versionName[[:space:]]*=[[:space:]]*"([^"]+)".*/\1/p' app/build.gradle.kts | head -n 1)"
VERSION_CODE="$(sed -nE 's/^[[:space:]]*versionCode[[:space:]]*=[[:space:]]*([0-9]+).*/\1/p' app/build.gradle.kts | head -n 1)"

if [[ -z "$VERSION_NAME" || -z "$VERSION_CODE" ]]; then
  echo "Error: failed to parse versionName / versionCode from app/build.gradle.kts" >&2
  exit 1
fi

TAG="v${VERSION_NAME}"
STAGE_DIR="$ROOT_DIR/release-artifacts/$TAG"
APK_NAME="SeteaseCloudMusic-${TAG}-universal-release.apk"
STAGED_APK="$STAGE_DIR/$APK_NAME"
STAGED_SHA="$STAGE_DIR/${APK_NAME}.sha256"
STAGED_MAPPING="$STAGE_DIR/mapping-${TAG}.txt"
NOTES_FILE="$ROOT_DIR/docs/release-notes/${TAG}.md"

detect_java_home() {
  local candidates=()
  if [[ -n "${JAVA_HOME:-}" ]]; then
    candidates+=("$JAVA_HOME")
  fi
  candidates+=("/Applications/Android Studio.app/Contents/jbr/Contents/Home")
  if command -v /usr/libexec/java_home >/dev/null 2>&1; then
    local jh
    jh="$(/usr/libexec/java_home -v 21+ 2>/dev/null || true)"
    if [[ -n "$jh" ]]; then
      candidates+=("$jh")
    fi
  fi

  for cand in "${candidates[@]}"; do
    if [[ -x "$cand/bin/java" ]]; then
      local ver_line major
      ver_line="$("$cand/bin/java" -version 2>&1 | head -n 1)"
      major="$(echo "$ver_line" | sed -nE 's/.*version "([0-9]+).*/\1/p')"
      if [[ -n "$major" && "$major" -ge 21 ]]; then
        echo "$cand"
        return 0
      fi
    fi
  done
  return 1
}

find_apksigner() {
  local sdk_dir=""
  if [[ -f "$ROOT_DIR/local.properties" ]]; then
    sdk_dir="$(sed -nE 's/^sdk\.dir=(.*)$/\1/p' "$ROOT_DIR/local.properties" | head -n 1)"
    sdk_dir="${sdk_dir//\\:/:}"
  fi
  if [[ -z "$sdk_dir" && -n "${ANDROID_HOME:-}" ]]; then
    sdk_dir="$ANDROID_HOME"
  fi
  if [[ -z "$sdk_dir" && -n "${ANDROID_SDK_ROOT:-}" ]]; then
    sdk_dir="$ANDROID_SDK_ROOT"
  fi
  if [[ -n "$sdk_dir" && -d "$sdk_dir/build-tools" ]]; then
    local latest
    latest="$(ls -1 "$sdk_dir/build-tools" 2>/dev/null | sort -V | tail -n 1)"
    if [[ -n "$latest" && -x "$sdk_dir/build-tools/$latest/apksigner" ]]; then
      echo "$sdk_dir/build-tools/$latest/apksigner"
      return 0
    fi
  fi
  if command -v apksigner >/dev/null 2>&1; then
    command -v apksigner
    return 0
  fi
  return 1
}

CERT_FP=""

verify_apk_signature() {
  local apk_path="$1"
  local cert_output=""
  local apksigner_bin=""

  if apksigner_bin="$(find_apksigner)"; then
    echo "Verifying APK signature with apksigner: $apksigner_bin"
    cert_output="$("$apksigner_bin" verify --print-certs "$apk_path")"
  else
    echo "apksigner not found; verifying APK signature with keytool"
    cert_output="$("$JAVA_HOME/bin/keytool" -printcert -jarfile "$apk_path")"
  fi

  echo "$cert_output"

  if echo "$cert_output" | grep -q "CN=Android Debug"; then
    echo "Error: APK is signed with Android Debug certificate! Aborting." >&2
    exit 1
  fi

  CERT_FP="$(echo "$cert_output" | grep -iE "SHA-?256" | head -n 1 | sed -E 's/^[[:space:]]*//')"
}

if [[ "$SKIP_BUILD" == "true" && "$PUBLISH" != "true" ]]; then
  echo "Error: --skip-build can only be used together with --publish" >&2
  exit 1
fi

JAVA_HOME_DETECTED="$(detect_java_home || true)"
if [[ -z "$JAVA_HOME_DETECTED" ]]; then
  echo "Error: JDK 21+ not found. Set JAVA_HOME or install Android Studio JBR." >&2
  exit 1
fi
export JAVA_HOME="$JAVA_HOME_DETECTED"
export PATH="$JAVA_HOME/bin:$PATH"

if [[ "$SKIP_BUILD" != "true" ]]; then
  if [[ ! -f "$ROOT_DIR/keystore.properties" && -z "${RELEASE_STORE_FILE:-}" ]]; then
    echo "Error: signing config missing. Provide keystore.properties or RELEASE_STORE_* env vars." >&2
    exit 1
  fi

  echo "=== Building Release APK for $TAG (versionCode=$VERSION_CODE) ==="
  ./gradlew :app:assembleRelease --console=plain

  BUILT_APK="$ROOT_DIR/app/build/outputs/apk/release/app-release.apk"
  UNSIGNED_APK="$ROOT_DIR/app/build/outputs/apk/release/app-release-unsigned.apk"
  MAPPING_SRC="$ROOT_DIR/app/build/outputs/mapping/release/mapping.txt"

  if [[ ! -f "$BUILT_APK" ]]; then
    if [[ -f "$UNSIGNED_APK" ]]; then
      echo "Error: produced unsigned APK ($UNSIGNED_APK). Check keystore.properties values." >&2
    else
      echo "Error: expected signed APK not found at $BUILT_APK" >&2
    fi
    exit 1
  fi

  echo "=== Verifying APK Signature ==="
  verify_apk_signature "$BUILT_APK"

  mkdir -p "$STAGE_DIR"
  cp "$BUILT_APK" "$STAGED_APK"
  (cd "$STAGE_DIR" && shasum -a 256 "$APK_NAME" > "${APK_NAME}.sha256")
  if [[ -f "$MAPPING_SRC" ]]; then
    cp "$MAPPING_SRC" "$STAGED_MAPPING"
  fi
else
  if [[ ! -f "$STAGED_APK" || ! -f "$STAGED_SHA" ]]; then
    echo "Error: staged artifacts not found in $STAGE_DIR. Run without --skip-build first." >&2
    exit 1
  fi
  verify_apk_signature "$STAGED_APK"
fi

APK_SIZE="$(du -h "$STAGED_APK" | awk '{print $1}')"
APK_SHA256="$(awk '{print $1}' "$STAGED_SHA")"

echo ""
echo "=== Staged Pre-release Artifacts ($TAG) ==="
echo "APK:         $STAGED_APK ($APK_SIZE)"
echo "SHA-256:     $APK_SHA256 ($STAGED_SHA)"
if [[ -n "$CERT_FP" ]]; then
  echo "Cert:        $CERT_FP"
fi
if [[ -f "$STAGED_MAPPING" ]]; then
  echo "Mapping:     $STAGED_MAPPING (keep local, do not upload)"
fi
echo ""
echo "Test on device:"
echo "  adb install -r \"$STAGED_APK\""

if [[ "$PUBLISH" != "true" ]]; then
  echo ""
  echo "When ready to publish Pre-release to GitHub (after committing your changes):"
  echo "  ./scripts/release-prerelease.sh --publish --remote origin --skip-build"
  echo "  # or push to your fork:"
  echo "  ./scripts/release-prerelease.sh --publish --remote fork --skip-build"
  exit 0
fi

# Publish mode
if ! command -v gh >/dev/null 2>&1; then
  echo "Error: GitHub CLI (gh) not found. Install gh to publish releases." >&2
  exit 1
fi

if [[ -n "$(git status --porcelain --untracked-files=no)" ]]; then
  echo "Error: git working tree is not clean. Commit or stash changes before publishing." >&2
  git status --short --untracked-files=no >&2
  exit 1
fi

if ! git remote get-url "$REMOTE" >/dev/null 2>&1; then
  echo "Error: git remote '$REMOTE' does not exist." >&2
  exit 1
fi

if [[ ! -f "$NOTES_FILE" ]]; then
  echo "Error: release notes file not found: $NOTES_FILE" >&2
  exit 1
fi

gh auth status >/dev/null

REMOTE_URL="$(git remote get-url "$REMOTE")"
REPO_SLUG="$(echo "$REMOTE_URL" | sed -E 's#(https?://github\.com/|git@github\.com:)##; s#\.git$##')"
if [[ -z "$REPO_SLUG" || "$REPO_SLUG" == "$REMOTE_URL" ]]; then
  echo "Error: could not parse GitHub OWNER/REPO from remote '$REMOTE' ($REMOTE_URL)" >&2
  exit 1
fi

if ! git rev-parse -q --verify "refs/tags/$TAG" >/dev/null; then
  echo "Creating annotated git tag $TAG..."
  git tag -a "$TAG" -m "Pre-release $TAG"
else
  echo "Using existing git tag $TAG"
fi

echo "Pushing tag $TAG to $REMOTE..."
git push "$REMOTE" "refs/tags/$TAG"

if gh release view "$TAG" -R "$REPO_SLUG" >/dev/null 2>&1; then
  echo "Error: GitHub release $TAG already exists on $REPO_SLUG." >&2
  exit 1
fi

echo "Creating GitHub Pre-release $TAG on $REPO_SLUG..."
gh release create "$TAG" \
  -R "$REPO_SLUG" \
  --prerelease \
  --title "SeteaseCloudMusic $TAG" \
  --notes-file "$NOTES_FILE" \
  "$STAGED_APK" \
  "$STAGED_SHA"

echo "Published Pre-release $TAG to https://github.com/$REPO_SLUG/releases/tag/$TAG"
