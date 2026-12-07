using System.Windows.Media;
using System.Windows.Media.Imaging;
using QRCoder;

namespace ChipDesktop
{
    /// <summary>The pairing address as a QR code, so the phone scans it instead of typing it.</summary>
    internal static class QrCode
    {
        const int Scale = 4;   // pixels per QR module: sharp on screen, and large enough to scan
        const int Quiet = 4;   // the quiet zone scanners need around the code

        /// <summary>The code for this text, or null if it can't be made (the window then shows nothing).</summary>
        public static ImageSource? For(string text)
        {
            try
            {
                using var generator = new QRCodeGenerator();
                using QRCodeData data = generator.CreateQrCode(text, QRCodeGenerator.ECCLevel.M);

                int modules = data.ModuleMatrix.Count;
                int pixels = (modules + Quiet * 2) * Scale;
                var buffer = new byte[pixels * pixels * 4];
                for (int i = 0; i < buffer.Length; i += 4)
                {
                    buffer[i] = 0xFF;
                    buffer[i + 1] = 0xFF;
                    buffer[i + 2] = 0xFF;
                    buffer[i + 3] = 0xFF;
                }

                for (int row = 0; row < modules; row++)
                {
                    for (int column = 0; column < modules; column++)
                    {
                        if (!data.ModuleMatrix[row][column]) continue;
                        int left = (column + Quiet) * Scale;
                        int top = (row + Quiet) * Scale;
                        for (int y = top; y < top + Scale; y++)
                        {
                            int at = (y * pixels + left) * 4;
                            for (int x = 0; x < Scale; x++, at += 4)
                            {
                                buffer[at] = 0x00;
                                buffer[at + 1] = 0x00;
                                buffer[at + 2] = 0x00;
                            }
                        }
                    }
                }

                var image = BitmapSource.Create(pixels, pixels, 96, 96, PixelFormats.Bgra32, null, buffer, pixels * 4);
                image.Freeze();
                return image;
            }
            catch (System.Exception)
            {
                return null;
            }
        }
    }
}
