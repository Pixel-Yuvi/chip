using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Threading;
using System.Threading.Tasks;

namespace ChipDesktop
{
    /// <summary>
    /// The phone's way in. <c>laptop/bridge.py</c> only listens on 127.0.0.1:8765 and refuses any Host that isn't
    /// loopback, which is why Chip in Termux reached it through an ssh tunnel. The phone app has no ssh client, so this
    /// listens on the home Wi-Fi and forwards to the bridge with the Host and Origin it insists on — the same contract
    /// as <c>android/bridge-lan.py</c>. Every request must carry the pairing code in its path.
    /// </summary>
    public sealed class LanProxy : IDisposable
    {
        /// <summary>
        /// The phone page's own origin: the bridge accepts it, and it keeps the phone's identity, so dashboard-only
        /// routes (link settings, pairing) stay refused to it just as they were over the sshd tunnel.
        /// </summary>
        public const string PhoneOrigin = "http://127.0.0.1:8080";
        const string Loopback = "127.0.0.1";
        const int MaxBody = 32 * 1024 * 1024;

        readonly object gate = new();
        TcpListener? listener;
        CancellationTokenSource? cts;

        public LanProxy(string bindAddress, int port, string token)
        {
            BindAddress = bindAddress;
            Port = port;
            Token = token;
        }

        public string BindAddress { get; private set; }
        public int Port { get; private set; }
        public string Token { get; private set; }

        /// <summary>The address the pairing URL is written with, when the window picks one of several LAN addresses.</summary>
        public string? UrlHost { get; set; }
        public bool Running { get; private set; }

        /// <summary>When the phone last made a request through the link (nothing is remembered across restarts).</summary>
        public DateTime? LastPhoneRequest { get; private set; }

        public string Url => $"http://{(BindAddress == "0.0.0.0" ? UrlHost ?? LanInfo.Address : "127.0.0.1")}:{Port}/{Token}";

        public event Action<string>? Log;

        public bool Start()
        {
            lock (gate)
            {
                if (Running) return true;
                try
                {
                    listener = new TcpListener(IPAddress.Parse(BindAddress), Port);
                    listener.Start(64);
                }
                catch (Exception error)
                {
                    listener = null;
                    Log?.Invoke($"can't listen on {BindAddress}:{Port} — {error.Message}");
                    return false;
                }
                cts = new CancellationTokenSource();
                Running = true;
                _ = Task.Run(() => AcceptLoop(cts.Token));
            }
            Log?.Invoke($"listening on {BindAddress}:{Port}");
            return true;
        }

        /// <summary>Move the link to a new port, address or pairing code (the window's Apply / New code).</summary>
        public bool Apply(int port, string bindAddress, string token)
        {
            Stop();
            BindAddress = bindAddress;
            Port = port;
            Token = token;
            LastPhoneRequest = null;
            return Start();
        }

        public void Stop()
        {
            CancellationTokenSource? stop;
            TcpListener? open;
            lock (gate)
            {
                if (!Running) return;
                Running = false;
                stop = cts;
                open = listener;
                cts = null;
                listener = null;
            }
            try { stop?.Cancel(); }
            catch (Exception) { }
            try { open?.Stop(); }
            catch (Exception) { }
            Log?.Invoke("link stopped");
        }

        async Task AcceptLoop(CancellationToken token)
        {
            while (!token.IsCancellationRequested)
            {
                TcpClient client;
                try
                {
                    TcpListener? local = listener;
                    if (local is null) break;
                    client = await local.AcceptTcpClientAsync(token).ConfigureAwait(false);
                }
                catch (OperationCanceledException) { break; }
                catch (ObjectDisposedException) { break; }
                catch (SocketException) { break; }
                _ = Task.Run(() => Handle(client), CancellationToken.None);
            }
        }

        void Handle(TcpClient client)
        {
            try
            {
                client.NoDelay = true;
                client.ReceiveTimeout = 30000;
                client.SendTimeout = 90000;
                using (client)
                using (NetworkStream stream = client.GetStream())
                using (var input = new BufferedStream(stream, 16 * 1024))
                {
                    string head = ReadHead(input);
                    if (head.Length == 0) return;

                    string[] lines = head.Split("\r\n");
                    string[] request = lines[0].Split(' ');
                    if (request.Length < 2)
                    {
                        WriteJson(stream, 400, "{\"error\":\"bad request\"}");
                        return;
                    }
                    string method = request[0].ToUpperInvariant();
                    string target = request[1];

                    var headers = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
                    foreach (string line in lines.Skip(1))
                    {
                        int colon = line.IndexOf(':');
                        if (colon > 0) headers[line[..colon].Trim()] = line[(colon + 1)..].Trim();
                    }

                    if (method == "OPTIONS")
                    {
                        WriteEmpty(stream);
                        return;
                    }

                    string? path = StripToken(target);
                    if (path is null)
                    {
                        Log?.Invoke("refused a request without the right code");
                        WriteJson(stream, 403, "{\"error\":\"bad token\"}");
                        return;
                    }

                    int length = headers.TryGetValue("Content-Length", out string? stated) && int.TryParse(stated, out int size) ? size : 0;
                    byte[]? body = null;
                    if (length > 0)
                    {
                        if (length > MaxBody)
                        {
                            WriteJson(stream, 413, "{\"error\":\"too large\"}");
                            return;
                        }
                        body = new byte[length];
                        int read = 0;
                        while (read < length)
                        {
                            int got = input.Read(body, read, length - read);
                            if (got <= 0) break;
                            read += got;
                        }
                        if (read < length) Array.Resize(ref body, read);
                    }

                    LastPhoneRequest = DateTime.UtcNow;
                    (int status, string mime, byte[] data) = Forward(method, path, headers, body);
                    WriteResponse(stream, status, mime, data);
                }
            }
            catch (Exception error)
            {
                Log?.Invoke("link: " + error.Message);
            }
        }

        /// <summary>The bridge path (and query) with the code taken off, or null when the code is wrong.</summary>
        string? StripToken(string target)
        {
            string prefix = "/" + Token;
            if (target.Length <= prefix.Length || !target.StartsWith(prefix + "/", StringComparison.Ordinal)) return null;
            return target[prefix.Length..];
        }

        (int Status, string Mime, byte[] Data) Forward(string method, string path, Dictionary<string, string> headers, byte[]? body)
        {
            try
            {
                using var bridge = new TcpClient();
                bridge.Connect(IPAddress.Loopback, BridgeHost.Port);
                bridge.ReceiveTimeout = 90000;
                bridge.SendTimeout = 90000;
                using NetworkStream stream = bridge.GetStream();

                var request = new StringBuilder();
                request.Append(method).Append(' ').Append(path).Append(" HTTP/1.1\r\n");
                request.Append("Host: ").Append(Loopback).Append(':').Append(BridgeHost.Port).Append("\r\n");
                request.Append("Origin: ").Append(PhoneOrigin).Append("\r\n");
                request.Append("Accept: */*\r\n");
                request.Append("Connection: close\r\n");
                if (headers.TryGetValue("Content-Type", out string? contentType))
                {
                    request.Append("Content-Type: ").Append(contentType).Append("\r\n");
                }
                if (body is not null) request.Append("Content-Length: ").Append(body.Length).Append("\r\n");
                request.Append("\r\n");

                byte[] head = Encoding.UTF8.GetBytes(request.ToString());
                stream.Write(head, 0, head.Length);
                if (body is not null) stream.Write(body, 0, body.Length);
                stream.Flush();

                using var response = new BufferedStream(stream, 32 * 1024);
                string reply = ReadHead(response);
                if (reply.Length == 0) return (502, "application/json", Encoding.UTF8.GetBytes("{\"error\":\"offline\"}"));

                string[] lines = reply.Split("\r\n");
                string[] statusLine = lines[0].Split(' ');
                int status = statusLine.Length >= 2 && int.TryParse(statusLine[1], out int parsed) ? parsed : 502;
                string mime = "application/json";
                int contentLength = -1;
                foreach (string line in lines.Skip(1))
                {
                    int colon = line.IndexOf(':');
                    if (colon <= 0) continue;
                    string name = line[..colon].Trim();
                    string value = line[(colon + 1)..].Trim();
                    if (name.Equals("Content-Type", StringComparison.OrdinalIgnoreCase)) mime = value;
                    else if (name.Equals("Content-Length", StringComparison.OrdinalIgnoreCase)) int.TryParse(value, out contentLength);
                }

                byte[] data;
                if (contentLength >= 0)
                {
                    data = new byte[contentLength];
                    int read = 0;
                    while (read < contentLength)
                    {
                        int got = response.Read(data, read, contentLength - read);
                        if (got <= 0) break;
                        read += got;
                    }
                    if (read < contentLength) Array.Resize(ref data, read);
                }
                else
                {
                    using var buffer = new MemoryStream();
                    response.CopyTo(buffer);
                    data = buffer.ToArray();
                }
                return (status, mime, data);
            }
            catch (Exception)
            {
                return (502, "application/json", Encoding.UTF8.GetBytes("{\"error\":\"offline\"}"));
            }
        }

        static string ReadHead(Stream input)
        {
            var bytes = new List<byte>(512);
            int matched = 0;
            while (matched < 4)
            {
                int b = input.ReadByte();
                if (b < 0) break;
                bytes.Add((byte)b);
                if ((matched == 0 || matched == 2) && b == '\r') matched++;
                else if ((matched == 1 || matched == 3) && b == '\n') matched++;
                else matched = b == '\r' ? 1 : 0;
                if (bytes.Count > 65536) throw new IOException("header too large");
            }
            return Encoding.UTF8.GetString(bytes.ToArray());
        }

        static void WriteJson(Stream stream, int status, string json) =>
            WriteResponse(stream, status, "application/json", Encoding.UTF8.GetBytes(json));

        static void WriteEmpty(Stream stream)
        {
            byte[] head = Encoding.ASCII.GetBytes(
                "HTTP/1.1 204 No Content\r\nContent-Length: 0\r\nCache-Control: no-cache\r\n" + Cors + "Connection: close\r\n\r\n");
            stream.Write(head, 0, head.Length);
            stream.Flush();
        }

        static void WriteResponse(Stream stream, int status, string mime, byte[] data)
        {
            var head = new StringBuilder();
            head.Append("HTTP/1.1 ").Append(status).Append(' ').Append(Reason(status)).Append("\r\n");
            head.Append("Content-Type: ").Append(mime).Append("\r\n");
            head.Append("Content-Length: ").Append(data.Length).Append("\r\n");
            head.Append("Cache-Control: no-cache\r\n");
            head.Append(Cors);
            head.Append("Connection: close\r\n\r\n");
            byte[] bytes = Encoding.UTF8.GetBytes(head.ToString());
            stream.Write(bytes, 0, bytes.Length);
            if (data.Length > 0) stream.Write(data, 0, data.Length);
            stream.Flush();
        }

        const string Cors =
            "Access-Control-Allow-Origin: *\r\n" +
            "Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n" +
            "Access-Control-Allow-Headers: *\r\n";

        static string Reason(int status) => status switch
        {
            200 => "OK",
            201 => "Created",
            204 => "No Content",
            400 => "Bad Request",
            403 => "Forbidden",
            404 => "Not Found",
            409 => "Conflict",
            413 => "Payload Too Large",
            500 => "Internal Server Error",
            502 => "Bad Gateway",
            _ => "OK",
        };

        public void Dispose() => Stop();
    }
}
