using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Windows.Forms;

[assembly: AssemblyTitle("Project Manager Setup")]
[assembly: AssemblyProduct("Project Manager")]
[assembly: AssemblyVersion("1.0.3.0")]
[assembly: AssemblyFileVersion("1.0.3.0")]

internal static class Setup
{
    const string Caption = "Project Manager 1.0.3";
    const string Package = "ProjectManager.msi";

    [DllImport("msi.dll", CharSet = CharSet.Unicode)]
    static extern int MsiQueryProductState(string product);

    static bool AlreadyInstalled()
    {
        using (var stream = Assembly.GetExecutingAssembly().GetManifestResourceStream("ProductCode"))
        using (var reader = new StreamReader(stream)) {
            var code = Guid.Parse(reader.ReadToEnd()).ToString("B").ToUpperInvariant();
            return MsiQueryProductState(code) == 5; // INSTALLSTATE_DEFAULT
        }
    }

    static bool Confirm(out bool desktop)
    {
        using (var form = new Form {
            Text = Caption, StartPosition = FormStartPosition.CenterScreen,
            ClientSize = new Size(470, 215), FormBorderStyle = FormBorderStyle.FixedDialog,
            MinimizeBox = false, MaximizeBox = false, AutoScaleMode = AutoScaleMode.Dpi,
            Font = SystemFonts.MessageBoxFont, Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath)
        }) {
            var heading = new Label { Text = "Install Project Manager for this Windows user",
                Font = new Font(form.Font, FontStyle.Bold), AutoSize = true, Left = 20, Top = 20 };
            var info = new Label { Left = 20, Top = 52, Width = 430, Height = 65,
                Text = "Close Project Manager before installing. Setup adds a Start menu shortcut and installs the application in:\r\n" +
                    Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), @"Programs\ProjectManager") };
            var shortcut = new CheckBox { Left = 20, Top = 126, AutoSize = true, Text = "Add a desktop shortcut" };
            var install = new Button { Left = 240, Top = 166, Width = 100, Height = 32,
                Text = "Install", DialogResult = DialogResult.OK };
            var cancel = new Button { Left = 350, Top = 166, Width = 100, Height = 32,
                Text = "Cancel", DialogResult = DialogResult.Cancel };
            form.CancelButton = cancel;
            form.Controls.AddRange(new Control[] { heading, info, shortcut, install, cancel });
            var result = form.ShowDialog();
            desktop = shortcut.Checked;
            return result == DialogResult.OK;
        }
    }

    [STAThread]
    static int Main(string[] args)
    {
        bool check = args.Length == 2 && args[0] == "--verify";
        if (args.Length != 0 && !check) return 87;
        string work = Path.Combine(Path.GetTempPath(), "ProjectManager-" + Guid.NewGuid().ToString("N"));
        string file = Path.Combine(work, Package);
        try {
            using (var resource = Assembly.GetExecutingAssembly().GetManifestResourceStream(Package)) {
                if (resource == null) throw new InvalidDataException("Missing Windows Installer package.");
                if (check) {
                    using (var sha = SHA256.Create()) {
                        string hash = BitConverter.ToString(sha.ComputeHash(resource)).Replace("-", "");
                        return string.Equals(hash, args[1], StringComparison.OrdinalIgnoreCase) ? 0 : 13;
                    }
                }
                Application.EnableVisualStyles();
                if (AlreadyInstalled()) {
                    MessageBox.Show("This version is already installed. Open Project Manager from the Start menu.",
                        Caption, MessageBoxButtons.OK, MessageBoxIcon.Information);
                    return 0;
                }
                bool desktop;
                if (!Confirm(out desktop)) return 1602;
                Directory.CreateDirectory(work);
                using (var output = new FileStream(file, FileMode.CreateNew, FileAccess.Write)) resource.CopyTo(output);
                var log = work + ".log";
                var start = new ProcessStartInfo {
                    FileName = Path.Combine(Environment.SystemDirectory, "msiexec.exe"),
                    Arguments = "/i \"" + file + "\" /qb /norestart ADDLOCAL=Main" +
                        (desktop ? ",Desktop" : "") + " /L*v \"" + log + "\"",
                    UseShellExecute = false
                };
                using (var installer = Process.Start(start)) {
                    installer.WaitForExit();
                    int code = installer.ExitCode;
                    if (code == 0 || code == 3010) {
                        MessageBox.Show(code == 0 ? "Open Project Manager from the Start menu." :
                            "Restart Windows to complete installation.", Caption, MessageBoxButtons.OK, MessageBoxIcon.Information);
                    } else if (code != 1602) {
                        MessageBox.Show("Windows Installer returned " + code + ".\r\nLog: " + log, Caption,
                            MessageBoxButtons.OK, MessageBoxIcon.Error);
                    }
                    return code;
                }
            }
        } catch (Exception ex) {
            if (!check) MessageBox.Show(ex.Message, Caption, MessageBoxButtons.OK, MessageBoxIcon.Error);
            return 1;
        } finally {
            if (!check) {
                try { File.Delete(file); Directory.Delete(work); }
                catch (IOException) { }
                catch (UnauthorizedAccessException) { }
            }
        }
    }
}
