using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Windows.Forms;

[assembly: AssemblyTitle("校园失物招领系统")]
[assembly: AssemblyProduct("校园失物招领系统")]
[assembly: AssemblyDescription("校园失物招领管理系统（离线单文件版）")]
[assembly: AssemblyVersion("1.0.0.0")]
[assembly: AssemblyFileVersion("1.0.0.0")]

/// <summary>
/// 单文件启动器：把内置的 Java 运行时解压到用户目录一次，然后启动真正的程序。
/// 数据（数据库 / 图片 / 日志）由程序自己保存在 %LOCALAPPDATA%\CampusLostFound 下，
/// 因此升级或重新解压都不会丢数据。
/// </summary>
static class Program
{
    private const string AppVersion = "1.0.0";
    private const string PayloadResource = "payload.zip";

    [STAThread]
    private static void Main()
    {
        try
        {
            string baseDir = Path.Combine(
                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "CampusLostFound", "app");
            string appDir = Path.Combine(baseDir, AppVersion);
            string marker = Path.Combine(appDir, ".ready");

            if (!File.Exists(marker))
            {
                Extract(baseDir, appDir);
            }

            string exe = Path.Combine(appDir, "CampusLostFound.exe");
            if (!File.Exists(exe))
            {
                throw new FileNotFoundException("启动文件缺失：" + exe);
            }
            Process.Start(new ProcessStartInfo(exe)
            {
                WorkingDirectory = appDir,
                UseShellExecute = true
            });
        }
        catch (Exception ex)
        {
            MessageBox.Show("程序启动失败：\n\n" + ex.Message,
                "校园失物招领系统", MessageBoxButtons.OK, MessageBoxIcon.Error);
        }
    }

    private static void Extract(string baseDir, string appDir)
    {
        Directory.CreateDirectory(baseDir);
        string tmp = Path.Combine(baseDir, AppVersion + ".tmp-" + Guid.NewGuid().ToString("N"));

        using (var splash = new SplashForm())
        {
            splash.Show();
            splash.Refresh();
            try
            {
                Directory.CreateDirectory(tmp);
                using (Stream s = Assembly.GetExecutingAssembly().GetManifestResourceStream(PayloadResource))
                {
                    if (s == null) throw new InvalidOperationException("安装包数据损坏（缺少 payload）");
                    using (var zip = new ZipArchive(s, ZipArchiveMode.Read))
                    {
                        int done = 0;
                        foreach (ZipArchiveEntry entry in zip.Entries)
                        {
                            string target = Path.GetFullPath(Path.Combine(tmp, entry.FullName));
                            if (!target.StartsWith(Path.GetFullPath(tmp), StringComparison.OrdinalIgnoreCase))
                            {
                                throw new IOException("安装包包含非法路径：" + entry.FullName);
                            }
                            if (entry.FullName.EndsWith("/") || entry.FullName.EndsWith("\\"))
                            {
                                Directory.CreateDirectory(target);
                            }
                            else
                            {
                                Directory.CreateDirectory(Path.GetDirectoryName(target));
                                entry.ExtractToFile(target, true);
                            }
                            if (++done % 40 == 0)
                            {
                                splash.SetProgress(done, zip.Entries.Count);
                                Application.DoEvents();
                            }
                        }
                    }
                }

                File.WriteAllText(Path.Combine(tmp, ".ready"), DateTime.Now.ToString("s"));
                if (Directory.Exists(appDir)) Directory.Delete(appDir, true);
                Directory.Move(tmp, appDir);
            }
            catch
            {
                try { if (Directory.Exists(tmp)) Directory.Delete(tmp, true); } catch { }
                throw;
            }
        }
    }

    private sealed class SplashForm : Form
    {
        private readonly Label label;

        public SplashForm()
        {
            FormBorderStyle = FormBorderStyle.None;
            StartPosition = FormStartPosition.CenterScreen;
            Size = new Size(360, 96);
            BackColor = Color.FromArgb(79, 70, 229);
            TopMost = true;
            ShowInTaskbar = false;

            label = new Label
            {
                Text = "正在准备运行环境，请稍候…",
                ForeColor = Color.White,
                Font = new Font("Microsoft YaHei UI", 10F),
                TextAlign = ContentAlignment.MiddleCenter,
                Dock = DockStyle.Fill
            };
            Controls.Add(label);
        }

        public void SetProgress(int done, int total)
        {
            int percent = total <= 0 ? 0 : (int)(done * 100L / total);
            label.Text = "正在准备运行环境，请稍候… " + percent + "%";
            Refresh();
        }
    }
}
