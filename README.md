# Clint Browser (Web Edition)

Migrated web edition of the imported **Clint Browser** Android repository (`DrMustafaFathy/test`, source archive retained in `repomix-output-DrMustafaFathy-Browser.git.md`).

Because this container runs **Node.js 22** without JDK, Gradle, Android SDK, or NDK, the native Kotlin/Jetpack Compose APK and Rust/C++ JNI libraries cannot compile directly here. This web edition runs natively on port **3000** using **Vite + React + TypeScript + Express**.

## Included Features
- **Browser Shell & Tabs**: Multi-tab bar, tab drawer with Normal / Incognito sections, pinned tabs, back/forward/reload/home, DuckDuckGo / Brave / Ecosia / Google search engine switcher, **Reader View** (`/api/reader`), and **Web Embed** mode.
- **Clint Home**: Exact vector logo (`ic_clint_logo.xml`), search bar, customizable Quick Access speed-dial tiles, and feature cards.
- **Grabber**: Server-side page scanner (`/api/grab`) with depth 1–2, file type filters (`Videos`, `Subtitles`, `Audio`, `Images`, `Documents`, `Compressed`, `Programs`, `Torrents`, `Other`), custom extension filter, search, list/grid toggle, and batch send to Downloads.
- **Downloads**: Category-grouped queue (`Videos`, `Images`, `Audio`, `Documents`, `Archives`, `Apps`, `Others`), speed limit selector, manual link entry, pause/resume/remove, and direct download links.
- **Bookmarks & History**: Folders, search, Netscape HTML bookmark export, and history (automatically skips Incognito tabs).
- **Quiver Guard & Website Blocker**: HaGeZi category toggles (`gambling`, `malware`, `piracy`, `porn`, `scam`, `social`) and custom domain blocking rules enforced on navigation.
- **User Scripts**: Create, edit, toggle, and delete Tampermonkey-style scripts with metadata header parsing (`@name`, `@version`, `@match`, `@grant`).
- **Theme Studio & Profiles**: Light/Dark mode, 24 accent palettes from `AccentPalettes.kt`, 5 surface intensities, and multi-profile management persisted in `localStorage`.

## Scripts
- `npm run dev` — Start Express + Vite dev server on `http://0.0.0.0:3000`
- `npm run build` — Build production bundle to `dist/`
- `npm run lint` — TypeScript check (`tsc --noEmit`)
