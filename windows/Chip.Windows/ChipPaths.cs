using System;
using System.IO;

namespace ChipDesktop
{
    internal static class ChipPaths
    {
        /// <summary>
        /// The Chip folder: the remembered one, else the nearest parent of this exe (or of the working directory)
        /// that holds <c>laptop/bridge.py</c>. Remembering it is what makes a copy of Chip.exe on the Desktop work.
        /// </summary>
        public static string Find(string? remembered)
        {
            if (!string.IsNullOrWhiteSpace(remembered))
            {
                try
                {
                    if (File.Exists(Path.Combine(remembered, "laptop", "bridge.py"))) return Path.GetFullPath(remembered);
                }
                catch (Exception)
                {
                }
            }

            foreach (string start in new[] { AppContext.BaseDirectory, Environment.CurrentDirectory })
            {
                var dir = new DirectoryInfo(start);
                for (int depth = 0; depth < 8 && dir is not null; depth++, dir = dir.Parent)
                {
                    if (File.Exists(Path.Combine(dir.FullName, "laptop", "bridge.py"))) return dir.FullName;
                }
            }
            return Environment.CurrentDirectory;
        }

        /// <summary>True when this folder really is a Chip folder.</summary>
        public static bool IsChip(string folder) => File.Exists(Path.Combine(folder, "laptop", "bridge.py"));
    }
}
