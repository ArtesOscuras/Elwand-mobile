# Elwand Mobile — Android client

Native Android client for [Elwand](https://github.com/ArtesOscuras/Elwand), a
security workbench that runs on the user's computer. The phone is only a remote
control: Elwand's GUI process owns the agent loop, tools, databases and
sessions, and the app talks to its embedded HTTP + SSE API.

This repository is source-only. The API server lives in the Elwand repository
under `src/api/`; the APK is built locally and is not committed.

## Screens

- **Connect** — server URL + one-time pairing code (or an access token). The
  URL and token are kept in private SharedPreferences (`allowBackup=false`) and
  the app auto-connects on launch.
- **Chat** — streaming assistant text labelled Agent (blue) / Consultor
  (orange), grouped tool rows with pretty JSON args and selectable output,
  queue count and context percentage. The composer is one compact row: a small
  `⇄ agent/consultor` cycle control, a borderless `#141414` input and a plain
  send arrow. While a turn runs the arrow becomes a white stop square
  (`vm.stop()`, same as the console `stop`) and a braille spinner + mode name
  shows activity. Holding the send button for **5 s** compacts the context
  (`POST /chat/compact`, same as the desktop `compact` command).
- **Sessions** — list, switch, create, rename, delete. Deleting the active
  session asks for confirmation (Elwand creates a fresh one and switches).
- **Skills** — per-skill switch, optimistic update with rollback on failure.

## Requirements

- Elwand running on the computer with **Settings → Mobile** enabled (the API
  binds `127.0.0.1:8787` by default).
- Android 8.0+ (minSdk 26).
- A route from the phone to the computer. **Tailscale** is recommended
  (`tailscale serve --bg http://127.0.0.1:8787`, then use the
  `https://<machine>.<tailnet>.ts.net` URL). A trusted LAN or a reverse proxy
  also works; the app accepts any URL.

## Build

Prerequisites: JDK 17+ (JDK 21 works), Android SDK with platform 35 and
build-tools 35. No Android Studio is required.

```bash
cat > local.properties <<EOF
sdk.dir=$HOME/Library/Android/sdk
EOF

JAVA_HOME=$(/usr/libexec/java_home -v 21) \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew assembleDebug

adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The debug
build is signed with the local debug keystore; to update an installed copy keep
the same key or uninstall the old one first. For a release build add a signing
config to `app/build.gradle.kts` and never commit the keystore.

## Stack

Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, Compose BOM 2024.10.01, Material 3,
OkHttp 4.12 + `okhttp-sse`, kotlinx.serialization and Markwon
(core/tables/strikethrough). minSdk 26, compile/target 35.

`MainViewModel` owns the API client and the SSE loop (reconnect 1 s → 15 s,
`since` cursor, `reset` handling) and exposes a `StateFlow`. Cleartext HTTP is
allowed for LAN testing only via `network_security_config`; prefer HTTPS
(Tailscale Serve / Cloudflare Tunnel).

## Server API

The app targets Elwand protocol **2**. Endpoints used (all under `/api/v1`):

| Method | Path | Purpose |
|---|---|---|
| GET | `/ping` | health, version, protocol |
| POST | `/pair` | redeem one-time code → token |
| GET | `/status` | running, queue, context %, provider/model, session, `compacting` |
| GET/POST | `/sessions` | list / create |
| PATCH/DELETE | `/sessions/{id}` | rename / delete (`?force=1` for the active one) |
| POST | `/sessions/{id}/activate` | switch session |
| GET | `/skills` | categories + per-skill state |
| PUT | `/skills/{key}` | enable/disable a skill |
| GET | `/chat/history?limit=` | structured history (messages + tool calls/results) |
| POST | `/chat` | submit `{text, mode}` (`agent`/`consultor`) |
| POST | `/chat/stop` | interrupt the current turn |
| POST | `/chat/compact` | force manual context compaction |
| GET | `/events?since=N` | SSE stream |

Auth: `Authorization: Bearer <token>`. SSE events: `hello`, `status`,
`turn_start`, `user_message`, `assistant_delta`, `tool_start`, `tool_result`,
`turn_end`, `turn_stopped`, `turn_error`, `warning`, `queue`,
`sessions_changed`, `session_activated`, `skills_changed`, `compaction_start`,
`compaction_end`, `reset`.

## Design notes

- Monochrome OpenCode-inspired palette: `#0A0A0A` background, `#141414` /
  `#1E1E1E` surfaces, `#EEEEEE` text, `#808080` muted, `#2B2B2B` borders.
  Colour is reserved for small accents only — Agent `#5C9CF5`, Consultor
  `#F5A742`, live/OK `#7FD88F`, errors `#E06C75`, peach `#FAB283` for the logo,
  links and send arrow.
- Bottom tabs are icon-only (Chat / Sessions / Skills), 20 dp, no Material
  indicator, hidden while the IME is visible.
- The chat is flat: assistant messages have no bubble, user messages use a
  subtle `#1E1E1E` surface, tool calls are flat mono rows with a small status
  dot. Consecutive tool calls (two or more) collapse into one `N tools` row.
- Long-press compaction uses a custom `awaitEachGesture` +
  `withTimeoutOrNull(5000)` on the send button (also exposed as the semantics
  long-click); a shorter press sends or stops.
