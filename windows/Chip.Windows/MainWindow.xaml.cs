using System;
using System.Collections.Generic;
using System.Linq;
using System.Net.Http;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Threading;
using System.Diagnostics;
using System.Text.Json;
using Microsoft.Web.WebView2.Core;

namespace ChipDesktop;

/// <summary>
/// The app is the dashboard: <c>laptop/bridge.py</c> serves the same page Chrome opened, and this window loads it at
/// its own origin so every dashboard route (settings, connections, skins) works exactly as it does in a browser.
/// The one piece of chrome is the pairing button: the phone link as a QR code, the address it carries, and a test
/// that proves the link answers before anyone walks off with a code the phone cannot reach.
/// </summary>
public partial class MainWindow : Window
{
    const string Dashboard = "http://127.0.0.1:8765/";

    static readonly Brush Good = new SolidColorBrush(Color.FromRgb(0x5D, 0xFF, 0x9E));
    static readonly Brush Warn = new SolidColorBrush(Color.FromRgb(0xFF, 0xB3, 0x47));
    static readonly Brush Bad = new SolidColorBrush(Color.FromRgb(0xFF, 0x6B, 0x7A));
    static readonly Brush Calm = new SolidColorBrush(Color.FromRgb(0x8E, 0x8E, 0x8E));

    static readonly HttpClient Http = new() { Timeout = TimeSpan.FromSeconds(6) };
    static readonly HttpClient UpdateHttp = new() { Timeout = TimeSpan.FromSeconds(10) };

    readonly AppSettings settings;
    readonly BridgeHost bridge;
    readonly LanProxy proxy;
    readonly DispatcherTimer timer;
    IReadOnlyList<LanAddress> addresses = Array.Empty<LanAddress>();
    bool loaded;
    bool bridgeWanted;

    public MainWindow()
    {
        InitializeComponent();

        settings = AppSettings.Load();
        bridge = new BridgeHost(ChipPaths.Find(settings.ChipFolder));
        proxy = new LanProxy(settings.BindAddress, settings.Port, settings.Token);

        timer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(500) };
        timer.Tick += (_, _) => Tick();

        Loaded += OnLoaded;
        Closed += OnClosed;
    }

    async void OnLoaded(object sender, RoutedEventArgs e)
    {
        ShowPairCode();

        if (!proxy.Start()) PairHint.Text = $"Port {settings.Port} is busy — the phone link is off.";
        bridgeWanted = settings.StartBridge;
        if (bridgeWanted) _ = Task.Run(() => bridge.Start());

        try
        {
            await Dash.EnsureCoreWebView2Async(null);
            Dash.CoreWebView2.Settings.AreDevToolsEnabled = false;
            Dash.CoreWebView2.Settings.IsStatusBarEnabled = false;
        }
        catch (Exception error)
        {
            MessageBox.Show(this,
                "Chip shows its dashboard in the Microsoft Edge WebView2 runtime, which is missing here.\n\n" +
                error.Message + "\n\nInstall the WebView2 Runtime from Microsoft, then open Chip again.",
                "Chip", MessageBoxButton.OK, MessageBoxImage.Warning);
            Close();
            return;
        }

        if (!bridge.Available)
        {
            ShowMessage("Chip can't find its dashboard",
                "<code>laptop/bridge.py</code> is not in the Chip folder this app found:<br><br>" +
                Escape(bridge.Folder) +
                "<br><br>Put Chip.exe inside the Chip folder (the one with <code>laptop/</code>), or run " +
                "<code>Install Chip.cmd</code> once from that folder.");
            return;
        }

        timer.Start();
    }

    int waited;

    void ShowMessage(string title, string body)
    {
        Dash.NavigateToString(
            "<!doctype html><html><head><meta charset=\"utf-8\"><style>" +
            "html,body{height:100%;margin:0;background:#000;color:#f3f3f3;" +
            "font:15px/1.55 system-ui,Segoe UI,sans-serif;display:grid;place-items:center}" +
            "main{max-width:560px;padding:32px}h1{font-size:22px;margin:0 0 14px}" +
            "p{color:#c9c9c9;margin:0 0 10px}code{font-family:Consolas,monospace;color:#2ee6f2}" +
            "</style></head><body><main><h1>" + Escape(title) + "</h1><p>" + body + "</p></main></body></html>");
    }

    static string Escape(string text) =>
        text.Replace("&", "&amp;").Replace("<", "&lt;").Replace(">", "&gt;");

    void OnClosed(object? sender, EventArgs e)
    {
        timer.Stop();
        proxy.Dispose();
        bridge.Dispose();
    }

    /// <summary>Wait for the bridge to answer, then load the dashboard; if it drops, bring it back once.</summary>
    void Tick()
    {
        bool up = BridgeHost.PortOpen(BridgeHost.Port);

        if (!loaded && up)
        {
            loaded = true;
            Dash.Source = new Uri(Dashboard);
            return;
        }

        if (loaded && !up && bridgeWanted)
        {
            // the bridge restarts itself; the page reloads once it answers again
            loaded = false;
            waited = 0;
            return;
        }

        if (loaded) return;

        if (++waited == 50 && !bridge.Running)
        {
            timer.Stop();
            ShowMessage("Chip can't start its dashboard",
                "The laptop bridge did not start. Run <code>Install Chip.cmd</code> once in the Chip folder " +
                "(it installs Python and psutil), then open Chip again.<br><br>The Pair phone button still works.");
        }
    }

    /// <summary>
    /// The address the QR carries. More than one network means the old "pick the default route" guess could hand the
    /// phone a VPN or Hyper-V address it can never reach, so every real LAN address is offered and the last choice is
    /// remembered.
    /// </summary>
    void ShowPairCode()
    {
        LanInfo.Refresh();   // the address may have changed since the window opened
        addresses = LanInfo.All();
        bool lan = settings.AllowLan;
        List<LanAddress> choices = lan ? addresses.ToList() : new List<LanAddress>();

        if (AddressPicker.Items.Count != choices.Count || choices.Count > 0 &&
            AddressPicker.Items.Cast<object>().Select(i => i.ToString()).SequenceEqual(choices.Select(c => c.ToString())) == false)
        {
            AddressPicker.Items.Clear();
            foreach (LanAddress choice in choices) AddressPicker.Items.Add(choice);
            if (choices.Count > 0)
            {
                int keep = choices.FindIndex(c => c.Address == settings.Address);
                AddressPicker.SelectedIndex = keep >= 0 ? keep : 0;
            }
        }

        AddressRow.Visibility = choices.Count > 1 ? Visibility.Visible : Visibility.Collapsed;

        string host = choices.Count > 0
            ? (AddressPicker.SelectedItem is LanAddress picked ? picked.Address : choices[0].Address)
            : "127.0.0.1";
        proxy.UrlHost = host;

        string url = proxy.Url;
        PairUrl.Text = url;
        PairQr.Source = QrCode.For(url);

        if (!lan)
        {
            PairHint.Foreground = Warn;
            PairHint.Text = "The Wi-Fi link is off, so this address only works on this PC. Turn the link on to let the phone in.";
        }
        else if (addresses.Count == 0)
        {
            PairHint.Foreground = Warn;
            PairHint.Text = "This PC has no Wi-Fi or Ethernet address. Join the same Wi-Fi as the phone, then reopen this sheet.";
        }
        else
        {
            PairHint.Foreground = Calm;
            PairHint.Text = addresses.Count > 1
                ? "Pick the address on the same Wi-Fi as the phone. Wrong one? The phone will say the PC did not answer."
                : "Scan this in Chip on the phone.";
        }

        TestResult.Visibility = Visibility.Collapsed;
    }

    void OnAddressChanged(object sender, SelectionChangedEventArgs e)
    {
        if (AddressPicker.SelectedItem is not LanAddress picked) return;
        settings.Address = picked.Address;
        settings.Save();
        ShowPairCode();
    }

    void OnPair(object sender, RoutedEventArgs e)
    {
        ShowPairCode();
        Dash.Visibility = Visibility.Collapsed;   // WebView2 is a native child window: move it out of the way
        PairSheet.Visibility = Visibility.Visible;
    }

    void OnClosePair(object sender, RoutedEventArgs e)
    {
        PairSheet.Visibility = Visibility.Collapsed;
        Dash.Visibility = Visibility.Visible;
    }

    /// <summary>
    /// Ask GitHub for the newest release, only when the user taps Check for updates. The tag carries the version
    /// (v1.3.8), so no second version list can drift from the exe. A newer release opens its page in the browser.
    /// </summary>
    async void OnCheckUpdate(object sender, RoutedEventArgs e)
    {
        string current = AppSettings.Version;
        CheckUpdateButton.IsEnabled = false;
        CheckUpdateButton.Content = "Checking…";
        try
        {
            using var request = new HttpRequestMessage(HttpMethod.Get,
                "https://api.github.com/repos/Pixel-Yuvi/chip/releases/latest");
            request.Headers.TryAddWithoutValidation("Accept", "application/vnd.github+json");
            request.Headers.TryAddWithoutValidation("User-Agent", "Chip-Windows");
            using HttpResponseMessage answer = await UpdateHttp.SendAsync(request);
            if (!answer.IsSuccessStatusCode)
            {
                MessageBox.Show(this, "GitHub did not answer when Chip asked for the newest release.\n\nCheck the network and try again.", "Chip", MessageBoxButton.OK, MessageBoxImage.Warning);
                return;
            }
            string body = await answer.Content.ReadAsStringAsync();
            using JsonDocument release = JsonDocument.Parse(body);
            string tag = release.RootElement.GetProperty("tag_name").GetString() ?? "";
            string url = release.RootElement.GetProperty("html_url").GetString() ?? "";
            if (IsNewer(current, tag))
            {
                MessageBoxResult open = MessageBox.Show(this,
                    $"Chip {tag.TrimStart('v', 'V')} is out. This app has {current}.\n\nOpen the release page to get the new files?",
                    "Chip", MessageBoxButton.YesNo, MessageBoxImage.Information);
                if (open == MessageBoxResult.Yes && url.Length > 0)
                    Process.Start(new ProcessStartInfo(url) { UseShellExecute = true });
            }
            else
            {
                MessageBox.Show(this, $"You have the latest Chip ({current}).", "Chip", MessageBoxButton.OK, MessageBoxImage.Information);
            }
        }
        catch (Exception)
        {
            MessageBox.Show(this, "GitHub did not answer when Chip asked for the newest release.\n\nCheck the network and try again.", "Chip", MessageBoxButton.OK, MessageBoxImage.Warning);
        }
        finally
        {
            CheckUpdateButton.Content = "Check for updates";
            CheckUpdateButton.IsEnabled = true;
        }
    }

    /// <summary>True when the release tag is a higher dotted version than the one running. Old tags (v3) never count.</summary>
    static bool IsNewer(string current, string tag)
    {
        int[]? latest = Dotted(tag);
        int[]? mine = Dotted(current);
        if (latest is null || mine is null) return false;
        for (int i = 0; i < Math.Max(latest.Length, mine.Length); i++)
        {
            int a = i < latest.Length ? latest[i] : 0;
            int b = i < mine.Length ? mine[i] : 0;
            if (a != b) return a > b;
        }
        return false;
    }

    static int[]? Dotted(string? version)
    {
        if (string.IsNullOrWhiteSpace(version)) return null;
        string value = version.Trim().TrimStart('v', 'V');
        string[] parts = value.Split('.');
        if (parts.Length < 2) return null;
        int[] numbers = new int[parts.Length];
        for (int i = 0; i < parts.Length; i++)
        {
            if (!int.TryParse(parts[i], out numbers[i])) return null;
        }
        return numbers;
    }

    void OnCopy(object sender, RoutedEventArgs e)
    {
        try
        {
            Clipboard.SetText(proxy.Url);
            PairHint.Foreground = Calm;
            PairHint.Text = "Address copied. Paste it into Chip → Settings → Laptop address if you can't scan.";
        }
        catch (Exception)
        {
            PairHint.Text = proxy.Url;
        }
    }

    /// <summary>
    /// Ask the link for /stats from this PC, through the same address the phone was given. It separates the three
    /// things that look identical on the phone — the code is right, the port is blocked, or nothing is listening.
    /// </summary>
    async void OnTestLink(object sender, RoutedEventArgs e)
    {
        string url = proxy.Url;
        TestResult.Visibility = Visibility.Visible;
        TestResult.Foreground = Calm;
        TestResult.Text = "Asking " + url + "/stats …";

        try
        {
            using HttpResponseMessage answer = await Http.GetAsync(url + "/stats");
            if (answer.IsSuccessStatusCode)
            {
                TestResult.Foreground = Good;
                TestResult.Text = "The link answers. That QR works — scan it and the phone should connect.";
            }
            else if ((int)answer.StatusCode == 403)
            {
                TestResult.Foreground = Bad;
                TestResult.Text = "The link is up but rejected the code. Scan the QR shown here, not an old screenshot.";
            }
            else
            {
                TestResult.Foreground = Warn;
                TestResult.Text = $"The link answered {(int)answer.StatusCode}. The bridge behind it may not be up: open the dashboard first.";
            }
        }
        catch (TaskCanceledException)
        {
            TestResult.Foreground = Bad;
            TestResult.Text = $"No answer in 6 s. Windows Firewall is probably blocking port {settings.Port} on " +
                              "private networks: allow Chip when Windows asks, or add an inbound rule for that port.";
        }
        catch (Exception error)
        {
            TestResult.Foreground = Bad;
            TestResult.Text = $"Nothing answered on {proxy.Url}. Is another program using port {settings.Port}? " +
                              $"({error.GetType().Name})";
        }
    }
}
