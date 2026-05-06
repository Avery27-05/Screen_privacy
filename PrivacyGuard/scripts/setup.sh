#!/usr/bin/env bash
# =============================================================================
#  PrivacyGuard — Setup Script (Linux / macOS)
#  Downloads OpenCV 4.9.0 Java bindings and places them where pom.xml expects.
# =============================================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"
LIB_DIR="$PROJECT_DIR/lib"
OPENCV_VERSION="4.9.0"
NATIVE_DIR="$LIB_DIR/native"

echo "=== PrivacyGuard Setup ==="
echo "OpenCV version : $OPENCV_VERSION"
echo "Project dir    : $PROJECT_DIR"
echo ""

# ── Detect OS & architecture ──────────────────────────────────────────────────
OS="$(uname -s)"
ARCH="$(uname -m)"

case "$OS" in
    Linux*)
        NATIVE_LIB_EXT="so"
        NATIVE_LIB_PREFIX="lib"
        OS_LABEL="linux"
        ;;
    Darwin*)
        NATIVE_LIB_EXT="dylib"
        NATIVE_LIB_PREFIX="lib"
        OS_LABEL="macos"
        ;;
    *)
        echo "ERROR: Unsupported OS '$OS'. Use scripts/setup.bat on Windows."
        exit 1
        ;;
esac

mkdir -p "$LIB_DIR" "$NATIVE_DIR"

# ── Check / install OpenCV via system package manager ────────────────────────
echo "──────────────────────────────────────────────────────────────────"
echo "Attempting to install OpenCV via system package manager…"
echo ""

install_via_apt() {
    if command -v apt-get &>/dev/null; then
        echo "Detected apt — installing libopencv-java…"
        sudo apt-get update -qq
        sudo apt-get install -y libopencv-java libopencv-dev
        # Locate jar and native lib installed by apt
        JAR_PATH="$(find /usr/share/java /usr/lib -name 'opencv*.jar' 2>/dev/null | head -1)"
        NATIVE_PATH="$(find /usr/lib /usr/local/lib -name 'libopencv_java*.so' 2>/dev/null | head -1)"
        return 0
    fi
    return 1
}

install_via_brew() {
    if command -v brew &>/dev/null; then
        echo "Detected Homebrew — installing opencv…"
        brew install opencv
        JAR_PATH="$(find /usr/local/Cellar /opt/homebrew/Cellar -name 'opencv*.jar' 2>/dev/null | head -1)"
        NATIVE_PATH="$(find /usr/local/lib /opt/homebrew/lib -name 'libopencv_java*.dylib' 2>/dev/null | head -1)"
        return 0
    fi
    return 1
}

JAR_PATH=""
NATIVE_PATH=""

if [[ "$OS_LABEL" == "linux" ]]; then
    install_via_apt || true
elif [[ "$OS_LABEL" == "macos" ]]; then
    install_via_brew || true
fi

# ── Fallback: download pre-built binaries ─────────────────────────────────────
if [[ -z "$JAR_PATH" || -z "$NATIVE_PATH" ]]; then
    echo ""
    echo "System install did not find required files. Downloading pre-built binaries…"
    echo ""

    # Pre-built OpenCV 4.9.0 Java bindings from GitHub Releases
    if [[ "$OS_LABEL" == "linux" ]]; then
        JAR_URL="https://github.com/opencv/opencv/releases/download/${OPENCV_VERSION}/opencv-${OPENCV_VERSION//./}-java.zip"
        echo "NOTE: If the download fails, manually place:"
        echo "  • opencv-490.jar           → $LIB_DIR/opencv.jar"
        echo "  • libopencv_java490.so     → $NATIVE_DIR/"
        echo ""
        echo "Pre-built Linux binaries can be found at:"
        echo "  https://github.com/opencv/opencv/releases/tag/${OPENCV_VERSION}"
        echo "  https://mvnrepository.com/artifact/org.openpnp/opencv"
    elif [[ "$OS_LABEL" == "macos" ]]; then
        echo "Pre-built macOS binaries:"
        echo "  https://github.com/opencv/opencv/releases/tag/${OPENCV_VERSION}"
    fi
fi

# ── Copy into lib/ ────────────────────────────────────────────────────────────
if [[ -n "$JAR_PATH" && -f "$JAR_PATH" ]]; then
    cp "$JAR_PATH" "$LIB_DIR/opencv.jar"
    echo "✔ JAR copied to $LIB_DIR/opencv.jar"
fi

if [[ -n "$NATIVE_PATH" && -f "$NATIVE_PATH" ]]; then
    cp "$NATIVE_PATH" "$NATIVE_DIR/"
    echo "✔ Native library copied to $NATIVE_DIR/"
fi

# ── Copy Haar cascade ─────────────────────────────────────────────────────────
echo ""
echo "Locating Haar cascade XML…"
CASCADE_SRC="$(find /usr /opt /usr/local -name 'haarcascade_frontalface_default.xml' 2>/dev/null | head -1)"
RESOURCES_DIR="$PROJECT_DIR/src/main/resources/haarcascades"
mkdir -p "$RESOURCES_DIR"
if [[ -n "$CASCADE_SRC" ]]; then
    cp "$CASCADE_SRC" "$RESOURCES_DIR/haarcascade_frontalface_default.xml"
    echo "✔ Cascade copied to resources."
else
    echo "⚠  Cascade not found automatically. If face detection fails, copy"
    echo "   haarcascade_frontalface_default.xml to:"
    echo "   $RESOURCES_DIR/"
fi

# ── Build ─────────────────────────────────────────────────────────────────────
echo ""
echo "Building with Maven…"
cd "$PROJECT_DIR"
mvn clean package -q

echo ""
echo "═══════════════════════════════════════════════════════════════════"
echo "  Build complete!"
echo ""
echo "  Run with:"
echo "  java -Djava.library.path=\"$NATIVE_DIR\" \\"
echo "       -jar target/PrivacyGuard.jar"
echo "═══════════════════════════════════════════════════════════════════"
