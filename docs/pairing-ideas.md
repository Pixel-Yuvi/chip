# Pairing and settings — follow-up ideas

A brainstorm for the phone ↔ laptop link: everything the first real pairing flow (QR in Chip for Windows,
scanner in the Android app, settings page on the phone) leaves open. **None of this is started**; the order is
value, not effort. Effort is a rough size, not a promise.

The current flow, for reference: the Windows app shows `http://<lan-ip>:8766/<code>` as a QR code
(`windows/Chip.Windows/MainWindow.xaml.cs`), the phone scans it in `QrScanActivity`, stores it as the laptop
address (`Prefs.setLaptopUrl`) and reopens the settings page it came from. `LanProxy` accepts any request whose
path starts with `/<code>/` and forwards it to `laptop/bridge.py` with the phone's `Host`/`Origin`.

## 1. Verify the link right after a scan — small

Scanning only saves an address today: if the PC is off, the code changed, or the phone joined another Wi-Fi, the
screen still looks like success. Run the same check `/api/settings/test` already does after a scan and say which
one it was — "Chip on DESKTOP-123 answered" or "saved, but the PC did not answer — check the Wi-Fi and the code".

*Why:* "I scanned it and nothing happened" is the most common pairing complaint, and this removes it with a few
lines and no new state.

## 2. A typed, versioned QR payload — small to medium

The code is a bare URL, so any QR (Wi-Fi, a website, a ticket) scans into the laptop address; the only guard is
"contains a dot". Carry a small payload instead, e.g. `chip:2?u=…&n=DESKTOP-123&v=1.3.6`, and answer a foreign
code with "that is not Chip's pairing code" instead of saving rubbish.

*Why:* it turns a wrong QR into a clear message, and later fields (port, https, laptop name) can be added without
breaking codes already printed or photographed.

## 3. Tell the truth about the network in the Windows pair sheet — medium

`LanInfo.Address` picks one IPv4 address, which can be a VPN or virtual adapter the phone cannot reach. List the
real LAN addresses (Wi-Fi, Ethernet) and let the user pick, fall back to the next port when 8766 is busy instead
of switching the link off, and say plainly when Windows Firewall is likely blocking the port and what to allow.

*Why:* this is the usual cause of "the QR scanned but the face shows nothing"; without it the other improvements
cannot help.

## 4. Rotating code, and a live "the phone is here" signal — small to medium

The token never changes, so a year-old QR photo still works. Offer a new code each time the sheet opens (or a
ten-minute expiry), and use `LanProxy.LastPhoneRequest` — already tracked, never shown — to display "phone last
seen 2 minutes ago" or "not yet".

*Why:* security and confirmation in one change, and the user can tell the phone is talking to *this* PC.

## 5. A "paired PC" card in the phone's settings — medium

Replace the single address field with a card: the laptop's name and address, a green/red pill, **Reconnect**,
**Forget**, the time of the last successful sync, and manual paste kept as a fallback.

*Why:* this is what makes the app feel like a normal app, and gives a one-tap way back when the link drops
instead of hunting for the scanner again.

## 6. Notice a changed laptop address and re-pair in one tap — done, with no tap needed

A DHCP lease change kills the link silently. **Done differently:** `LanFind` asks every address on the phone's
own /24 for the saved `/<code>/stats` and keeps the first one that answers 200; `LinkKeeper` does that by itself
while the face is open, then reloads the page at the new address. Settings has a **Find the PC again** button for
the same search on demand, and the Windows pair sheet re-reads this PC's addresses every time it opens.

This covers the same ground as idea 7 without multicast: the port and the code survive an address change, so only
the address has to be guessed. What is still open is a different *subnet* (guest Wi-Fi, another router) — there
only a real discovery protocol or a new scan helps.

## 7. Find the PC over mDNS, QR as the fallback — large

Advertise `_chip._tcp` from the bridge or the Windows app, list "Chip on DESKTOP-123" in the phone's settings,
and keep the QR for the first run or a network that blocks multicast.

*Why:* the cleanest UX, but it needs multicast on the Android side plus a handshake, so the QR path stays the
default until then.

## 8. A scanner that copes with a weak phone and a dark room — small

A torch button (the M01 Core's camera needs it), an "Open app settings" button when the camera permission was
denied for good, and a short "type the code instead" fallback.

*Why:* today a permanent denial only prints text with no way forward, and pairing has to work on the first try on
an old phone.

## 9. About card: licence, version, and a version handshake — small

An "About" card in the phone's settings with the app version and licence, which PC it is linked to, and the PC's
own bridge/app version — with a warning when the two drift apart.

*Why:* the licence belongs somewhere visible, and a phone APK older than the dashboard explains a whole class of
"that button does nothing" reports. (Not raised anywhere else yet.)

## 10. Keep the pairing code out of the URL path — medium

The code in the path ends up in logs, history and error text. Move it to a header (`X-Chip-Code`) or a short-lived
ticket, and never log it.

*Why:* the real risk is a photographed QR (which idea 4 shrinks), but a token in a URL is wrong hygiene and cheap
to fix.

## 11. One Windows instance, and a way back from "link off" — small

Opening `Chip.exe` twice leaves the second window reporting "port busy" and doing nothing; bring the first window
forward instead. And when the link is off, offer a "Turn the link on" button rather than only the reason.

*Why:* double-clicking the exe again is what a user does when the phone will not connect, and today it looks
broken.

## If only three are done

Ideas **1, 3 and 4** together — verify after the scan, correct LAN address/firewall/port recovery, rotating code
with last-seen — close almost every real pairing complaint in one pass.
