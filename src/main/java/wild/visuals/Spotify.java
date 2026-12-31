package wild.visuals;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

// czyta odtwarzacz Spotify przez systemowe sterowanie multimediami Windows, tekst z lrclib.net
public final class Spotify {
    public static volatile String title = "", artist = "", albumArt = "";
    private static volatile long position, updated;
    private static volatile int duration;
    private static volatile boolean playing;
    private static volatile TreeMap<Long, String> lyrics = new TreeMap<>();
    private static Process process;
    private static long lastStart;
    private static int failCount;

    private static final String SCRIPT = """
            [Console]::OutputEncoding = [Text.Encoding]::UTF8
            $ErrorActionPreference = 'SilentlyContinue'
            Add-Type -AssemblyName System.Runtime.WindowsRuntime
            $asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
            function Await($op, $type) {
              $t = $asTask.MakeGenericMethod($type).Invoke($null, @($op))
              $t.Wait(3000) | Out-Null
              if ($t.IsCompleted) { return $t.Result }
              return $null
            }
            $mt = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
            $m = Await ($mt::RequestAsync()) $mt
            if (-not $m) { while ($true) { [Console]::Out.WriteLine(''); Start-Sleep -Milliseconds 1000 } }
            while ($true) {
              $line = ''
              try {
                $s = $m.GetSessions() | Where-Object { $_.SourceAppUserModelId -like '*Spotify*' } | Select-Object -First 1
                if (-not $s) { $s = $m.GetSessions() | Select-Object -First 1 }
                if ($s) {
                  $p = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime])
                  if ($p) {
                    $t = $s.GetTimelineProperties()
                    $pl = $s.GetPlaybackInfo().PlaybackStatus -eq 'Playing'
                    $pos = $t.Position.TotalMilliseconds
                    if ($pl) { $pos += ([DateTimeOffset]::Now - $t.LastUpdatedTime).TotalMilliseconds }
                    $line = "{0}`t{1}`t{2}`t{3}`t{4}" -f ($p.Title -replace '[\\t\\r\\n]', ' '), ($p.Artist -replace '[\\t\\r\\n]', ' '), [long]$pos, [int]$t.EndTime.TotalSeconds, [int]$pl
                  }
                }
              } catch {}
              [Console]::Out.WriteLine($line)
              Start-Sleep -Milliseconds 700
            }
            """;

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(Spotify::stop));
    }

    public static boolean supported() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        return os.contains("win");
    }

    public static void tick() {
        if (!Config.is("spotify")) { stop(); return; }
        if (!supported()) return;
        // restart if process died
        if (process != null && !process.isAlive()) {
            process = null;
            failCount++;
        }
        if (process != null) return;
        if (failCount > 5 && System.currentTimeMillis() - lastStart < 15000) return;
        lastStart = System.currentTimeMillis();
        try {
            String encoded = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
            process = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-EncodedCommand", encoded)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            Process p = process;
            Thread reader = new Thread(() -> {
                try (var in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = in.readLine()) != null) read(line);
                } catch (IOException ignored) {}
                finally { if (process == p) process = null; }
            }, "wild-spotify");
            reader.setDaemon(true);
            reader.start();
        } catch (IOException e) {
            e.printStackTrace();
            process = null;
        }
    }

    private static void stop() {
        if (process != null) {
            process.destroyForcibly();
            process = null;
        }
        title = "";
        artist = "";
    }

    private static void read(String line) {
        if (line == null || line.isBlank()) {
            if (System.currentTimeMillis() - updated > 5000) title = "";
            return;
        }
        String[] f = line.split("\t", -1);
        if (f.length < 5) { return; }
        boolean changed = !f[0].equals(title) || !f[1].equals(artist);
        title = f[0];
        artist = f[1];
        try {
            position = Long.parseLong(f[2]);
            duration = Integer.parseInt(f[3]);
            playing = f[4].equals("1");
        } catch (NumberFormatException e) { return; }
        updated = System.currentTimeMillis();
        failCount = 0;
        if (changed) fetch(title, artist, duration);
    }

    private static void fetch(String track, String by, int seconds) {
        lyrics = new TreeMap<>();
        if (track.isEmpty()) return;
        var request = HttpRequest.newBuilder(URI.create("https://lrclib.net/api/search?track_name=" + URLEncoder.encode(track, StandardCharsets.UTF_8)
                + "&artist_name=" + URLEncoder.encode(by, StandardCharsets.UTF_8))).header("User-Agent", "WildVisuals/4.1").timeout(java.time.Duration.ofSeconds(8)).build();
        HttpClient.newHttpClient().sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
            if (!track.equals(title)) return;
            try {
                String best = null;
                for (JsonElement e : JsonParser.parseString(response.body()).getAsJsonArray()) {
                    var o = e.getAsJsonObject();
                    if (!o.has("syncedLyrics") || o.get("syncedLyrics").isJsonNull()) continue;
                    boolean close = o.has("duration") && Math.abs(o.get("duration").getAsDouble() - seconds) < 3;
                    if (best == null || close) best = o.get("syncedLyrics").getAsString();
                    if (close) break;
                }
                if (best == null) return;
                var map = new TreeMap<Long, String>();
                Matcher m = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)](.*)").matcher(best);
                while (m.find()) map.put((long) (Integer.parseInt(m.group(1)) * 60000 + Double.parseDouble(m.group(2)) * 1000), m.group(3).trim());
                lyrics = map;
            } catch (Exception ignored) {}
        });
    }

    public static long now() {
        return position + (playing ? System.currentTimeMillis() - updated : 0) + (long) (Config.get("lyricsOffset") * 1000);
    }
    public static float progress() { return duration > 0 ? Math.clamp(now() / (duration * 1000f), 0f, 1f) : 0; }

    public static String[] lines(int count) {
        String[] out = new String[count];
        Arrays.fill(out, "");
        var map = lyrics;
        if (map.isEmpty()) { out[count / 2] = "Brak zsynchronizowanego tekstu"; return out; }
        List<Long> keys = new ArrayList<>(map.keySet());
        Long current = map.floorKey(now());
        int index = current == null ? -1 : keys.indexOf(current);
        for (int i = 0; i < count; i++) {
            int k = index + i - count / 2;
            if (k >= 0 && k < keys.size()) out[i] = map.get(keys.get(k));
        }
        return out;
    }
}
