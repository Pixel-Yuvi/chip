# Chip for Windows

The other half of the phone app: a desktop window that runs Chip's laptop bridge and lets the phone reach it over
your Wi-Fi — no Termux, no ssh tunnel, nothing to remember from a command line.

```shell
cd windows
dotnet build Chip.Windows -c Release
Chip.Windows\bin\Release\net8.0-windows\Chip.exe
```

(or double-click that `Chip.exe`). It runs and supervises `laptop/bridge.py` from the Chip folder: it looks upwards
from itself for that folder, and a copy of `Chip.exe` kept elsewhere (the Desktop, say) asks you to point it at the
Chip folder once and remembers the answer.

The first build restores one NuGet package (QRCoder, for the pairing QR code); after that it builds offline.

To keep a copy somewhere outside the folder (the Desktop, for instance), publish it as one file:

```shell
dotnet publish Chip.Windows -c Release -r win-x64 --self-contained false -p:PublishSingleFile=true
```

The single `Chip.exe` that lands in `Chip.Windows\bin\Release\net8.0-windows\win-x64\publish\` needs only the .NET 8
Desktop Runtime. Remember the Chip folder once and that copy works from anywhere.

The release ships that file self-contained instead (`--self-contained true -p:EnableCompressionInSingleFile=true`,
about 69 MB), so a phone-owner who downloads `Chip-1.3.9-windows.exe` needs no .NET install at all.

## What it does

| Part | What it is |
| --- | --- |
| The bridge | `laptop/bridge.py`, unchanged upstream code, run with this PC's Python. Stats, music, typing along, AI alerts, the dashboard and skins all behave exactly as upstream documents. |
| The link | A token-in-the-path HTTP proxy (like `android/bridge-lan.py`) on `0.0.0.0:8766`, forwarding to `127.0.0.1:8765` with the `Host`/`Origin` the bridge insists on, plus CORS. |
| The window | Status of both, the pairing address as a QR code and as text to paste, a Copy button, port/Wi-Fi switches, a new-code button and a live log. |

Start it, then on the phone long-press Chip's icon → **Settings** → **Laptop address** → scan the code in the window
(or paste the address) → Save. The PHONE LINK card turns green within a few seconds, and Chip's laptop screens come alive.

When this PC's address changes later — a new DHCP lease, another Wi-Fi — the phone finds it again by itself: it asks
every address on its own network for the saved port and code, and reloads with the one that answers. The pair sheet
also re-reads this PC's addresses every time it opens, so the QR code it shows is never the old one.

Windows will ask once whether `Chip.exe` may use the network — **allow private networks**, or the phone can't
connect. The port and pairing code are kept in `%APPDATA%\Chip\windows.json`.

## Requirements

- Windows 10 or 11.
- The .NET 8 Desktop Runtime (the SDK is only needed to build).
- Python 3.12+ with `psutil` — either from running `Install Chip.cmd` once (its venv is preferred), or a normal
  Python install with `pip install -r laptop/requirements.txt`. The log says which Python was picked, and what to do
  if `psutil` is missing.

Optional, upstream's Windows gaps: music never-playing info and media keys need the `winrt-*` packages from
`requirements.txt`; GPU, temperatures, volume, the visualizer and cursor-following eyes are Linux-only features and
the dashboard greys them out on Windows.

## If Chip was already installed

`Install Chip.cmd` starts a bridge of its own at login. This app notices that (`already running` in the LAPTOP
BRIDGE card) and just adds the phone link instead of starting a second copy — so the two can be used together, or
you can skip the installer and use only this window.

## Headless

For a scheduled task or a quick check, no window is needed:

```shell
Chip.exe --headless --port 8766 --token ab12cd34 --log chip-link.log
```

It starts the bridge and the link, prints the pairing URL, and runs until stopped. `--local` keeps the link on
127.0.0.1 (no phone), `--no-bridge` links to a bridge you started yourself.

## Security

The code in the path is the whole authorisation: anyone on the Wi-Fi who has it can drive the laptop bridge, the
same as the Termux tunnel allowed. Keep it on a home network, press **New code** if it leaks, or untick **Allow
this Wi-Fi** to keep the link on this PC. Nothing in `laptop/` or `phone/` is modified, so the dashboard's
"Update now" still works.
