using System;
using System.IO;
using System.Threading;
using System.Windows;

namespace ChipDesktop
{
    /// <summary>Window mode is the normal app; <c>--headless</c> runs the bridge and the phone link with no UI.</summary>
    public partial class App : Application
    {
        protected override void OnStartup(StartupEventArgs e)
        {
            base.OnStartup(e);

            HeadlessOptions? options = HeadlessOptions.Parse(e.Args);
            if (options is null)
            {
                var window = new MainWindow();
                MainWindow = window;
                window.Show();
                return;
            }

            ShutdownMode = ShutdownMode.OnExplicitShutdown;
            RunHeadless(options);
        }

        void RunHeadless(HeadlessOptions options)
        {
            AppSettings settings = AppSettings.Load();
            if (options.Port is int port) settings.Port = port;
            if (options.Token is string token) settings.Token = token;
            if (options.Local) settings.AllowLan = false;
            settings.Normalize();

            StreamWriter? file = null;
            if (options.LogPath is string path)
            {
                try { file = new StreamWriter(path, false) { AutoFlush = true }; }
                catch (Exception) { file = null; }
            }

            void Say(string line)
            {
                Console.WriteLine(line);
                file?.WriteLine(line);
            }

            var bridge = new BridgeHost(ChipPaths.Find(settings.ChipFolder));
            bridge.Log += line => Say("bridge: " + line);
            var proxy = new LanProxy(settings.BindAddress, settings.Port, settings.Token);
            proxy.Log += line => Say("link: " + line);

            Say($"chip {AppSettings.Version} headless — {bridge.Folder}");
            Say($"settings: port {settings.Port}, lan {settings.AllowLan}, bridge {settings.StartBridge}, folder '{settings.ChipFolder}'");
            if (!options.NoBridge) bridge.Start();
            Say(proxy.Start() ? "url: " + proxy.Url : "link: not listening");

            var began = DateTime.UtcNow;
            bool up = false;
            while ((DateTime.UtcNow - began).TotalSeconds < 25)
            {
                if (BridgeHost.PortOpen(BridgeHost.Port)) { up = true; break; }
                Thread.Sleep(400);
            }
            Say(up ? "bridge: ready" : "bridge: did not come up");

            Console.CancelKeyPress += (_, cancel) =>
            {
                cancel.Cancel = true;
                proxy.Dispose();
                bridge.Dispose();
                Environment.Exit(0);
            };
            Thread.Sleep(Timeout.Infinite);
        }
    }

    internal sealed record HeadlessOptions(int? Port, string? Token, bool NoBridge, bool Local, string? LogPath)
    {
        public static HeadlessOptions? Parse(string[] args)
        {
            bool headless = false, noBridge = false, local = false;
            int? port = null;
            string? token = null, log = null;
            for (int i = 0; i < args.Length; i++)
            {
                switch (args[i])
                {
                    case "--headless":
                        headless = true;
                        break;
                    case "--no-bridge":
                        noBridge = true;
                        break;
                    case "--local":
                        local = true;
                        break;
                    case "--port":
                        if (i + 1 < args.Length && int.TryParse(args[++i], out int given)) port = given;
                        break;
                    case "--token":
                        if (i + 1 < args.Length) token = args[++i];
                        break;
                    case "--log":
                        if (i + 1 < args.Length) log = args[++i];
                        break;
                }
            }
            return headless ? new HeadlessOptions(port, token, noBridge, local, log) : null;
        }
    }
}
