# Mozakra (مذاكرة) - Egyptian study planner

- Fully offline: ready generic study templates by grade, custom plan builder, daily checklist with streak, exam countdown.
- Ready templates are GENERIC developer-written study plans, never presented as official ministry schedules (listing + in-app disclaimer).
- Own repo, own release signing key (CI secrets RELEASE_KEYSTORE_B64 / RELEASE_STORE_PASSWORD / RELEASE_KEY_ALIAS), own workflows. Not shared with the egypt-guide repo.
- Ads: real owner AdMob banner (pub-9364958832360252/6428022870). Screenshot builds set NO_ADS=1; store builds always show ads.
- Workflows: Build APK (debug, tag latest-apk), Release APK (store) (signed, tag store-apk, refuses debug signatures), Screenshots (emulator tour, pushes branch shots-out).
