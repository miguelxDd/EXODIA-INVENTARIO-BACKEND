---
name: karma-edge-wsl
description: How to run Karma specs from WSL here (no Linux browser) using Windows Edge
metadata:
  type: reference
---

Karma's ChromeHeadless launcher cannot start msedge.exe from WSL. Working recipe: karma config in the scratchpad with `browsers: []`, `singleRun: true` and the jasmine + chrome-launcher plugins; run `npx ng test --watch=false --karma-config=<that file>` in background, then start Edge by hand: `msedge.exe --headless=new --disable-gpu --user-data-dir=C:\...\tmp http://localhost:9876/`. Kill the Edge instance afterwards by its user-data-dir.

For screenshots against a private `ng serve`, the login needs Origin http://localhost:4200: copy the proxy config adding `"headers": {"Origin": "http://localhost:4200"}` to each entry.
