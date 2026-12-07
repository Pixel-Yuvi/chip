#!/usr/bin/env python3
"""Expose the Chip bridge to the Android app over your home Wi-Fi.

laptop/bridge.py only listens on 127.0.0.1:8765 and refuses anything whose Host isn't loopback, which is why
Chip in Termux reached it through an ssh tunnel. The app has no ssh client, so this small proxy listens on the
LAN and forwards to the bridge over loopback, adding the Origin the bridge requires.

Every request must carry the pairing token in its path, so another device on the Wi-Fi cannot drive your laptop.
Nothing in the Chip folder is changed: stop this script and the bridge is loopback-only again.

    python android/bridge-lan.py                    # makes a token up and prints the URL to paste
    python android/bridge-lan.py --token ab12cd34   # keep the same token
    python android/bridge-lan.py --port 8766        # another port

Start laptop/bridge.py first (the Chip installer does that), then paste the printed URL into
Chip -> Settings -> "Laptop address" (long-press Chip's icon in the launcher).
"""

import argparse
import http.client
import json
import secrets
import socket
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlsplit

# The bridge accepts this origin and it is the phone page's own, so the phone keeps its identity: the bridge keeps
# refusing dashboard-only routes (link settings, pairing) to it, exactly as it does for the page through sshd.
BRIDGE = ("127.0.0.1", 8765)
ORIGIN = "http://127.0.0.1:8080"


def lan_ip():
    """This laptop's address on the home network (a UDP connect sends nothing)."""
    probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        probe.connect(("8.8.8.8", 80))
        return probe.getsockname()[0]
    except OSError:
        return "127.0.0.1"
    finally:
        probe.close()


class Proxy(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    token = ""

    # keep the console quiet apart from real problems (the page polls /stats constantly)
    def log_message(self, fmt, *args):
        pass

    def do_OPTIONS(self):
        self.reply(204, "application/json", b"", cors_only=True)

    def do_GET(self):
        self.forward("GET")

    def do_POST(self):
        self.forward("POST")

    def target(self):
        """The bridge path with the token stripped, or None when the token is wrong."""
        split = urlsplit(self.path)
        prefix = "/" + self.token
        if not split.path.startswith(prefix + "/"):
            return None
        rest = split.path[len(prefix):]
        return rest + ("?" + split.query if split.query else "")

    def forward(self, method):
        path = self.target()
        if path is None:
            self.reply(403, "application/json", b'{"error":"bad token"}')
            return

        length = int(self.headers.get("Content-Length") or 0)
        body = self.rfile.read(length) if length > 0 else None

        headers = {"Host": "127.0.0.1:8765", "Origin": ORIGIN, "Accept": "*/*"}
        content_type = self.headers.get("Content-Type")
        if content_type:
            headers["Content-Type"] = content_type
        if body is not None:
            headers["Content-Length"] = str(len(body))

        connection = http.client.HTTPConnection(*BRIDGE, timeout=90)
        try:
            connection.request(method, path, body=body, headers=headers)
            response = connection.getresponse()
            data = response.read()
            status = response.status
            mime = response.getheader("Content-Type") or "application/json"
        except OSError:
            self.reply(502, "application/json", b'{"error":"offline"}')
            return
        finally:
            connection.close()

        self.reply(status, mime, data)

    def reply(self, status, mime, body, cors_only=False):
        self.send_response(status)
        if not cors_only:
            self.send_header("Content-Type", mime)
            self.send_header("Content-Length", str(len(body)))
        else:
            self.send_header("Content-Length", "0")
        self.send_header("Cache-Control", "no-cache")
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "*")
        self.end_headers()
        if body and not cors_only:
            try:
                self.wfile.write(body)
            except BrokenPipeError:
                pass


def main():
    parser = argparse.ArgumentParser(description="Expose the Chip bridge to the phone app over the home Wi-Fi.")
    parser.add_argument("--port", type=int, default=8766, help="port to listen on (default 8766)")
    parser.add_argument("--bind", default="0.0.0.0", help="address to listen on (default: every interface)")
    parser.add_argument("--token", default=None, help="pairing token (default: made up at startup)")
    args = parser.parse_args()

    token = (args.token or secrets.token_hex(4)).strip().strip("/")
    if not token:
        parser.error("--token must not be empty")

    Proxy.token = token
    try:
        server = ThreadingHTTPServer((args.bind, args.port), Proxy)
    except OSError as error:
        print(f"Can't listen on {args.bind}:{args.port} — {error}", file=sys.stderr)
        print("Is bridge-lan.py already running, or is the port used by something else?", file=sys.stderr)
        return 1

    url = f"http://{lan_ip()}:{args.port}/{token}"
    print()
    print("  Chip laptop link")
    print(f"    bridge:  http://127.0.0.1:8765  (laptop/bridge.py — keep it running)")
    print(f"    proxy:   http://{lan_ip()}:{args.port}")
    print()
    print("  Paste this into Chip on the phone")
    print("  (long-press Chip's icon -> Settings -> \"Laptop address\"):")
    print()
    print(f"    {url}")
    print()
    print("  Only a device that knows the token can use it. Home Wi-Fi only; stop this script")
    print("  (Ctrl+C) and the bridge is loopback-only again.")
    print()
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\n  stopped")
    finally:
        server.server_close()
    return 0


if __name__ == "__main__":
    sys.exit(main())
