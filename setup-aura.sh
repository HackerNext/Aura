#!/usr/bin/env bash
set -euo pipefail

echo "=== AURA Director Bootstrap ==="
if [ ! -d ".git" ]; then
  git init
  git branch -M main
fi

git add -A
git commit -m "Initialize AURA Director (CameraX + AI Vision + Pro Manual + Voice Coach)" || echo "Nothing new to commit."

echo ""
echo "Ready to push to GitHub:"
echo "  git remote add origin https://github.com/<YOUR_USERNAME>/<YOUR_REPO>.git"
echo "  git push -u origin main"
echo ""
echo "Once pushed, open the GitHub Actions tab to download app-debug.apk."
