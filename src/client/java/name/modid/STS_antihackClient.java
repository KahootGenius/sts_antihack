package name.modid;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import name.modid.network.ReportPayload;

public class STS_antihackClient implements ClientModInitializer {

    private static volatile BlacklistScanner.ScanResult lastScanResult;

    @Override
    public void onInitializeClient() {
        // Run blacklist scan asynchronously to avoid blocking the client thread
        new Thread(() -> {
            try {
                lastScanResult = BlacklistScanner.scanGameDir();
            } catch (Throwable ignored) {
            }
        }, "STS-AntiHack-Scanner").start();

        // When joining a server, send report if any detections were found
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (client.isIntegratedServerRunning()) return; // Skip singleplayer

            BlacklistScanner.ScanResult result = lastScanResult;
            if (result != null && result.hasDetections()) {
                String summary = buildSummaryMessage(result);
                // Chat fallback notification (English)
                try {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    if (mc.getNetworkHandler() != null) {
                        mc.getNetworkHandler().sendChatMessage(summary);
                    }
                } catch (Throwable ignored) {
                }

                // Removed local client-side testing prompt

                // Register payload type (once) and send detailed JSON report
                try {
                    ReportPayload.registerClient();
                    ClientPlayNetworking.send(new ReportPayload(result.toJson()));
                } catch (Throwable ignored) {
                }
            }
        });
    }

    private String buildSummaryMessage(BlacklistScanner.ScanResult result) {
        int termCount = result.hits.size();
        StringBuilder terms = new StringBuilder();
        int shown = 0;
        for (String t : result.hits.keySet()) {
            if (shown > 0) terms.append(", ");
            terms.append(t);
            shown++;
            if (shown >= 6) { // cap list length in chat
                terms.append(", ...");
                break;
            }
        }
        return "[AntiHack] Potential hacks detected (" + termCount + ") terms: " + terms +
                " | Files scanned: " + result.filesScanned +
                " | A detailed report was sent via plugin channel (sts_antihack:report).";
    }
}