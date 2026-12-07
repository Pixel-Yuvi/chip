using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Net;
using System.Net.Sockets;
using System.Threading.Tasks;

namespace ChipDesktop
{
    /// <summary>
    /// The laptop half of Chip: <c>laptop/bridge.py</c>, started with a Python that has psutil. Everything the phone
    /// uses (stats, music, typing along, AI alerts, the dashboard, skins) is that same upstream bridge — this class only
    /// starts it, keeps it running and reports what it says.
    /// </summary>
    public sealed class BridgeHost : IDisposable
    {
        public const int Port = 8765;

        readonly object gate = new();
        Process? process;
        string? python;
        int rapidFailures;
        bool launchedOnce;
        volatile bool wanted;

        public BridgeHost(string folder)
        {
            Folder = string.IsNullOrEmpty(folder) ? Environment.CurrentDirectory : folder;
        }

        public string Folder { get; private set; }
        public string Script => Path.Combine(Folder, "laptop", "bridge.py");
        public bool Available => File.Exists(Script);

        public event Action<string>? Log;

        public bool Running
        {
            get
            {
                lock (gate)
                {
                    return process is { } p && !HasExited(p);
                }
            }
        }

        public int? Pid
        {
            get
            {
                lock (gate)
                {
                    try { return process is { } p && !p.HasExited ? p.Id : null; }
                    catch (Exception) { return null; }
                }
            }
        }

        static bool HasExited(Process p)
        {
            try { return p.HasExited; }
            catch (Exception) { return true; }
        }

        public void Start()
        {
            lock (gate)
            {
                if (!Available)
                {
                    Log?.Invoke("can't find laptop/bridge.py in " + Folder);
                    return;
                }
                if (process is { } running && !HasExited(running)) return;

                wanted = true;
                rapidFailures = 0;

                if (!launchedOnce && PortOpen(Port))
                {
                    wanted = false;
                    Log?.Invoke($"a bridge is already running on 127.0.0.1:{Port} (the Chip installer's) — using that one");
                    return;
                }
                Launch();
            }
        }

        /// <summary>Point at a different Chip folder (the window's folder picker); start it afterwards.</summary>
        public void UseFolder(string folder)
        {
            Stop();
            lock (gate)
            {
                Folder = folder;
                python = null;
                launchedOnce = false;
            }
        }

        /// <summary>Stop and start again (after a crash, or when the user asks).</summary>
        public void Restart()
        {
            Process? old;
            lock (gate) old = process;
            wanted = false;
            try { old?.Kill(entireProcessTree: true); }
            catch (Exception) { }
            try { old?.WaitForExit(4000); }
            catch (Exception) { }
            Start();
        }

        public void Stop()
        {
            Process? p;
            lock (gate)
            {
                wanted = false;
                p = process;
            }
            if (p is null) return;
            try { p.Kill(entireProcessTree: true); }
            catch (Exception) { }
        }

        void Launch()
        {
            python ??= ResolvePython();
            if (python is null)
            {
                wanted = false;
                Log?.Invoke("no Python 3 found. Install it (winget install Python.Python.3.12), or run Install Chip.cmd once, then press Start bridge.");
                return;
            }

            var info = new ProcessStartInfo(python)
            {
                WorkingDirectory = Folder,
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
            };
            info.ArgumentList.Add(Script);
            info.Environment["PYTHONUNBUFFERED"] = "1";

            Process p;
            try
            {
                p = new Process { StartInfo = info, EnableRaisingEvents = true };
            }
            catch (Exception error)
            {
                wanted = false;
                Log?.Invoke("couldn't run " + python + ": " + error.Message);
                return;
            }

            p.OutputDataReceived += (_, line) => { if (!string.IsNullOrWhiteSpace(line.Data)) Log?.Invoke(line.Data); };
            p.ErrorDataReceived += (_, line) => { if (!string.IsNullOrWhiteSpace(line.Data)) Log?.Invoke(line.Data); };

            DateTime started = DateTime.UtcNow;
            try
            {
                p.Start();
            }
            catch (Exception error)
            {
                wanted = false;
                Log?.Invoke("couldn't start the bridge: " + error.Message);
                return;
            }
            p.BeginOutputReadLine();
            p.BeginErrorReadLine();

            process = p;
            launchedOnce = true;
            p.Exited += (_, _) => OnExited(p, started);
            Log?.Invoke($"bridge started with {Path.GetFileName(python)} (pid {p.Id})");
        }

        void OnExited(Process p, DateTime started)
        {
            int code = -1;
            try { code = p.ExitCode; }
            catch (Exception) { }

            lock (gate)
            {
                if (process == p) process = null;
                Log?.Invoke("bridge stopped (exit " + code + ")");
                if (!wanted) return;
                rapidFailures = (DateTime.UtcNow - started).TotalSeconds < 10 ? rapidFailures + 1 : 0;
                if (rapidFailures >= 3)
                {
                    wanted = false;
                    Log?.Invoke("it keeps stopping right away — fix what's above, then press Start bridge");
                    return;
                }
            }
            _ = Task.Delay(3000).ContinueWith(_ =>
            {
                lock (gate)
                {
                    if (wanted && process is null) Launch();
                }
            }, TaskScheduler.Default);
        }

        /// <summary>Is anything answering on this port? Used to spot a bridge that is already up.</summary>
        public static bool PortOpen(int port)
        {
            try
            {
                using var client = new TcpClient();
                Task connect = client.ConnectAsync(IPAddress.Loopback, port);
                return connect.Wait(400) && client.Connected;
            }
            catch (Exception)
            {
                return false;
            }
        }

        string? ResolvePython()
        {
            string userProfile = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
            string venv = Path.Combine(userProfile, ".local", "share", "deskbuddy", "venv", "Scripts", "python.exe");

            var candidates = new List<string>();
            if (File.Exists(venv)) candidates.Add(venv);
            foreach (string exe in new[] { "py", "python", "python3" })
            {
                string? found = Which(exe);
                if (found is not null && !candidates.Contains(found, StringComparer.OrdinalIgnoreCase)) candidates.Add(found);
            }

            foreach (string path in candidates)
            {
                if (HasModule(path, "psutil"))
                {
                    Log?.Invoke("python: " + path);
                    return path;
                }
            }

            if (candidates.Count > 0)
            {
                Log?.Invoke("psutil is missing for " + candidates[0] + " — the bridge needs it for the laptop's stats.");
                Log?.Invoke("run Install Chip.cmd once, or: \"" + candidates[0] + "\" -m pip install -r \"" +
                            Path.Combine(Folder, "laptop", "requirements.txt") + "\"");
                return candidates[0];
            }
            return null;
        }

        static string? Which(string exe)
        {
            return Run(exe, exe == "py" ? "-3" : null, "-c", "import sys;print(sys.executable)");
        }

        static bool HasModule(string python, string module) => Run(python, null, "-c", "import " + module) is not null;

        static string? Run(string exe, string? first, params string[] rest)
        {
            try
            {
                var info = new ProcessStartInfo(exe)
                {
                    UseShellExecute = false,
                    CreateNoWindow = true,
                    RedirectStandardOutput = true,
                    RedirectStandardError = true,
                };
                if (first is not null) info.ArgumentList.Add(first);
                foreach (string arg in rest) info.ArgumentList.Add(arg);

                using Process? p = Process.Start(info);
                if (p is null) return null;
                string text = p.StandardOutput.ReadToEnd();
                if (!p.WaitForExit(15000))
                {
                    try { p.Kill(true); }
                    catch (Exception) { }
                    return null;
                }
                if (p.ExitCode != 0) return null;
                string[] lines = text.Split('\n', StringSplitOptions.RemoveEmptyEntries);
                return lines.Length > 0 ? lines[^1].Trim() : string.Empty;
            }
            catch (Exception)
            {
                return null;
            }
        }

        public void Dispose()
        {
            Process? p;
            lock (gate)
            {
                wanted = false;
                p = process;
                process = null;
            }
            if (p is null) return;
            try
            {
                p.Kill(entireProcessTree: true);
                p.Dispose();
            }
            catch (Exception)
            {
            }
        }
    }
}
