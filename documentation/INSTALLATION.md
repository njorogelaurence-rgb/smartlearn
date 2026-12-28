# Installation
## Android
1. Install the latest Android Studio.
2. File > Open, choose the `android` folder (not the top folder).
3. Wait for Gradle sync (needs internet). Accept any SDK 35 download. Skip upgrade prompts for now.
4. On the phone: Settings > About phone, tap Build number 7 times, then turn on USB debugging in Developer options.
5. Connect the phone and press Run.

To test: right-click `app/src/test` > Run tests.

## Backend (optional in Phase 1)
Install Node.js, then in `cloudflare`: `npm install`, `npm run dev`, and open http://localhost:8787/api/health
