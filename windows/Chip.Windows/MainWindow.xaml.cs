using System;
using System.Threading.Tasks;
using System.Windows;
using System.Windows.Threading;
using Microsoft.Web.WebView2.Core;

namespace ChipDesktop;

/// <summary>
/// The app is the dashboard: <c>laptop/bridge.py</c> serves the same page Chrome opened, and this window loads it at
/// its own origin so every dashboard route (settings, connections, skins) works exactly as it does in a browser.
/// The one piece of chrome is the pairing button, which shows the phone link as a QR code to scan.
/// </summary>
public partial class MainWindow : Window
{
    const string Dashboard = "http://127.0.0.1:8765/";

    readonly AppSettings settings;
    readonly BridgeHost bridge;
    readonly LanProxy proxy;
    readonly DispatcherTimer timer;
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

    void ShowPairCode()
    {
        string url = proxy.Url;
        PairUrl.Text = url;
        PairQr.Source = QrCode.For(url);
        PairHint.Text = settings.AllowLan
            ? "Scan this in Chip on the phone."
            : "This link only listens on this PC — turn on the Wi-Fi link to let the phone in.";
    }

    void OnPair(object sender, RoutedEventArgs e)
    {
        if (PairQr.Source is null) ShowPairCode();
        Dash.Visibility = Visibility.Collapsed;   // WebView2 is a native child window: move it out of the way
        PairSheet.Visibility = Visibility.Visible;
    }

    void OnClosePair(object sender, RoutedEventArgs e)
    {
        PairSheet.Visibility = Visibility.Collapsed;
        Dash.Visibility = Visibility.Visible;
    }

    void OnCopy(object sender, RoutedEventArgs e)
    {
        try
        {
            Clipboard.SetText(proxy.Url);
            PairHint.Text = "Address copied. Paste it into Chip → Settings → Laptop address if you can't scan.";
        }
        catch (Exception)
        {
            PairHint.Text = proxy.Url;
        }
    }
}
