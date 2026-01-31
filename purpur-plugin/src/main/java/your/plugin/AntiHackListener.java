package your.plugin;

import com.google.common.io.ByteArrayDataInput;
import com.google.common.io.ByteStreams;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.nio.charset.StandardCharsets;

public final class AntiHackListener extends JavaPlugin implements PluginMessageListener {
    @Override
    public void onEnable() {
        getServer().getMessenger().registerIncomingPluginChannel(this, "sts_antihack:report", this);
        getServer().getMessenger().registerOutgoingPluginChannel(this, "sts_antihack:report");
        getLogger().info("AntiHack listener enabled");
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!"sts_antihack:report".equals(channel)) return;
        try {
            ByteArrayDataInput in = ByteStreams.newDataInput(message);
            // Read VarInt length
            int len = readVarInt(in);
            byte[] data = new byte[len];
            in.readFully(data);
            String json = new String(data, StandardCharsets.UTF_8);

            getLogger().warning("[AntiHack] " + player.getName() + " report: " + json);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.isOp()) {
                    p.sendMessage(ChatColor.RED + "[AntiHack] " + player.getName() + " " + json);
                }
            }
        } catch (Exception e) {
            getLogger().severe("Failed to parse AntiHack report: " + e.getMessage());
        }
    }

    private int readVarInt(ByteArrayDataInput in) {
        int numRead = 0, result = 0;
        byte read;
        do {
            read = in.readByte();
            int value = (read & 0x7F);
            result |= (value << (7 * numRead));
            numRead++;
            if (numRead > 5) throw new RuntimeException("VarInt too big");
        } while ((read & 0x80) == 0x80);
        return result;
    }
}