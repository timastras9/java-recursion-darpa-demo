#!/usr/bin/env bash
# ---------------------------------------------------------------------
# Build and run DARPA Drone Dispatch on macOS / Linux.
# Usage:  ./run.sh
# ---------------------------------------------------------------------
set -e

cd "$(dirname "$0")"

# --- Java check ---
if ! command -v javac >/dev/null 2>&1; then
  echo "ERROR: 'javac' not found. Install Java 11+ (Temurin/OpenJDK)."
  echo "  macOS:  brew install --cask temurin"
  echo "  Ubuntu: sudo apt install default-jdk"
  exit 1
fi

# --- .env warning ---
if [ ! -f .env ]; then
  echo "NOTE: no .env file found -- the program will run but the Grok"
  echo "      tactical decisions will be skipped."
  echo "      To enable Grok: cp .env.example .env  and paste your key."
  echo
fi

echo "Compiling..."
javac RecursiveMin/*.java

echo "Running..."
java -cp . RecursiveMin.DroneDispatch
