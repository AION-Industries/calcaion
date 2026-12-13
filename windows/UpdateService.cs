using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Net.Http;
using System.Security.Cryptography;
using System.Text.Json;
using System.Threading;
using System.Threading.Tasks;

namespace Calculatornew
{
    public sealed class UpdateInfo
    {
        public string Version { get; set; } = "";
        public string ZipUrl { get; set; } = "";
        public string? Sha256Url { get; set; }
        public string? Sha256Hex { get; set; }
    }

    /// <summary>
    /// Windows updater for Calcaion. Releases live in the shared
    /// AION-Industries/calcaion repository under win-v* tags (the Android
    /// app uses plain v* tags), so this updater lists releases and picks
    /// the newest win-* one instead of releases/latest.
    /// </summary>
    public static class UpdateService
    {
        private const string Repo = "AION-Industries/calcaion";
        private const string TagPrefix = "win-v";
        private const string AssetPrefix = "Calcaion-win-";
        private const string AssetSuffix = "-x64.zip";

        private static readonly HttpClient Http = CreateClient();

        private static HttpClient CreateClient()
        {
            var client = new HttpClient();
            client.DefaultRequestHeaders.UserAgent.ParseAdd("Calcaion-Updater/1.0");
            client.DefaultRequestHeaders.Accept.ParseAdd("application/vnd.github+json");
            return client;
        }

        public static async Task<UpdateInfo?> CheckForUpdateAsync(string currentVersion)
        {
            string json = await Http
                .GetStringAsync($"https://api.github.com/repos/{Repo}/releases?per_page=20")
                .ConfigureAwait(false);

            UpdateInfo? info = ParseLatestWinRelease(json, currentVersion);
            if (info == null)
                return null;

            if (!string.IsNullOrEmpty(info.Sha256Url))
            {
                string sidecar = await Http.GetStringAsync(info.Sha256Url).ConfigureAwait(false);
                info.Sha256Hex = FirstToken(sidecar);
            }

            return info;
        }

        /// <summary>
        /// Pure parsing of the releases list: returns the newest win-v*
        /// release when it is newer than <paramref name="currentVersion"/>,
        /// otherwise null. Separated from HTTP so it can be unit-tested.
        /// </summary>
        public static UpdateInfo? ParseLatestWinRelease(string json, string currentVersion)
        {
            using JsonDocument doc = JsonDocument.Parse(json);
            if (doc.RootElement.ValueKind != JsonValueKind.Array)
                return null;

            Version.TryParse(currentVersion, out Version? current);
            current ??= new Version(0, 0);

            foreach (JsonElement release in doc.RootElement.EnumerateArray())
            {
                if (release.TryGetProperty("draft", out JsonElement draft) &&
                    draft.ValueKind == JsonValueKind.True)
                    continue;

                if (!release.TryGetProperty("tag_name", out JsonElement tagEl))
                    continue;

                string tag = tagEl.GetString() ?? "";
                if (!tag.StartsWith(TagPrefix, StringComparison.Ordinal))
                    continue;

                string versionText = tag.Substring(TagPrefix.Length).TrimStart('v');
                if (!Version.TryParse(versionText, out Version? latest))
                    continue;

                if (latest.CompareTo(current) <= 0)
                    return null; // newest win release is not newer than installed

                string zipName = $"{AssetPrefix}{versionText}{AssetSuffix}";
                string? zipUrl = null, shaUrl = null;

                if (release.TryGetProperty("assets", out JsonElement assets) &&
                    assets.ValueKind == JsonValueKind.Array)
                {
                    foreach (JsonElement asset in assets.EnumerateArray())
                    {
                        string name = asset.TryGetProperty("name", out JsonElement n) ? n.GetString() ?? "" : "";
                        string url = asset.TryGetProperty("browser_download_url", out JsonElement u) ? u.GetString() ?? "" : "";

                        if (name == zipName)
                            zipUrl = url;
                        else if (name == zipName + ".sha256")
                            shaUrl = url;
                    }
                }

                if (string.IsNullOrEmpty(zipUrl))
                    return null;

                return new UpdateInfo { Version = versionText, ZipUrl = zipUrl, Sha256Url = shaUrl };
            }

            return null;
        }

        public static async Task<string> DownloadUpdateAsync(UpdateInfo info, IProgress<double>? progress)
        {
            string workDir = Path.Combine(Path.GetTempPath(), "CalcaionUpdate");
            Directory.CreateDirectory(workDir);
            string zipPath = Path.Combine(workDir, "update.zip");
            if (File.Exists(zipPath))
                File.Delete(zipPath);

            using var cts = new CancellationTokenSource(TimeSpan.FromMinutes(15));
            using HttpResponseMessage response = await Http
                .GetAsync(info.ZipUrl, HttpCompletionOption.ResponseHeadersRead, cts.Token)
                .ConfigureAwait(false);
            response.EnsureSuccessStatusCode();

            long total = response.Content.Headers.ContentLength ?? -1;
            await using Stream src = await response.Content.ReadAsStreamAsync(cts.Token).ConfigureAwait(false);
            await using var dst = new FileStream(zipPath, FileMode.CreateNew, FileAccess.Write, FileShare.None);

            byte[] buffer = new byte[81920];
            long done = 0;
            int read;
            while ((read = await src.ReadAsync(buffer, cts.Token).ConfigureAwait(false)) > 0)
            {
                await dst.WriteAsync(buffer.AsMemory(0, read), cts.Token).ConfigureAwait(false);
                done += read;
                if (total > 0)
                    progress?.Report((double)done / total);
            }

            progress?.Report(1.0);
            return zipPath;
        }

        public static bool VerifySha256(string zipPath, UpdateInfo info)
        {
            if (string.IsNullOrEmpty(info.Sha256Hex))
                return true;

            using var sha = SHA256.Create();
            using var fs = File.OpenRead(zipPath);
            byte[] hash = sha.ComputeHash(fs);
            string actual = Convert.ToHexString(hash).ToLowerInvariant();

            return string.Equals(actual, info.Sha256Hex.Trim(), StringComparison.OrdinalIgnoreCase);
        }

        /// <summary>
        /// Extracts the update zip and starts a detached batch file that
        /// copies the new files over the app folder once this process has
        /// exited, then relaunches Calcaion. The caller should exit the
        /// application right after calling this.
        /// </summary>
        public static void ApplyUpdate(string zipPath)
        {
            string workDir = Path.Combine(Path.GetTempPath(), "CalcaionUpdate");
            string extractDir = Path.Combine(workDir, "extract");

            if (Directory.Exists(extractDir))
                Directory.Delete(extractDir, true);
            Directory.CreateDirectory(extractDir);
            ZipFile.ExtractToDirectory(zipPath, extractDir);

            string appDir = AppDomain.CurrentDomain.BaseDirectory;
            string exePath = Path.Combine(appDir, "Calcaion.exe");
            string batPath = Path.Combine(workDir, "apply-update.bat");

            string bat =
                "@echo off\r\n" +
                "timeout /t 2 /nobreak >nul\r\n" +
                $"robocopy \"{extractDir}\" \"{appDir}\" /E /R:3 /W:1 >nul\r\n" +
                $"start \"\" \"{exePath}\"\r\n" +
                "del \"%~f0\"\r\n";
            File.WriteAllText(batPath, bat);

            Process.Start(new ProcessStartInfo
            {
                FileName = batPath,
                UseShellExecute = true,
                WindowStyle = ProcessWindowStyle.Hidden,
                WorkingDirectory = workDir
            });
        }

        private static string? FirstToken(string text)
        {
            if (string.IsNullOrWhiteSpace(text))
                return null;

            string[] parts = text.Trim().Split(new[] { ' ', '\t', '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries);
            return parts.Length > 0 ? parts[0] : null;
        }
    }
}
