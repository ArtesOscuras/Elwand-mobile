# Elwand Mobile (Android)

Native Android client for an Elwand instance running on your computer. It talks
to Elwand's embedded HTTP + SSE API, so the agent, tools, databases and sessions
all keep running on the desktop; the phone is only a remote control.

## What it can do

- **Chat with the agent**: send prompts, read streamed answers and stop a turn.
- **Agent / Consultor**: the button left of the composer cycles between Agent
  (blue) and Consultor (orange). Messages are labelled with the mode that
  produced them; changes apply to the next prompt.
- **See tool activity live**: every tool (`bash`, `read`, `webfetch`…) appears as
  a compact row while it runs. Consecutive calls collapse into one `N tools`
  row; tap it to expand the individual rows, then tap a row for the full
  arguments and output.
- **Sessions**: list, switch, create, rename and delete sessions. Deleting the
  active session asks for confirmation (Elwand creates a new one and switches).
- **Skills**: see every bundled skill, whether it is enabled, and toggle it.
  Changes apply to the next agent request.

Not included (yet): the Tk console/GUI, inventory views, file downloads, image
or PDF attachments, background notifications, and cycling on to Elwand console
commands.

## Requirements

- Elwand running on the computer (the GUI process owns the agent loop).
- Android 8.0+ (minSdk 26) for the APK.
- A route from the phone to the computer. **Tailscale is recommended**; see
  below.

## 1. Enable the API in Elwand

1. Open **Settings → Mobile**.
2. Turn on **Remote API server**. It binds to `127.0.0.1:8787` by default.
3. Press **Generate** under *Pairing code*. The 8-character code (e.g.
   `Y2PN-DTHV`) is valid for 5 minutes and can be used once.

The tab also shows the local URL and, when Tailscale is detected, the
`https://…ts.net` address. **Show/Copy** reveals the long-lived access token, and
**Regenerate** revokes every paired device.

## 2. Reach it from the phone

### Tailscale (recommended)

Install Tailscale on the computer and on the phone, sign in with the same
account, then on the computer run:

```bash
tailscale serve --bg http://127.0.0.1:8787
tailscale serve status
```

Use the printed `https://<machine>.<tailnet>.ts.net` URL in the app. No ports
are opened, the API stays on loopback, and traffic is encrypted by WireGuard.
The app works from any network (mobile data included) while Tailscale is
connected.

Alternative: bind **All interfaces** in Settings → Mobile and use the machine's
Tailscale IP (`http://100.x.y.z:8787`) or LAN IP. HTTP is unencrypted; only do
this on a trusted network. Cloudflare Tunnel, ngrok or your own reverse proxy
also work — the app accepts any URL.

## 3. Build the APK

Prerequisites: JDK 17+ (JDK 21 works), Android SDK with platform 35 and
build-tools 35. No Android Studio is required.

```bash
cat > local.properties <<EOF
sdk.dir=$HOME/Library/Android/sdk
EOF

JAVA_HOME=$(/usr/libexec/java_home -v 21) \
ANDROID_HOME=$HOME/Library/Android/sdk \
./gradlew assembleDebug
```

The APK is written to:

```
app/build/outputs/apk/debug/app-debug.apk
```

Install it on a phone connected over USB:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or copy the APK to the phone and allow "install unknown apps". The debug build
is signed with the local debug keystore, which is fine for personal use. For a
release build, add a keystore/signing config to `app/build.gradle.kts`; do not
commit the keystore or its password.

To update an installed APK, use the same signing key (the debug keystore stays
in `~/.android/debug.keystore`), or uninstall the old copy first.

## 4. Pair the phone

1. Open the app. Enter the URL (`https://…ts.net`, or `http://…:8787`).
2. Enter the pairing code from Settings → Mobile.
3. Tap **Connect**. The app stores the URL, server name and token and
   auto-connects on the next launch.

If you already have the access token, tap **Use an access token** and paste it
instead of the code. **Reconnect to saved server** reuses the stored token.

## Look

The app uses a monochrome dark theme inspired by OpenCode's default theme: a
near-black background (`#0A0A0A`), gray surfaces (`#141414`/`#1E1E1E`), white
text and gray secondary text. Colour appears only as small accents: blue
**Agent**, orange **Consultor**, green live/OK and tool dots, red errors, and
peach for the logo, links and the send arrow. The transcript is flat: assistant
answers have no bubble, user messages use a subtle gray surface, and tool calls
are compact mono rows with expandable arguments and output. Consecutive tool
calls are grouped into one collapsed row (`4 tools`, names with counts); tap it
to expand the individual rows, then tap a row for its arguments and output.

## Screens

- **Chat**: streaming assistant text (Markdown) labelled Agent/Consultor,
  grouped tool rows with parameters/output, queue count and context percentage
  in the top bar. The composer is one compact row: a small `⇄ agent/consultor`
  cycle control, a borderless dark input, and a plain arrow. While a turn runs
  the arrow becomes a white stop square and a braille spinner + mode name shows
  activity. Holding the arrow for 5 seconds compacts the context (same as the
  desktop `compact` command) and shows `compacting` while it runs. The bottom
  tabs are icon-only (no labels).
- **Sessions**: active session highlighted; menu per session for rename/delete;
  `+` for a new session. Switching reloads that session's conversation on the
  phone.
- **Skills**: grouped by category; the switch calls Elwand immediately. If the
  request fails, the state is rolled back and the error is shown.
- **Top bar**: connection dot (`live` / `sync`), server, active session,
  provider/model; menu for reconnect, disconnect and forget server.

Sessions and skills are shared with the desktop: changing them on the phone is
visible in the Elwand GUI, and vice versa.

## Security notes

- The token is equivalent to running commands as your user on the computer.
  Never expose the API over plain HTTP on the public internet.
- Prefer loopback + Tailscale Serve (HTTPS). Cloudflare Tunnel or a reverse
  proxy with TLS also work.
- Pairing codes are one-time and expire after 5 minutes. Auth failures are
  rate-limited. Rotate the token in Settings → Mobile to revoke all devices.
- The app stores the token in private SharedPreferences and sets
  `allowBackup="false"`, so it is not copied to cloud backups. A future version
  can move it to a Keystore-backed store.

## Troubleshooting

| Symptom | Fix |
|---|---|
| `Unauthorized` / `Invalid or expired pairing code` | Generate a new code (5 min, one use) or paste the access token. If the token was rotated, pair again. |
| `Connection lost. Reconnecting…` | The server stopped or the network changed. The app retries with backoff; check that Elwand is running and `tailscale serve status` is healthy. |
| `HTTP 501` | You are running an old Elwand build with the keep-alive body bug; update and restart Elwand. |
| `Cleartext HTTP traffic not permitted` | This build allows cleartext, but prefer the HTTPS Tailscale URL. |
| Emulator cannot connect | The host loopback is `http://10.0.2.2:8787` from inside the Android emulator. On a physical phone use the Tailscale/LAN IP. |
| The Mac went to sleep | The server is not reachable while the computer sleeps; wake it. Elwand must stay open. |
| Phone shows an old session list | Pull the app back to the foreground (SSE reconnects) or use Reconnect in the menu. |

## Development

- `data/` — `ApiClient` (OkHttp/SSE), serializable DTOs, `SettingsStore`.
- `vm/` — `MainViewModel`: connection, SSE loop, session/skill actions, state.
- `ui/` — Compose screens (`ConnectScreen`, `ChatScreen`, `SessionsScreen`,
  `SkillsScreen`), theme and shared widgets.
- Logs: `adb logcat | grep -i elwand`.
- The API protocol lives in `src/api/server.py`; the desktop integration is in
  `src/gui/remote.py` and `src/gui/app.py`.

The app has no AI of its own: all inference, tools and data stay on the Elwand
host.
