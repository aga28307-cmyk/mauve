using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace MauveDesktop
{
    internal static class NativeMethods
    {
        public const int DWMWA_USE_IMMERSIVE_DARK_MODE_BEFORE_20H1 = 19;
        public const int DWMWA_USE_IMMERSIVE_DARK_MODE = 20;
        public const int DWMWA_CAPTION_COLOR = 35;
        public const int DWMWA_TEXT_COLOR = 36;

        [DllImport("dwmapi.dll")]
        public static extern int DwmSetWindowAttribute(IntPtr hwnd, int attr, ref int attrValue, int attrSize);

        [DllImport("user32.dll")]
        public static extern bool SetForegroundWindow(IntPtr hWnd);

        [DllImport("user32.dll")]
        public static extern bool ShowWindow(IntPtr hWnd, int nCmdShow);

        public const int SW_RESTORE = 9;

        // Win32 Job Object to guarantee child node.exe terminates when Mauve.exe exits
        public enum JobObjectInfoType
        {
            ExtendedLimitInformation = 9
        }

        [Flags]
        public enum JobObjectLimit : uint
        {
            SilentBreakawayOk = 0x00001000,
            KillOnJobClose = 0x00002000
        }

        [StructLayout(LayoutKind.Sequential)]
        public struct JOBOBJECT_BASIC_LIMIT_INFORMATION
        {
            public long PerProcessUserTimeLimit;
            public long PerJobUserTimeLimit;
            public uint LimitFlags;
            public UIntPtr MinimumWorkingSetSize;
            public UIntPtr MaximumWorkingSetSize;
            public uint ActiveProcessLimit;
            public UIntPtr Affinity;
            public uint PriorityClass;
            public uint SchedulingClass;
        }

        [StructLayout(LayoutKind.Sequential)]
        public struct IO_COUNTERS
        {
            public ulong ReadOperationCount;
            public ulong WriteOperationCount;
            public ulong OtherOperationCount;
            public ulong ReadTransferCount;
            public ulong WriteTransferCount;
            public ulong OtherTransferCount;
        }

        [StructLayout(LayoutKind.Sequential)]
        public struct JOBOBJECT_EXTENDED_LIMIT_INFORMATION
        {
            public JOBOBJECT_BASIC_LIMIT_INFORMATION BasicLimitInformation;
            public IO_COUNTERS IoInfo;
            public UIntPtr ProcessMemoryLimit;
            public UIntPtr JobMemoryLimit;
            public UIntPtr PeakProcessMemoryUsed;
            public UIntPtr PeakJobMemoryUsed;
        }

        [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
        public static extern IntPtr CreateJobObject(IntPtr lpJobAttributes, string lpName);

        [DllImport("kernel32.dll", SetLastError = true)]
        public static extern bool SetInformationJobObject(
            IntPtr hJob,
            JobObjectInfoType infoType,
            IntPtr lpJobObjectInfo,
            uint cbJobObjectInfoLength);

        [DllImport("kernel32.dll", SetLastError = true)]
        public static extern bool AssignProcessToJobObject(IntPtr hJob, IntPtr hProcess);

        [DllImport("kernel32.dll", SetLastError = true)]
        public static extern bool CloseHandle(IntPtr hObject);
    }

    internal static class AppLogger
    {
        private static readonly object Sync = new object();
        private static readonly string LogPath = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "Mauve",
            "mauve.log");

        public static void Info(string message)
        {
            Write("INFO", message);
        }

        public static void Error(string message)
        {
            Write("ERROR", message);
        }

        private static void Write(string level, string message)
        {
            try
            {
                lock (Sync)
                {
                    string dir = Path.GetDirectoryName(LogPath);
                    if (!Directory.Exists(dir)) Directory.CreateDirectory(dir);
                    if (File.Exists(LogPath))
                    {
                        FileInfo fi = new FileInfo(LogPath);
                        if (fi.Length > 512 * 1024)
                        {
                            File.Delete(LogPath);
                        }
                    }
                    string line = string.Format("[{0:yyyy-MM-dd HH:mm:ss}] [{1}] {2}{3}",
                        DateTime.Now, level, message, Environment.NewLine);
                    File.AppendAllText(LogPath, line, Encoding.UTF8);
                }
            }
            catch
            {
                // Ignore logging failures
            }
        }
    }

    internal sealed class NodeBackend : IDisposable
    {
        private Process _process;
        private IntPtr _jobHandle = IntPtr.Zero;
        private bool _disposed;

        public int Port { get; private set; }
        public string BaseUrl { get { return string.Format("http://127.0.0.1:{0}", Port); } }

        public bool Start(out string errorMessage)
        {
            errorMessage = null;
            string baseDir = AppDomain.CurrentDomain.BaseDirectory;

            string nodeExe = ResolveNodePath(baseDir);
            if (string.IsNullOrEmpty(nodeExe) || !File.Exists(nodeExe))
            {
                errorMessage = "Не найден встроенный runtime Node.js (runtime\\node.exe). Переустановите Mauve.";
                return false;
            }

            string serverScript = ResolveServerScript(baseDir);
            if (string.IsNullOrEmpty(serverScript) || !File.Exists(serverScript))
            {
                errorMessage = "Не найден файл сервера приложения (app\\server.mjs). Переустановите Mauve.";
                return false;
            }

            Port = ChoosePort(4177);
            AppLogger.Info(string.Format("Starting backend: node={0}, script={1}, port={2}", nodeExe, serverScript, Port));

            CreateKillOnCloseJob();

            ProcessStartInfo psi = new ProcessStartInfo();
            psi.FileName = nodeExe;
            psi.Arguments = string.Format("\"{0}\"", serverScript);
            psi.WorkingDirectory = Path.GetDirectoryName(serverScript);
            psi.UseShellExecute = false;
            psi.CreateNoWindow = true;
            psi.RedirectStandardOutput = true;
            psi.RedirectStandardError = true;
            psi.StandardOutputEncoding = Encoding.UTF8;
            psi.StandardErrorEncoding = Encoding.UTF8;
            psi.EnvironmentVariables["MAUVE_PORT"] = Port.ToString();
            psi.EnvironmentVariables["MAUVE_DESKTOP_HOST"] = "1";
            psi.EnvironmentVariables["MAUVE_HOST_PID"] = Process.GetCurrentProcess().Id.ToString();

            try
            {
                _process = new Process();
                _process.StartInfo = psi;
                _process.OutputDataReceived += delegate(object sender, DataReceivedEventArgs e)
                {
                    if (!string.IsNullOrEmpty(e.Data)) AppLogger.Info("[node] " + e.Data);
                };
                _process.ErrorDataReceived += delegate(object sender, DataReceivedEventArgs e)
                {
                    if (!string.IsNullOrEmpty(e.Data)) AppLogger.Error("[node] " + e.Data);
                };

                if (!_process.Start())
                {
                    errorMessage = "Не удалось запустить локальный сервер Mauve.";
                    return false;
                }

                if (_jobHandle != IntPtr.Zero)
                {
                    NativeMethods.AssignProcessToJobObject(_jobHandle, _process.Handle);
                }

                _process.BeginOutputReadLine();
                _process.BeginErrorReadLine();
            }
            catch (Exception ex)
            {
                AppLogger.Error("Failed to start node process: " + ex);
                errorMessage = "Ошибка запуска сервера Mauve: " + ex.Message;
                return false;
            }

            return true;
        }

        public async Task<bool> WaitUntilReadyAsync(int timeoutMs)
        {
            Stopwatch sw = Stopwatch.StartNew();
            string healthUrl = BaseUrl + "/api/version";

            while (sw.ElapsedMilliseconds < timeoutMs)
            {
                if (_process == null || _process.HasExited)
                {
                    AppLogger.Error("Node backend exited prematurely with code " + (_process != null ? _process.ExitCode.ToString() : "null"));
                    return false;
                }

                try
                {
                    HttpWebRequest req = (HttpWebRequest)WebRequest.Create(healthUrl);
                    req.Method = "GET";
                    req.Timeout = 600;
                    req.ReadWriteTimeout = 600;
                    req.Proxy = null;
                    using (HttpWebResponse resp = (HttpWebResponse)await req.GetResponseAsync())
                    {
                        if ((int)resp.StatusCode >= 200 && (int)resp.StatusCode < 300)
                        {
                            AppLogger.Info("Backend ready in " + sw.ElapsedMilliseconds + "ms");
                            return true;
                        }
                    }
                }
                catch
                {
                    // Server still warming up
                }

                await Task.Delay(60);
            }

            AppLogger.Error("Timed out waiting for Node backend on " + healthUrl);
            return false;
        }

        private static string ResolveNodePath(string baseDir)
        {
            string bundled = Path.Combine(baseDir, "runtime", "node.exe");
            if (File.Exists(bundled)) return bundled;

            string local = Path.Combine(baseDir, "node.exe");
            if (File.Exists(local)) return local;

            // Fallback to system PATH (useful during development)
            string pathEnv = Environment.GetEnvironmentVariable("PATH") ?? string.Empty;
            string[] dirs = pathEnv.Split(';');
            for (int i = 0; i < dirs.Length; i++)
            {
                string d = dirs[i].Trim();
                if (d.Length == 0) continue;
                string candidate = Path.Combine(d, "node.exe");
                if (File.Exists(candidate)) return candidate;
            }
            return null;
        }

        private static string ResolveServerScript(string baseDir)
        {
            string[] candidates = new string[]
            {
                Path.Combine(baseDir, "app", "server.mjs"),
                Path.Combine(baseDir, "server.mjs"),
                Path.GetFullPath(Path.Combine(baseDir, "..", "..", "server.mjs"))
            };
            for (int i = 0; i < candidates.Length; i++)
            {
                if (File.Exists(candidates[i])) return candidates[i];
            }
            return null;
        }

        private static int ChoosePort(int preferred)
        {
            if (IsPortFree(preferred)) return preferred;

            TcpListener listener = new TcpListener(IPAddress.Loopback, 0);
            listener.Start();
            int freePort = ((IPEndPoint)listener.LocalEndpoint).Port;
            listener.Stop();
            return freePort;
        }

        private static bool IsPortFree(int port)
        {
            TcpListener listener = null;
            try
            {
                listener = new TcpListener(IPAddress.Loopback, port);
                listener.Start();
                return true;
            }
            catch
            {
                return false;
            }
            finally
            {
                if (listener != null)
                {
                    try { listener.Stop(); } catch { }
                }
            }
        }

        private void CreateKillOnCloseJob()
        {
            try
            {
                _jobHandle = NativeMethods.CreateJobObject(IntPtr.Zero, null);
                if (_jobHandle == IntPtr.Zero) return;

                NativeMethods.JOBOBJECT_EXTENDED_LIMIT_INFORMATION info = new NativeMethods.JOBOBJECT_EXTENDED_LIMIT_INFORMATION();
                // KillOnJobClose stops node.exe when Mauve exits; SilentBreakawayOk lets spawned update installers survive Mauve closing
                info.BasicLimitInformation.LimitFlags = (uint)(
                    NativeMethods.JobObjectLimit.KillOnJobClose |
                    NativeMethods.JobObjectLimit.SilentBreakawayOk);

                int length = Marshal.SizeOf(typeof(NativeMethods.JOBOBJECT_EXTENDED_LIMIT_INFORMATION));
                IntPtr ptr = Marshal.AllocHGlobal(length);
                try
                {
                    Marshal.StructureToPtr(info, ptr, false);
                    NativeMethods.SetInformationJobObject(
                        _jobHandle,
                        NativeMethods.JobObjectInfoType.ExtendedLimitInformation,
                        ptr,
                        (uint)length);
                }
                finally
                {
                    Marshal.FreeHGlobal(ptr);
                }
            }
            catch (Exception ex)
            {
                AppLogger.Error("Job object setup warning: " + ex.Message);
            }
        }

        public void Dispose()
        {
            if (_disposed) return;
            _disposed = true;

            try
            {
                if (_process != null)
                {
                    if (!_process.HasExited)
                    {
                        _process.Kill();
                        _process.WaitForExit(1500);
                    }
                    _process.Dispose();
                    _process = null;
                }
            }
            catch
            {
                // Best effort cleanup
            }

            if (_jobHandle != IntPtr.Zero)
            {
                try { NativeMethods.CloseHandle(_jobHandle); } catch { }
                _jobHandle = IntPtr.Zero;
            }
        }
    }

    internal sealed class MainForm : Form
    {
        private readonly NodeBackend _backend;
        private readonly bool _enableDevTools;
        private readonly EventWaitHandle _activateEvent;
        private readonly ManualResetEvent _shutdownEvent = new ManualResetEvent(false);
        private Thread _activationListenerThread;

        private WebView2 _webView;
        private Panel _splashPanel;
        private Label _splashStatus;
        private bool _closing;

        // Fullscreen state preservation
        private bool _isFullscreen;
        private FormWindowState _preFsWindowState;
        private FormBorderStyle _preFsBorderStyle;
        private Rectangle _preFsBounds;

        // Allowed user-clicked external URLs from the top-level Mauve UI
        private readonly object _externalLock = new object();
        private readonly Dictionary<string, DateTime> _allowedExternalUrls = new Dictionary<string, DateTime>(StringComparer.OrdinalIgnoreCase);

        private static readonly string DataRoot = Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "Mauve");

        private static readonly string WindowStatePath = Path.Combine(DataRoot, "window.ini");

        private static readonly string InitBridgeScript =
            "(function(){\n" +
            "  if (window !== window.top) return;\n" +
            "  if (location.hostname !== '127.0.0.1' && location.hostname !== 'localhost') return;\n" +
            "  var post = function(msg){ try { window.chrome && window.chrome.webview && window.chrome.webview.postMessage(msg); } catch(e){} };\n" +
            "  var sendTheme = function(){\n" +
            "    var t = (document.documentElement && document.documentElement.getAttribute('data-theme')) || 'mauve';\n" +
            "    post('theme:' + t);\n" +
            "  };\n" +
            "  document.addEventListener('DOMContentLoaded', function(){\n" +
            "    sendTheme();\n" +
            "    try {\n" +
            "      new MutationObserver(sendTheme).observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] });\n" +
            "    } catch(e){}\n" +
            "  });\n" +
            "  window.addEventListener('load', sendTheme);\n" +
            "  document.addEventListener('click', function(ev){\n" +
            "    var a = ev.target && ev.target.closest ? ev.target.closest('a[target=\"_blank\"]') : null;\n" +
            "    if (a && a.href && /^https?:\\/\\//i.test(a.href)) {\n" +
            "      ev.preventDefault();\n" +
            "      post('openExternal:' + a.href);\n" +
            "    }\n" +
            "  }, true);\n" +
            "  var origOpen = window.open;\n" +
            "  window.open = function(url){\n" +
            "    if (typeof url === 'string' && /^https?:\\/\\//i.test(url)) {\n" +
            "      post('openExternal:' + url);\n" +
            "      return null;\n" +
            "    }\n" +
            "    return origOpen ? origOpen.apply(window, arguments) : null;\n" +
            "  };\n" +
            "})();";

        public MainForm(NodeBackend backend, EventWaitHandle activateEvent, bool enableDevTools)
        {
            _backend = backend;
            _activateEvent = activateEvent;
            _enableDevTools = enableDevTools;

            Text = "Mauve";
            BackColor = Color.FromArgb(11, 7, 10);
            ForeColor = Color.FromArgb(242, 233, 238);
            MinimumSize = new Size(920, 600);
            StartPosition = FormStartPosition.CenterScreen;
            Size = new Size(1320, 840);
            AutoScaleMode = AutoScaleMode.Dpi;

            try
            {
                Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);
            }
            catch
            {
                // Ignore if icon extraction fails
            }

            LoadWindowBounds();
            BuildSplashUi();

            Load += OnFormLoad;
            FormClosing += OnFormClosing;

            StartActivationListener();
        }

        protected override void OnHandleCreated(EventArgs e)
        {
            base.OnHandleCreated(e);
            ApplyTitleBarTheme("mauve");
        }

        private void BuildSplashUi()
        {
            _splashPanel = new Panel();
            _splashPanel.Dock = DockStyle.Fill;
            _splashPanel.BackColor = Color.FromArgb(11, 7, 10);

            TableLayoutPanel layout = new TableLayoutPanel();
            layout.Dock = DockStyle.Fill;
            layout.ColumnCount = 1;
            layout.RowCount = 4;
            layout.RowStyles.Add(new RowStyle(SizeType.Percent, 45f));
            layout.RowStyles.Add(new RowStyle(SizeType.AutoSize));
            layout.RowStyles.Add(new RowStyle(SizeType.AutoSize));
            layout.RowStyles.Add(new RowStyle(SizeType.Percent, 55f));

            Label title = new Label();
            title.Text = "Mauve";
            title.Font = new Font("Segoe UI", 28f, FontStyle.Bold, GraphicsUnit.Point);
            title.ForeColor = Color.FromArgb(201, 166, 182);
            title.AutoSize = true;
            title.Anchor = AnchorStyles.None;
            title.Margin = new Padding(0, 0, 0, 8);

            _splashStatus = new Label();
            _splashStatus.Text = "Запуск кинотеатра...";
            _splashStatus.Font = new Font("Segoe UI", 10.5f, FontStyle.Regular, GraphicsUnit.Point);
            _splashStatus.ForeColor = Color.FromArgb(156, 132, 144);
            _splashStatus.AutoSize = true;
            _splashStatus.Anchor = AnchorStyles.None;

            layout.Controls.Add(title, 0, 1);
            layout.Controls.Add(_splashStatus, 0, 2);
            _splashPanel.Controls.Add(layout);

            Controls.Add(_splashPanel);
        }

        private void StartActivationListener()
        {
            if (_activateEvent == null) return;
            _activationListenerThread = new Thread(delegate()
            {
                WaitHandle[] handles = new WaitHandle[] { _activateEvent, _shutdownEvent };
                while (true)
                {
                    int idx = WaitHandle.WaitAny(handles);
                    if (idx == 1) break;
                    if (idx == 0)
                    {
                        try
                        {
                            if (!IsDisposed && IsHandleCreated)
                            {
                                BeginInvoke(new Action(BringWindowToFront));
                            }
                        }
                        catch
                        {
                            break;
                        }
                    }
                }
            });
            _activationListenerThread.IsBackground = true;
            _activationListenerThread.Start();
        }

        private void BringWindowToFront()
        {
            if (WindowState == FormWindowState.Minimized)
            {
                NativeMethods.ShowWindow(Handle, NativeMethods.SW_RESTORE);
            }
            Show();
            Activate();
            NativeMethods.SetForegroundWindow(Handle);
        }

        private async void OnFormLoad(object sender, EventArgs e)
        {
            try
            {
                string startError;
                if (!_backend.Start(out startError))
                {
                    MessageBox.Show(this, startError, "Mauve — Ошибка запуска", MessageBoxButtons.OK, MessageBoxIcon.Error);
                    Close();
                    return;
                }

                bool ready = await _backend.WaitUntilReadyAsync(12000);
                if (_closing || IsDisposed) return;
                if (!ready)
                {
                    MessageBox.Show(
                        this,
                        "Не удалось запустить локальный сервер Mauve.\nПодробности записаны в %LOCALAPPDATA%\\Mauve\\mauve.log",
                        "Mauve — Ошибка запуска",
                        MessageBoxButtons.OK,
                        MessageBoxIcon.Error);
                    Close();
                    return;
                }

                _splashStatus.Text = "Инициализация интерфейса...";
                await InitializeWebViewAsync();
            }
            catch (Exception ex)
            {
                if (_closing || IsDisposed) return;
                AppLogger.Error("Startup exception: " + ex);
                MessageBox.Show(this, "Ошибка запуска Mauve:\n" + ex.Message, "Mauve", MessageBoxButtons.OK, MessageBoxIcon.Error);
                Close();
            }
        }

        private async Task InitializeWebViewAsync()
        {
            string userDataFolder = Path.Combine(DataRoot, "WebView2");
            Directory.CreateDirectory(userDataFolder);

            CoreWebView2Environment env;
            try
            {
                CoreWebView2EnvironmentOptions options = new CoreWebView2EnvironmentOptions(
                    "--autoplay-policy=no-user-gesture-required --disable-background-timer-throttling --disable-renderer-backgrounding");
                env = await CoreWebView2Environment.CreateAsync(null, userDataFolder, options);
            }
            catch (WebView2RuntimeNotFoundException)
            {
                HandleMissingWebView2();
                return;
            }
            catch (Exception ex)
            {
                if (ex.Message != null && ex.Message.IndexOf("WebView2", StringComparison.OrdinalIgnoreCase) >= 0)
                {
                    HandleMissingWebView2();
                    return;
                }
                throw;
            }

            if (_closing || IsDisposed) return;

            _webView = new WebView2();
            _webView.Dock = DockStyle.Fill;
            _webView.DefaultBackgroundColor = Color.FromArgb(255, 11, 7, 10);
            Controls.Add(_webView);
            if (_splashPanel != null)
            {
                _splashPanel.BringToFront();
            }

            await _webView.EnsureCoreWebView2Async(env);
            if (_closing || IsDisposed || _webView == null || _webView.CoreWebView2 == null) return;

            AppLogger.Info("WebView2 initialized: " + env.BrowserVersionString);

            CoreWebView2 core = _webView.CoreWebView2;
            core.Settings.IsStatusBarEnabled = false;
            core.Settings.IsSwipeNavigationEnabled = false;
            core.Settings.AreDevToolsEnabled = _enableDevTools;
            core.Settings.AreDefaultContextMenusEnabled = true;
            core.Settings.IsZoomControlEnabled = true;

            core.ContainsFullScreenElementChanged += OnContainsFullScreenElementChanged;
            core.ProcessFailed += OnProcessFailed;
            core.NewWindowRequested += OnNewWindowRequested;
            core.NavigationStarting += OnNavigationStarting;
            core.WebMessageReceived += OnWebMessageReceived;
            core.NavigationCompleted += OnNavigationCompleted;

            await core.AddScriptToExecuteOnDocumentCreatedAsync(InitBridgeScript);
            if (_closing || IsDisposed || _webView == null) return;

            _webView.Source = new Uri(_backend.BaseUrl + "/");
        }

        private void OnNavigationCompleted(object sender, CoreWebView2NavigationCompletedEventArgs e)
        {
            AppLogger.Info(string.Format("NavigationCompleted: IsSuccess={0}, Status={1}", e.IsSuccess, e.WebErrorStatus));
            if (_splashPanel != null && _splashPanel.Visible)
            {
                _splashPanel.Visible = false;
            }
            if (_webView != null)
            {
                _webView.BringToFront();
                _webView.Focus();
            }
        }

        private void OnNavigationStarting(object sender, CoreWebView2NavigationStartingEventArgs e)
        {
            // Keep top-level window anchored to local Mauve server (iframes are unaffected by top-level NavigationStarting)
            try
            {
                Uri target = new Uri(e.Uri);
                if (target.Scheme == "about" || target.Scheme == "blob" || target.Scheme == "data")
                {
                    return;
                }
                bool isLocal = (target.Host == "127.0.0.1" || target.Host == "localhost") && target.Port == _backend.Port;
                if (!isLocal)
                {
                    e.Cancel = true;
                    if (target.Scheme == "https" || target.Scheme == "http")
                    {
                        OpenExternalUrl(target.AbsoluteUri);
                    }
                }
            }
            catch
            {
                // Ignore malformed URI
            }
        }

        private bool IsLocalAppOrigin(string rawUri)
        {
            if (string.IsNullOrEmpty(rawUri)) return false;
            Uri parsed;
            if (!Uri.TryCreate(rawUri, UriKind.Absolute, out parsed)) return false;
            return (parsed.Scheme == "http" || parsed.Scheme == "https") &&
                   (parsed.Host == "127.0.0.1" || parsed.Host == "localhost") &&
                   parsed.Port == _backend.Port;
        }

        private void OnWebMessageReceived(object sender, CoreWebView2WebMessageReceivedEventArgs e)
        {
            try
            {
                // Reject WebMessages originating from embedded third-party player iframes
                if (!IsLocalAppOrigin(e.Source))
                {
                    AppLogger.Info("Ignored WebMessage from non-local origin: " + e.Source);
                    return;
                }

                string msg = e.TryGetWebMessageAsString();
                if (string.IsNullOrEmpty(msg)) return;

                if (msg.StartsWith("theme:", StringComparison.Ordinal))
                {
                    string theme = msg.Substring("theme:".Length).Trim();
                    ApplyTitleBarTheme(theme);
                }
                else if (msg.StartsWith("allowExternal:", StringComparison.Ordinal))
                {
                    string url = msg.Substring("allowExternal:".Length).Trim();
                    AllowExternalUrlBriefly(url);
                }
                else if (msg.StartsWith("openExternal:", StringComparison.Ordinal))
                {
                    string url = msg.Substring("openExternal:".Length).Trim();
                    OpenExternalUrl(url);
                }
                else if (msg.StartsWith("alwaysOnTop:", StringComparison.Ordinal))
                {
                    string mode = msg.Substring("alwaysOnTop:".Length).Trim().ToLowerInvariant();
                    BeginInvoke((Action)(() =>
                    {
                        if (mode == "on" || mode == "true") TopMost = true;
                        else if (mode == "off" || mode == "false") TopMost = false;
                        else TopMost = !TopMost;
                    }));
                }
            }
            catch
            {
                // Ignore malformed messages
            }
        }

        private void AllowExternalUrlBriefly(string url)
        {
            if (string.IsNullOrEmpty(url)) return;
            lock (_externalLock)
            {
                _allowedExternalUrls[url] = DateTime.UtcNow.AddSeconds(5);
            }
        }

        private bool ConsumeAllowedExternalUrl(string url)
        {
            if (string.IsNullOrEmpty(url)) return false;
            DateTime now = DateTime.UtcNow;
            lock (_externalLock)
            {
                List<string> expired = null;
                foreach (KeyValuePair<string, DateTime> kv in _allowedExternalUrls)
                {
                    if (kv.Value < now)
                    {
                        if (expired == null) expired = new List<string>();
                        expired.Add(kv.Key);
                    }
                }
                if (expired != null)
                {
                    for (int i = 0; i < expired.Count; i++) _allowedExternalUrls.Remove(expired[i]);
                }

                if (_allowedExternalUrls.ContainsKey(url))
                {
                    _allowedExternalUrls.Remove(url);
                    return true;
                }
            }
            return false;
        }

        private void OnNewWindowRequested(object sender, CoreWebView2NewWindowRequestedEventArgs e)
        {
            // Block ad/popup windows spawned by third-party video player iframes;
            // allow only explicit Mauve UI external actions (e.g. YouTube trailers, "Открыть отдельно").
            e.Handled = true;
            try
            {
                string uri = e.Uri;
                if (string.IsNullOrEmpty(uri)) return;

                Uri parsed = new Uri(uri);
                if (parsed.Scheme != "http" && parsed.Scheme != "https") return;

                bool trustedHost =
                    parsed.Host.EndsWith("youtube.com", StringComparison.OrdinalIgnoreCase) ||
                    parsed.Host.EndsWith("youtu.be", StringComparison.OrdinalIgnoreCase) ||
                    parsed.Host.EndsWith("kinopoisk.ru", StringComparison.OrdinalIgnoreCase);

                if (ConsumeAllowedExternalUrl(uri) || (e.IsUserInitiated && trustedHost))
                {
                    OpenExternalUrl(uri);
                }
                else
                {
                    AppLogger.Info("Blocked popup window: " + uri);
                }
            }
            catch
            {
                // Ignore invalid popup URI
            }
        }

        private int _renderCrashCount;
        private DateTime _lastRenderCrashUtc = DateTime.MinValue;

        private static void OpenExternalUrl(string url)
        {
            try
            {
                Uri parsed;
                if (!Uri.TryCreate(url, UriKind.Absolute, out parsed)) return;
                if (!string.Equals(parsed.Scheme, "https", StringComparison.OrdinalIgnoreCase) &&
                    !string.Equals(parsed.Scheme, "http", StringComparison.OrdinalIgnoreCase))
                {
                    AppLogger.Info("Blocked non-HTTP external URI scheme: " + parsed.Scheme);
                    return;
                }
                ProcessStartInfo psi = new ProcessStartInfo(parsed.AbsoluteUri);
                psi.UseShellExecute = true;
                Process.Start(psi);
            }
            catch (Exception ex)
            {
                AppLogger.Error("Failed to open external URL: " + ex.Message);
            }
        }

        private async void OnProcessFailed(object sender, CoreWebView2ProcessFailedEventArgs e)
        {
            AppLogger.Error(string.Format("WebView2 ProcessFailed: Kind={0}, Reason={1}, ExitCode={2}",
                e.ProcessFailedKind, e.Reason, e.ExitCode));

            DateTime now = DateTime.UtcNow;
            if ((now - _lastRenderCrashUtc).TotalSeconds > 60)
            {
                _renderCrashCount = 0;
            }
            _lastRenderCrashUtc = now;
            _renderCrashCount++;

            if (_renderCrashCount > 3)
            {
                AppLogger.Error("WebView2 exceeded recovery limit (3 crashes in 60s).");
                return;
            }

            if (e.ProcessFailedKind == CoreWebView2ProcessFailedKind.BrowserProcessExited)
            {
                try
                {
                    if (_isFullscreen) SetFullscreen(false);
                    if (_webView != null)
                    {
                        Controls.Remove(_webView);
                        _webView.Dispose();
                        _webView = null;
                    }
                    if (!_closing && !IsDisposed)
                    {
                        await InitializeWebViewAsync();
                    }
                }
                catch (Exception ex)
                {
                    AppLogger.Error("Failed to recreate WebView2 after BrowserProcessExited: " + ex.Message);
                }
            }
            else if (e.ProcessFailedKind == CoreWebView2ProcessFailedKind.RenderProcessExited ||
                     e.ProcessFailedKind == CoreWebView2ProcessFailedKind.RenderProcessUnresponsive)
            {
                try
                {
                    if (_isFullscreen) SetFullscreen(false);
                    if (_webView != null && _webView.CoreWebView2 != null)
                    {
                        _webView.CoreWebView2.Reload();
                    }
                }
                catch { }
            }
        }

        private void OnContainsFullScreenElementChanged(object sender, object e)
        {
            if (_webView == null || _webView.CoreWebView2 == null) return;
            bool enterFs = _webView.CoreWebView2.ContainsFullScreenElement;
            SetFullscreen(enterFs);
        }

        private void SetFullscreen(bool enable)
        {
            if (enable == _isFullscreen) return;
            _isFullscreen = enable;

            SuspendLayout();
            try
            {
                if (enable)
                {
                    _preFsWindowState = WindowState;
                    _preFsBorderStyle = FormBorderStyle;
                    _preFsBounds = (WindowState == FormWindowState.Normal) ? Bounds : RestoreBounds;

                    Screen screen = Screen.FromControl(this);
                    FormBorderStyle = FormBorderStyle.None;
                    WindowState = FormWindowState.Normal;
                    Bounds = screen.Bounds;
                }
                else
                {
                    FormBorderStyle = _preFsBorderStyle;
                    Bounds = _preFsBounds;
                    WindowState = _preFsWindowState;
                }
            }
            catch (Exception ex)
            {
                AppLogger.Error("SetFullscreen warning: " + ex.Message);
            }
            finally
            {
                ResumeLayout(true);
            }
        }

        private void ApplyTitleBarTheme(string theme)
        {
            if (!IsHandleCreated) return;
            bool isLight = string.Equals(theme, "light", StringComparison.OrdinalIgnoreCase);

            int darkFlag = isLight ? 0 : 1;
            NativeMethods.DwmSetWindowAttribute(Handle, NativeMethods.DWMWA_USE_IMMERSIVE_DARK_MODE, ref darkFlag, sizeof(int));
            NativeMethods.DwmSetWindowAttribute(Handle, NativeMethods.DWMWA_USE_IMMERSIVE_DARK_MODE_BEFORE_20H1, ref darkFlag, sizeof(int));

            // COLORREF is 0x00BBGGRR
            int captionColor;
            int textColor;
            if (isLight)
            {
                captionColor = ToColorRef(244, 241, 243); // #F4F1F3
                textColor = ToColorRef(25, 18, 22);       // #191216
                BackColor = Color.FromArgb(244, 241, 243);
            }
            else if (string.Equals(theme, "obsidian", StringComparison.OrdinalIgnoreCase))
            {
                captionColor = ToColorRef(10, 10, 13);    // #0A0A0D
                textColor = ToColorRef(243, 243, 246);
                BackColor = Color.FromArgb(10, 10, 13);
            }
            else if (string.Equals(theme, "slate", StringComparison.OrdinalIgnoreCase))
            {
                captionColor = ToColorRef(14, 20, 28);    // #0E141C
                textColor = ToColorRef(239, 244, 250);
                BackColor = Color.FromArgb(14, 20, 28);
            }
            else if (string.Equals(theme, "amoled", StringComparison.OrdinalIgnoreCase))
            {
                captionColor = ToColorRef(0, 0, 0);       // #000000
                textColor = ToColorRef(242, 233, 238);
                BackColor = Color.FromArgb(0, 0, 0);
            }
            else
            {
                captionColor = ToColorRef(11, 7, 10);     // #0B070A
                textColor = ToColorRef(242, 233, 238);
                BackColor = Color.FromArgb(11, 7, 10);
            }

            NativeMethods.DwmSetWindowAttribute(Handle, NativeMethods.DWMWA_CAPTION_COLOR, ref captionColor, sizeof(int));
            NativeMethods.DwmSetWindowAttribute(Handle, NativeMethods.DWMWA_TEXT_COLOR, ref textColor, sizeof(int));
        }

        private static int ToColorRef(int r, int g, int b)
        {
            return (b << 16) | (g << 8) | r;
        }

        private void HandleMissingWebView2()
        {
            DialogResult res = MessageBox.Show(
                this,
                "Для работы встроенного окна Mauve требуется компонент Microsoft Edge WebView2 Runtime.\n\n" +
                "Нажмите «Да», чтобы открыть официальную страницу загрузки WebView2 Runtime.",
                "Mauve — Требуется WebView2 Runtime",
                MessageBoxButtons.YesNo,
                MessageBoxIcon.Warning);

            if (res == DialogResult.Yes)
            {
                OpenExternalUrl("https://developer.microsoft.com/ru-ru/microsoft-edge/webview2/");
            }
            Close();
        }

        private void LoadWindowBounds()
        {
            try
            {
                if (!File.Exists(WindowStatePath)) return;
                string[] lines = File.ReadAllLines(WindowStatePath, Encoding.UTF8);
                int x = 0, y = 0, w = 1320, h = 840;
                bool hasPos = false;
                bool maximized = false;

                for (int i = 0; i < lines.Length; i++)
                {
                    string[] parts = lines[i].Split('=');
                    if (parts.Length != 2) continue;
                    string k = parts[0].Trim();
                    string v = parts[1].Trim();
                    int n;
                    if (k == "x" && int.TryParse(v, out n)) { x = n; hasPos = true; }
                    else if (k == "y" && int.TryParse(v, out n)) { y = n; }
                    else if (k == "w" && int.TryParse(v, out n)) { w = Math.Max(920, n); }
                    else if (k == "h" && int.TryParse(v, out n)) { h = Math.Max(600, n); }
                    else if (k == "maximized") { maximized = string.Equals(v, "1", StringComparison.Ordinal); }
                }

                if (hasPos)
                {
                    Rectangle rect = new Rectangle(x, y, w, h);
                    bool visible = false;
                    Screen[] screens = Screen.AllScreens;
                    for (int i = 0; i < screens.Length; i++)
                    {
                        Rectangle inter = Rectangle.Intersect(screens[i].WorkingArea, rect);
                        if (inter.Width >= 200 && inter.Height >= 150)
                        {
                            visible = true;
                            break;
                        }
                    }

                    if (visible)
                    {
                        StartPosition = FormStartPosition.Manual;
                        Bounds = rect;
                    }
                }
                if (maximized)
                {
                    WindowState = FormWindowState.Maximized;
                }
            }
            catch
            {
                // Use default window bounds
            }
        }

        private void SaveWindowBounds()
        {
            try
            {
                Directory.CreateDirectory(DataRoot);
                Rectangle rect = _isFullscreen
                    ? _preFsBounds
                    : (WindowState == FormWindowState.Normal ? Bounds : RestoreBounds);
                bool maximized = _isFullscreen
                    ? (_preFsWindowState == FormWindowState.Maximized)
                    : (WindowState == FormWindowState.Maximized);

                string content = string.Format("x={0}\ny={1}\nw={2}\nh={3}\nmaximized={4}\n",
                    rect.X, rect.Y, rect.Width, rect.Height, maximized ? 1 : 0);
                File.WriteAllText(WindowStatePath, content, Encoding.UTF8);
            }
            catch
            {
                // Ignore save errors
            }
        }

        private void OnFormClosing(object sender, FormClosingEventArgs e)
        {
            _closing = true;
            SaveWindowBounds();
            _shutdownEvent.Set();
            try
            {
                if (_webView != null)
                {
                    _webView.Dispose();
                    _webView = null;
                }
            }
            catch { }
            _backend.Dispose();
        }
    }

    internal static class Program
    {
        private const string MutexName = "MauveDesktopSingleInstance";
        private const string ActivateEventName = "MauveDesktopActivateEvent";

        [STAThread]
        private static void Main(string[] args)
        {
            bool createdNew = false;
            Mutex mutex = null;
            try
            {
                mutex = new Mutex(true, MutexName, out createdNew);
            }
            catch (AbandonedMutexException)
            {
                createdNew = true;
            }

            using (mutex)
            {
                if (!createdNew)
                {
                    try
                    {
                        using (EventWaitHandle ev = EventWaitHandle.OpenExisting(ActivateEventName))
                        {
                            ev.Set();
                        }
                    }
                    catch
                    {
                        // Existing instance might still be starting
                    }
                    return;
                }

                bool enableDevTools = false;
                if (args != null)
                {
                    for (int i = 0; i < args.Length; i++)
                    {
                        if (string.Equals(args[i], "--devtools", StringComparison.OrdinalIgnoreCase))
                        {
                            enableDevTools = true;
                        }
                    }
                }

                Application.EnableVisualStyles();
                Application.SetCompatibleTextRenderingDefault(false);

                using (EventWaitHandle activateEvent = new EventWaitHandle(false, EventResetMode.AutoReset, ActivateEventName))
                using (NodeBackend backend = new NodeBackend())
                {
                    Application.Run(new MainForm(backend, activateEvent, enableDevTools));
                }
            }
        }
    }
}
