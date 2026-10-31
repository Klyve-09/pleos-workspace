# ConnectWebConsole Host Display Bridge

This process runs on the emulator host and exposes a loopback-only HTTP API for
creating and removing Android Emulator displays. It translates the existing
ConnectWebConsole WindowPolicy API into Android Emulator's
`getDisplayConfigurations` and `setDisplayConfigurations` gRPC calls.

## Requirements

- Android Emulator 34.1.1 or newer with multi-display enabled
- Go 1.22 or newer when building from source
- A standalone Emulator window; embedded/headless Emulator windows cannot show
  secondary display windows

The bridge supports Windows, macOS, and Ubuntu/Linux on amd64 and arm64. It has
no runtime dependency when built with the supplied scripts.

## Run

Start the Emulator first, then run the bridge:

```bash
go run . --avd PleosConnect2
```

The bridge discovers the most recently started matching Emulator and reads its
gRPC port and legacy bearer token from the Emulator discovery file. The token is
never printed. If discovery is unavailable, pass the discovery file explicitly:

```bash
connect-display-bridge --endpoint-file /path/to/pid_1234.ini --avd PleosConnect2
```

If the Emulator does not publish `grpc.token`, start it with token authentication
enabled. These options can be appended to the existing launch command on every
supported host OS:

```bash
emulator -avd PleosConnect2 -grpc 8554 -grpc-use-token
```

For an isolated development machine, the bridge can also connect to an Emulator
started with an explicitly configured insecure gRPC endpoint. This is less safe
than discovery-file token authentication:

```bash
connect-display-bridge --emulator-address 127.0.0.1:8554
```

The default HTTP endpoint is `http://127.0.0.1:8096`. It deliberately rejects
non-loopback bind addresses and browser origins.

## API

```bash
curl http://127.0.0.1:8096/health
curl http://127.0.0.1:8096/api/window-policy/display

curl -X PUT http://127.0.0.1:8096/api/window-policy/display/create \
  -H 'Content-Type: application/json' \
  -d '{"dpi":160,"width":2560,"height":1440,"orientation":"portrait"}'

curl -X PUT http://127.0.0.1:8096/api/window-policy/display/remove \
  -H 'Content-Type: application/json' -d '{}'
```

DISPLAY2 uses Emulator slot 2 because `crp_avd` reserves slot 1 for the
instrument cluster. Create and remove operations preserve every other active
display because `setDisplayConfigurations` treats omitted secondary displays as
deletions.

## Build all platforms

Linux/macOS/Git Bash:

```bash
./scripts/build-all.sh
```

Windows PowerShell:

```powershell
.\scripts\build-all.ps1
```

The resulting binaries are placed in `dist/`.

## Connect the browser UI

The WindowPolicy page is served through ADB at `http://127.0.0.1:8095`. Its
display requests target the bridge origin instead of the Android guest:

```text
http://127.0.0.1:8096/api/window-policy/display
```

The bridge permits CORS only from loopback origins such as
`http://127.0.0.1:8095` and `http://localhost:8095`.

The UI defaults to port `8096`. To use a different bridge address, set it in the
browser console and reload the page:

```javascript
localStorage.setItem('connectDisplayBridgeOrigin', 'http://127.0.0.1:18096');
```
