package name.modid;

import net.minecraft.client.MinecraftClient;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;

public final class BlacklistScanner {
    private static final Set<String> BLACKLIST = new HashSet<>(Arrays.asList(
            "wurst", "aristois", "sigma", "liquidbounce", "impact", "future", "rusherhack",
            "konas", "phobos", "kami", "salhack", "pyro", "creepy", "lambda", "meteor",
            "inertia", "gamesense", "postman", "thunderhack", "3arthh4ck", "bleachhack",
            "forgehax", "wolfram", "xray", "killaura", "autocrystal",
            "scaffold", "fly", "speed", "bhop", "jesus", "nofall", "criticals", "reach",
            "aimbot", "triggerbot", "esp", "wallhack"
    ));

    // Limit scanning to the game directory and common mod/resource folders inside it
    public static Path getGameDir() {
        MinecraftClient mc = MinecraftClient.getInstance();
        // In Yarn, runDirectory is the game directory
        return mc.runDirectory.toPath();
    }

    public static ScanResult scanGameDir() {
        Path gameDir = getGameDir();
        List<Path> roots = new ArrayList<>();
        roots.add(gameDir.resolve("mods"));
        roots.add(gameDir.resolve("config"));
        roots.add(gameDir.resolve("resourcepacks"));
        roots.add(gameDir.resolve("options.txt"));
        roots.add(gameDir.resolve("logs"));
        roots.add(gameDir.resolve("shaderpacks"));
        roots.add(gameDir.resolve(".fabric"));

        // Explicitly prioritize latest/debug logs and common compressed archives
        Path logsDir = gameDir.resolve("logs");
        roots.add(logsDir.resolve("latest.log"));
        roots.add(logsDir.resolve("debug.log"));
        roots.add(logsDir.resolve("latest.log.gz"));

        Map<String, List<String>> hits = new HashMap<>();
        AtomicInteger filesScanned = new AtomicInteger();
        for (Path root : roots) {
            try {
                if (Files.isRegularFile(root)) {
                    scanFile(root, hits, filesScanned);
                } else if (Files.isDirectory(root)) {
                    try (var stream = Files.walk(root, 3)) {
                        stream.filter(Files::isRegularFile)
                                .forEach(p -> scanFile(p, hits, filesScanned));
                    }
                }
            } catch (IOException ignored) {
            }
        }

        return new ScanResult(hits, filesScanned.get(), gameDir.toString());
    }

    private static void scanFile(Path file, Map<String, List<String>> hits, AtomicInteger filesScanned) {
        filesScanned.incrementAndGet();
        String lowerName = file.getFileName().toString().toLowerCase(Locale.ROOT);
        for (String term : BLACKLIST) {
            if (lowerName.contains(term)) {
                hits.computeIfAbsent(term, k -> new ArrayList<>()).add(file.toString());
            }
        }

        // Only read small-ish text files to avoid heavy IO; skip large binaries
        try {
            long size = Files.size(file);
            if (size > 2_000_000) return; // 2MB cap
            String fileName = file.getFileName().toString().toLowerCase(Locale.ROOT);

            // Special handling for gzip-compressed logs
            if (fileName.endsWith(".log.gz") || fileName.endsWith(".gz")) {
                String lower = readGzipAsStringLowercase(file, 1_500_000);
                if (lower != null) {
                    for (String term : BLACKLIST) {
                        if (lower.contains(term)) {
                            hits.computeIfAbsent(term, k -> new ArrayList<>()).add(file.toString());
                        }
                    }
                }
                return;
            }

            String contentType = Files.probeContentType(file);
            boolean maybeText = contentType == null || contentType.startsWith("text") || fileName.endsWith(".log") || fileName.endsWith(".txt") || fileName.endsWith(".json") || fileName.endsWith(".cfg") || fileName.endsWith(".ini");
            if (!maybeText) return;

            String lower;
            try {
                String content = Files.readString(file, StandardCharsets.UTF_8);
                lower = content.toLowerCase(Locale.ROOT);
            } catch (Exception e) {
                // Fallback for non-UTF8
                byte[] data = Files.readAllBytes(file);
                lower = new String(data, StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT);
            }
            for (String term : BLACKLIST) {
                if (lower.contains(term)) {
                    hits.computeIfAbsent(term, k -> new ArrayList<>()).add(file.toString());
                }
            }
        } catch (IOException ignored) {
        }
    }

    private static String readGzipAsStringLowercase(Path file, int maxBytes) {
        try (GZIPInputStream gzip = new GZIPInputStream(Files.newInputStream(file))) {
            var reader = new java.io.InputStreamReader(gzip, StandardCharsets.UTF_8);
            char[] buf = new char[8192];
            int read;
            int total = 0;
            StringBuilder sb = new StringBuilder(Math.min(maxBytes, 1_000_000));
            while ((read = reader.read(buf)) != -1) {
                if (total + read > maxBytes) {
                    read = Math.max(0, maxBytes - total);
                }
                if (read == 0) break;
                sb.append(buf, 0, read);
                total += read;
                if (total >= maxBytes) break;
            }
            return sb.toString().toLowerCase(Locale.ROOT);
        } catch (IOException e) {
            return null;
        }
    }

    public static final class ScanResult {
        public final Map<String, List<String>> hits;
        public final int filesScanned;
        public final String gameDir;

        public ScanResult(Map<String, List<String>> hits, int filesScanned, String gameDir) {
            this.hits = hits;
            this.filesScanned = filesScanned;
            this.gameDir = gameDir;
        }

        public boolean hasDetections() {
            return !hits.isEmpty();
        }

        public String toJson() {
            // Minimal JSON without external deps
            StringBuilder sb = new StringBuilder();
            sb.append('{');
            sb.append("\"gameDir\":\"").append(escape(gameDir)).append("\",");
            sb.append("\"filesScanned\":").append(filesScanned).append(',');
            sb.append("\"detections\":{");
            boolean firstTerm = true;
            for (Map.Entry<String, List<String>> e : hits.entrySet()) {
                if (!firstTerm) sb.append(',');
                firstTerm = false;
                sb.append('"').append(escape(e.getKey())).append('"').append(':');
                sb.append('[');
                boolean firstPath = true;
                for (String p : e.getValue()) {
                    if (!firstPath) sb.append(',');
                    firstPath = false;
                    sb.append('"').append(escape(p)).append('"');
                }
                sb.append(']');
            }
            sb.append('}');
            sb.append('}');
            return sb.toString();
        }

        private static String escape(String s) {
            return s.replace("\\", "\\\\").replace("\"", "\\\"");
        }
    }
}