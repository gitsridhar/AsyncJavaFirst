#!/usr/bin/env bash
# build.sh – Downloads Maven 3.9 if not found, then builds and runs the demo
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
MVN_VERSION="3.9.6"
MVN_HOME="${HOME}/.local/maven-${MVN_VERSION}"
MVN="${MVN_HOME}/bin/mvn"

# ── 1. Locate or install Maven ──────────────────────────────────────────────
if ! command -v mvn &>/dev/null && [[ ! -x "${MVN}" ]]; then
    echo "Maven not found – downloading ${MVN_VERSION}..."
    ARCHIVE="apache-maven-${MVN_VERSION}-bin.tar.gz"
    URL="https://archive.apache.org/dist/maven/maven-3/${MVN_VERSION}/binaries/${ARCHIVE}"
    TMP=$(mktemp -d)
    curl -fsSL "${URL}" -o "${TMP}/${ARCHIVE}"
    mkdir -p "${MVN_HOME}"
    tar -xzf "${TMP}/${ARCHIVE}" -C "${HOME}/.local/"
    mv "${HOME}/.local/apache-maven-${MVN_VERSION}"/* "${MVN_HOME}/" 2>/dev/null || true
    rm -rf "${TMP}"
    echo "Maven installed at ${MVN_HOME}"
fi

MVN_CMD="${MVN}"
if command -v mvn &>/dev/null; then
    MVN_CMD="mvn"
fi

# ── 2. Ensure JAVA_HOME points to a real JDK (not the browser JRE plug-in) ──
# Try /usr/libexec/java_home with the JDK flag first; fall back to the known
# JDK directory on this machine.
JDK_HOME=""
for candidate in \
    "$(/usr/libexec/java_home -v 1.8 2>/dev/null || true)" \
    "/Library/Java/JavaVirtualMachines/jdk1.8.0_311.jdk/Contents/Home" \
    "/Library/Java/JavaVirtualMachines/jdk1.8.0_381.jdk/Contents/Home"; do
    if [[ -x "${candidate}/bin/javac" ]]; then
        JDK_HOME="${candidate}"
        break
    fi
done

if [[ -z "${JDK_HOME}" ]]; then
    echo "ERROR: Could not locate a JDK with javac. Please set JAVA_HOME manually." >&2
    exit 1
fi
export JAVA_HOME="${JDK_HOME}"
echo "Using JAVA_HOME=${JAVA_HOME:-<default>}"
java -version

# ── 3. Build ─────────────────────────────────────────────────────────────────
cd "${PROJECT_DIR}"
echo ""
echo "Building project..."
"${MVN_CMD}" clean package -q

# ── 4. Run ───────────────────────────────────────────────────────────────────
echo ""
echo "Running benchmark..."
java -jar target/benchmarks.jar

echo ""
echo "Running demo..."
java -jar target/benchmarks.jar demo
