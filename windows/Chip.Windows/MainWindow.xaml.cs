using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Threading;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Media;
using System.Windows.Threading;

namespace ChipDesktop
{
    public partial class MainWindow : Window
    {
        static readonly Brush Good = new SolidColorBrush(Color.FromRgb(0x4A, 0xDE, 0x80));
        static readonly Brush Warn = new SolidColorBrush(Color.FromRgb(0xF5, 0xB5, 0x42));
        static readonly Brush Bad = new SolidColorBrush(Color.FromRgb(0xF8, 0x71, 0x71));
        static readonly Brush Quiet = new SolidColorBrush(Color.FromRgb(0x7F, 0x9A, 0xA3));

        readonly AppSettings settings;
        readonly BridgeHost bridge;
        readonly LanProxy proxy;
        readonly DispatcherTimer timer;
        readonly List<string> lines = new();

        bool logDirty;
        bool checking;
        bool bridgeAnswers;

        public MainWindow()
        {
            InitializeComponent();

            settings = AppSettings.Load();
            bridge = new BridgeHost(ChipPaths.Find(settings.ChipFolder));
            proxy = new LanProxy(settings.BindAddress, settings.Port, settings.Token);

            bridge.Log += line => AddLog("bridge: " + line);
            proxy.Log += line => AddLog("link: " + line);

            PortBox.Text = settings.Port.ToString();
            LanBox.IsChecked = settings.AllowLan;
            UrlBox.Text = settings.Url;

            timer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(1) };
            timer.Tick += (_, _) => Refresh();

            Loaded += OnLoaded;
            Closed += OnClosed;
        }

        void OnLoaded(object sender, RoutedEventArgs e)
        {
            AddLog($"Chip for Windows {AppSettings.Version} — {bridge.Folder}");
            StartLink();
            Task.Run(() =>
            {
                if (settings.StartBridge) bridge.Start();
            });
            Refresh();
            timer.Start();
        }

        void OnClosed(object? sender, EventArgs e)
        {
            timer.Stop();
            proxy.Dispose();
            bridge.Dispose();
        }

        void StartLink()
        {
            UrlBox.Text = settings.Url;
            QrImage.Source = QrCode.For(settings.Url);
            LinkNote.Text = settings.AllowLan
                ? "Works on this PC's Wi-Fi. Windows will ask once whether Chip may use the network — allow private networks."
                : "Only this PC can reach it. Turn on \"Allow this Wi-Fi\" to let the phone in.";
            if (!proxy.Start()) LinkNote.Text = $"Port {settings.Port} is busy — pick another one and press Apply.";
        }

        void Refresh()
        {
            if (logDirty)
            {
                LogBox.Text = string.Join(Environment.NewLine, lines);
                LogBox.ScrollToEnd();
                logDirty = false;
            }

            ShowBridge();
            ShowPhone();

            BridgeButton.Content = bridge.Running ? "Stop bridge" : "Start bridge";
            if (!checking && bridge.Running)
            {
                checking = true;
                _ = ProbeBridge();
            }
        }

        async Task ProbeBridge()
        {
            bool answers = false;
            try
            {
                using var client = new TcpClient();
                using var cts = new CancellationTokenSource(500);
                await client.ConnectAsync(IPAddress.Loopback, BridgeHost.Port, cts.Token);
                answers = true;
            }
            catch (Exception)
            {
            }
            bridgeAnswers = answers;
            checking = false;
        }

        void ShowBridge()
        {
            FolderButton.Visibility = bridge.Available ? Visibility.Collapsed : Visibility.Visible;
            if (!bridge.Available)
            {
                BridgeState.Text = "Not found";
                BridgeState.Foreground = Bad;
                BridgeDetail.Text = "point me at the Chip folder (the one with laptop/bridge.py)";
                return;
            }
            if (bridgeAnswers)
            {
                BridgeState.Text = "Online";
                BridgeState.Foreground = Good;
                BridgeDetail.Text = bridge.Pid is int pid
                    ? $"127.0.0.1:{BridgeHost.Port} · pid {pid}"
                    : $"127.0.0.1:{BridgeHost.Port} · already running";
                return;
            }
            if (bridge.Running)
            {
                BridgeState.Text = "Starting…";
                BridgeState.Foreground = Warn;
                BridgeDetail.Text = $"waiting for 127.0.0.1:{BridgeHost.Port}";
                return;
            }
            BridgeState.Text = "Offline";
            BridgeState.Foreground = Bad;
            BridgeDetail.Text = "press Start bridge";
        }

        void ShowPhone()
        {
            if (!proxy.Running)
            {
                PhoneState.Text = "Off";
                PhoneState.Foreground = Quiet;
                PhoneDetail.Text = "the link isn't listening";
                return;
            }
            if (proxy.LastPhoneRequest is DateTime at)
            {
                double age = (DateTime.UtcNow - at).TotalSeconds;
                if (age < 45)
                {
                    PhoneState.Text = "Connected";
                    PhoneState.Foreground = Good;
                    PhoneDetail.Text = $"last request {age:0} s ago";
                    return;
                }
                PhoneState.Text = "Idle";
                PhoneState.Foreground = Warn;
                PhoneDetail.Text = age < 3600 ? $"nothing for {age / 60:0} min" : "nothing for over an hour";
                return;
            }
            PhoneState.Text = "Waiting";
            PhoneState.Foreground = Quiet;
            PhoneDetail.Text = "paste the address below on the phone";
        }

        void OnCopy(object sender, RoutedEventArgs e)
        {
            try
            {
                Clipboard.SetText(UrlBox.Text);
                AddLog("copied the address — paste it into Chip on the phone");
            }
            catch (Exception)
            {
                AddLog("couldn't use the clipboard; select the address and copy it by hand");
            }
        }

        void OnNewCode(object sender, RoutedEventArgs e)
        {
            settings.Token = AppSettings.NewToken();
            settings.Save();
            proxy.Apply(settings.Port, settings.BindAddress, settings.Token);
            UrlBox.Text = settings.Url;
            QrImage.Source = QrCode.For(settings.Url);
            AddLog("new code — scan or paste the new address on the phone");
            Refresh();
        }

        void OnApply(object sender, RoutedEventArgs e)
        {
            if (!int.TryParse(PortBox.Text.Trim(), out int port) || port < 1024 || port > 65535)
            {
                AddLog("that port won't work: use 1024–65535");
                PortBox.Text = settings.Port.ToString();
                return;
            }
            settings.Port = port;
            settings.AllowLan = LanBox.IsChecked == true;
            settings.Normalize();
            settings.Save();
            proxy.Apply(settings.Port, settings.BindAddress, settings.Token);
            StartLink();
            AddLog($"link: {settings.BindAddress}:{settings.Port}, code {settings.Token}");
            Refresh();
        }

        void OnBridgeToggle(object sender, RoutedEventArgs e)
        {
            if (bridge.Running)
            {
                AddLog("stopping the bridge");
                bridge.Stop();
            }
            else
            {
                Task.Run(() => bridge.Start());
            }
            Refresh();
        }

        void OnRestart(object sender, RoutedEventArgs e)
        {
            AddLog("restarting the bridge");
            Task.Run(() => bridge.Restart());
            Refresh();
        }

        void OnDashboard(object sender, RoutedEventArgs e)
        {
            try
            {
                Process.Start(new ProcessStartInfo($"http://127.0.0.1:{BridgeHost.Port}/") { UseShellExecute = true });
            }
            catch (Exception error)
            {
                AddLog("couldn't open the dashboard: " + error.Message);
            }
        }

        void OnChooseFolder(object sender, RoutedEventArgs e)
        {
            var dialog = new Microsoft.Win32.OpenFolderDialog { Title = "Where is the Chip folder?" };
            if (dialog.ShowDialog(this) != true) return;
            string folder = dialog.FolderName;
            if (!ChipPaths.IsChip(folder))
            {
                AddLog("that folder has no laptop/bridge.py — pick the Chip folder itself");
                return;
            }
            settings.ChipFolder = folder;
            settings.Save();
            bridge.UseFolder(folder);
            AddLog("Chip folder: " + folder);
            Task.Run(() => bridge.Start());
            Refresh();
        }

        void AddLog(string line)
        {
            if (!Dispatcher.CheckAccess())
            {
                Dispatcher.BeginInvoke(new Action(() => AddLog(line)));
                return;
            }
            lines.Add($"{DateTime.Now:HH:mm:ss}  {line}");
            if (lines.Count > 600) lines.RemoveRange(0, lines.Count - 600);
            logDirty = true;
        }
    }
}
