using System;
using System.IO;
using System.Security.Cryptography;
using System.Text.Json;

namespace ChipDesktop
{
    /// <summary>What the window remembers between runs: the link's port, its pairing code, and whether other devices may use it.</summary>
    public sealed class AppSettings
    {
        public const string Version = "1.3.8";

        public int Port { get; set; } = 8766;
        public string Token { get; set; } = NewToken();
        public bool AllowLan { get; set; } = true;
        public bool StartBridge { get; set; } = true;

        /// <summary>The LAN address the last QR code carried ("" = pick the best one). Remembered so a PC with a
        /// VPN or Hyper-V adapter keeps handing the phone the same reachable address.</summary>
        public string Address { get; set; } = "";

        /// <summary>The Chip folder this exe uses, remembered when the exe is not inside it (e.g. on the Desktop).</summary>
        public string ChipFolder { get; set; } = "";

        public string BindAddress => AllowLan ? "0.0.0.0" : "127.0.0.1";

        public string Url => $"http://{(AllowLan ? LanInfo.Address : "127.0.0.1")}:{Port}/{Token}";

        public static string FilePath => Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), "Chip", "windows.json");

        static readonly JsonSerializerOptions Reading = new()
        {
            PropertyNameCaseInsensitive = true,
            AllowTrailingCommas = true,
            ReadCommentHandling = JsonCommentHandling.Skip,
        };

        public static AppSettings Load()
        {
            string path = FilePath;
            try
            {
                if (!File.Exists(path)) return new AppSettings();
                AppSettings? saved = JsonSerializer.Deserialize<AppSettings>(File.ReadAllText(path), Reading);
                if (saved is null) return new AppSettings();
                saved.Normalize();
                return saved;
            }
            catch (Exception)
            {
                return new AppSettings();
            }
        }

        public void Save()
        {
            try
            {
                string path = FilePath;
                Directory.CreateDirectory(Path.GetDirectoryName(path)!);
                File.WriteAllText(path, JsonSerializer.Serialize(this, new JsonSerializerOptions { WriteIndented = true }));
            }
            catch (Exception)
            {
                // not being able to remember the settings is not worth failing over
            }
        }

        public void Normalize()
        {
            if (Port < 1024 || Port > 65535) Port = 8766;
            Token = Sanitize(Token) ?? NewToken();
            ChipFolder = (ChipFolder ?? "").Trim();
            Address = (Address ?? "").Trim();
        }

        /// <summary>A fresh 8-hex-digit pairing code.</summary>
        public static string NewToken() => Convert.ToHexString(RandomNumberGenerator.GetBytes(4)).ToLowerInvariant();

        static string? Sanitize(string? token)
        {
            if (string.IsNullOrWhiteSpace(token)) return null;
            var text = new System.Text.StringBuilder();
            foreach (char ch in token.Trim().Trim('/').ToLowerInvariant())
            {
                if ((ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9')) text.Append(ch);
            }
            return text.Length >= 4 ? text.ToString(0, Math.Min(32, text.Length)) : null;
        }
    }
}
