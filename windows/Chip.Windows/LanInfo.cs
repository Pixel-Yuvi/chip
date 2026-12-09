using System;
using System.Collections.Generic;
using System.Linq;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;

namespace ChipDesktop
{
    /// <summary>One address on this PC that another device on the same Wi-Fi could use.</summary>
    internal sealed class LanAddress
    {
        public LanAddress(string name, string address, int rank)
        {
            Name = name;
            Address = address;
            Rank = rank;
        }

        public string Name { get; }
        public string Address { get; }
        public int Rank { get; }

        public override string ToString() => $"{Address}  ·  {Name}";
    }

    internal static class LanInfo
    {
        static string? cached;

        /// <summary>
        /// Every IPv4 address a phone could actually reach, best first: Wi-Fi before Ethernet, real adapters
        /// before the virtual ones (Hyper-V, VMware, Tailscale, VPN) that a phone on the home Wi-Fi cannot see.
        /// </summary>
        public static IReadOnlyList<LanAddress> All()
        {
            var found = new List<LanAddress>();
            try
            {
                foreach (NetworkInterface nic in NetworkInterface.GetAllNetworkInterfaces())
                {
                    if (nic.OperationalStatus != OperationalStatus.Up) continue;
                    if (nic.NetworkInterfaceType == NetworkInterfaceType.Loopback) continue;
                    int rank = Rank(nic);
                    foreach (UnicastIPAddressInformation info in nic.GetIPProperties().UnicastAddresses)
                    {
                        IPAddress ip = info.Address;
                        if (ip.AddressFamily != AddressFamily.InterNetwork) continue;
                        string text = ip.ToString();
                        if (text.StartsWith("127.", StringComparison.Ordinal)) continue;
                        if (text.StartsWith("169.254.", StringComparison.Ordinal)) continue;   // no DHCP lease
                        found.Add(new LanAddress(nic.Name, text, rank));
                    }
                }
            }
            catch (Exception)
            {
                // a PC with no readable adapters still gets the loopback fallback below
            }
            return found.OrderBy(a => a.Rank).ThenBy(a => a.Address, StringComparer.Ordinal).ToList();
        }

        /// <summary>
        /// Forget the cached pick. The address changes when the PC joins another Wi-Fi or its lease renews, and a
        /// QR code that carries the old one is the most common reason a phone can't reach this PC again.
        /// </summary>
        public static void Refresh() => cached = null;

        /// <summary>This PC's address on the home network, or 127.0.0.1 when there is none.</summary>
        public static string Address
        {
            get
            {
                if (cached is not null) return cached;
                IReadOnlyList<LanAddress> all = All();
                cached = all.Count > 0 ? all[0].Address : RouteAddress();
                return cached;
            }
        }

        /// <summary>Whatever the default route uses: the old behaviour, kept as the last resort.</summary>
        static string RouteAddress()
        {
            try
            {
                using var probe = new Socket(AddressFamily.InterNetwork, SocketType.Dgram, ProtocolType.Udp);
                probe.Connect("8.8.8.8", 80);   // no packet is sent; it only picks the route
                return ((IPEndPoint)probe.LocalEndPoint!).Address.ToString();
            }
            catch (Exception)
            {
                return "127.0.0.1";
            }
        }

        static int Rank(NetworkInterface nic)
        {
            string name = (nic.Name + " " + nic.Description).ToLowerInvariant();
            string[] virtualWords =
            {
                "vethernet", "virtual", "hyper-v", "vmware", "virtualbox", "tailscale", "zerotier",
                "wireguard", "openvpn", "vpn", "bluetooth", "loopback", "docker", "wsl", "hamachi",
            };
            if (virtualWords.Any(name.Contains)) return 3;
            if (name.Contains("wi-fi") || name.Contains("wifi") || name.Contains("wlan") || name.Contains("wireless")) return 0;
            if (name.Contains("ethernet")) return 1;
            return 2;
        }
    }
}
