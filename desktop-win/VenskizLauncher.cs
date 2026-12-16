using System;
using System.Diagnostics;
using System.IO;
using System.Reflection;
using System.Windows.Forms;

namespace VenskizLauncher
{
    internal static class Program
    {
        [STAThread]
        private static void Main()
        {
            try
            {
                string appDir = Path.Combine(
                    Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                    "Venskiz"
                );
                Directory.CreateDirectory(appDir);

                string htmlPath = Path.Combine(appDir, "venskiz-alpine-bounce.html");
                using (Stream resourceStream = Assembly.GetExecutingAssembly().GetManifestResourceStream("venskiz.html"))
                {
                    if (resourceStream == null)
                    {
                        MessageBox.Show(
                            "Embedded Venskiz animation resource was not found.",
                            "Venskiz",
                            MessageBoxButtons.OK,
                            MessageBoxIcon.Error
                        );
                        return;
                    }

                    using (FileStream fileStream = new FileStream(htmlPath, FileMode.Create, FileAccess.Write))
                    {
                        resourceStream.CopyTo(fileStream);
                    }
                }

                string edgePath = FindEdgeExecutable();
                if (edgePath != null)
                {
                    string fileUri = new Uri(htmlPath).AbsoluteUri;
                    ProcessStartInfo edgeInfo = new ProcessStartInfo(
                        edgePath,
                        "--app=\"" + fileUri + "\" --window-size=1080,760"
                    );
                    edgeInfo.UseShellExecute = false;
                    Process.Start(edgeInfo);
                }
                else
                {
                    ProcessStartInfo browserInfo = new ProcessStartInfo(htmlPath);
                    browserInfo.UseShellExecute = true;
                    Process.Start(browserInfo);
                }
            }
            catch (Exception ex)
            {
                MessageBox.Show(
                    "Unable to launch Venskiz: " + ex.Message,
                    "Venskiz",
                    MessageBoxButtons.OK,
                    MessageBoxIcon.Error
                );
            }
        }

        private static string FindEdgeExecutable()
        {
            string[] candidates = new string[]
            {
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), @"Microsoft\Edge\Application\msedge.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), @"Microsoft\Edge\Application\msedge.exe")
            };

            foreach (string candidate in candidates)
            {
                if (!string.IsNullOrEmpty(candidate) && File.Exists(candidate))
                {
                    return candidate;
                }
            }
            return null;
        }
    }
}
