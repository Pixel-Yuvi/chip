using System.Net;
using System.Net.Sockets;

namespace ChipDesktop
{
    internal static class LanInfo
    {
        static string? cached;

        /// <summary>This PC's address on the home network, or 127.0.0.1 when there is none.</summary>
        public static string Address
        {
            get
            {
                if (cached is not null) return cached;
                try
                {
                    using var probe = new Socket(AddressFamily.InterNetwork, SocketType.Dgram, ProtocolType.Udp);
                    probe.Connect("8.8.8.8", 80);   // no packet is sent; it only picks the route
                    cached = ((IPEndPoint)probe.LocalEndPoint!).Address.ToString();
                }
                catch (System.Exception)
                {
                    cached = "127.0.0.1";
                }
                return cached;
            }
        }
    }
}
