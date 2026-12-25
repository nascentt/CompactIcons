# CompactIcons

CompactIcons is a native Android icon-pack showcase and launcher theme. Icon artwork is by TatosXL; the filtered `appfilter.xml` mappings credit Jahir Fiquitiva and retain the CC BY-SA 4.0 notice. See [`NOTICE.md`](NOTICE.md) for attribution and licensing details.

## What the app does

- Opens directly to the icon gallery with a dark charcoal background, compact toolbar, and searchable grid of white icon artwork.
- Shows **3,116 distinct icons** in the All Icons view.
- Provides the original seven browsing categories: Dock Icons, Drawers, Folders, Games, Google Apps, System, and Dynamic Calendars. Switch categories with the tabs, navigation drawer, or by swiping left/right across the icon grid; the selected category count appears in the toolbar.
- Includes 2,182 launcher component mappings and 19 calendar-prefix mappings.
- Supports search and a dedicated Favorites screen (opened from the star or navigation drawer), rather than filtering the current category. The launcher mark uses the lowercase `ci` letterforms cropped from the pack's `citi` icon, without the surrounding arc or any square/circle frame.
- Uses Android framework APIs with no external runtime libraries.

## Build

Requirements: Android SDK platform 37, Android build tools, JDK 17, and Gradle wrapper (Gradle 9.3.1).

```bash
./gradlew assembleDebug
```

Windows: `gradlew.bat assembleDebug`

APK output: `app/build/outputs/apk/debug/app-debug.apk`. This is debug-signed for local testing, not a production release. Use a persistent private signing key in a protected build environment for releases; never commit signing credentials.

## Credits and licenses

The application code is MIT-licensed. Icon artwork is by TatosXL, and launcher mapping data credits Jahir Fiquitiva under CC BY-SA 4.0. These materials have terms separate from the code license; see [`NOTICE.md`](NOTICE.md).
