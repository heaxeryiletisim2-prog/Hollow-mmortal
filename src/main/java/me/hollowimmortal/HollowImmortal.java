package me.hollowimmortal;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

public final class HollowImmortal extends JavaPlugin implements TabExecutor {

    /** Yarım kalp = 1.0 can. */
    public static final double MIN_HEALTH = 1.0;
    public static final double EPS = 1.0E-4;

    private final Set<UUID> immortals = new HashSet<>();
    private File dataFile;
    private PotionEffectType regenType;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        dataFile = new File(getDataFolder(), "data.yml");
        regenType = findEffect("regeneration");
        loadData();

        getServer().getPluginManager().registerEvents(new ImmortalListener(this), this);

        var cmd = getCommand("immortal");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }

        // Yarım kalpteki ölümsüz oyunculara Yenilenme ver (0.25 sn'de bir kontrol)
        getServer().getScheduler().runTaskTimer(this, () -> {
            for (UUID id : immortals) {
                Player p = Bukkit.getPlayer(id);
                if (p != null && p.isOnline() && !p.isDead()) {
                    applyRegenIfNeeded(p);
                }
            }
        }, 5L, 5L);
    }

    @Override
    public void onDisable() {
        saveData();
    }

    // ------------------------------------------------------------------ API

    public boolean isImmortal(UUID id) {
        return immortals.contains(id);
    }

    /** Yarım kalpteyse ve Yenilenme efekti yoksa kısa süreli Yenilenme verir. */
    public void applyRegenIfNeeded(Player p) {
        if (p.getHealth() > MIN_HEALTH + EPS || regenType == null) {
            return;
        }
        if (p.hasPotionEffect(regenType)) {
            return; // süresi bitene kadar dokunma ki can yenilensin
        }
        int ticks = Math.max(1, getConfig().getInt("regeneration.duration-seconds", 3)) * 20;
        int amp = Math.max(0, getConfig().getInt("regeneration.amplifier", 0));
        p.addPotionEffect(new PotionEffect(regenType, ticks, amp, false, true, true));
    }

    public Component msg(String key, String player) {
        String prefix = getConfig().getString("messages.prefix", "");
        String text = getConfig().getString("messages." + key, key);
        if (player != null) {
            text = text.replace("%player%", player);
        }
        return LegacyComponentSerializer.legacyAmpersand().deserialize(prefix + text);
    }

    @SuppressWarnings("deprecation")
    public static PotionEffectType findEffect(String name) {
        try {
            PotionEffectType t = PotionEffectType.getByKey(NamespacedKey.minecraft(name));
            if (t != null) {
                return t;
            }
        } catch (Throwable ignored) {
            // sürüm farkı olursa aşağıdaki yönteme düş
        }
        try {
            return PotionEffectType.getByName(name.toUpperCase(Locale.ROOT));
        } catch (Throwable ignored) {
            return null;
        }
    }

    // -------------------------------------------------------------- command

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("hollowimmortal.use")) {
            sender.sendMessage(msg("no-permission", null));
            return true;
        }

        Player target;
        if (args.length == 0) {
            if (sender instanceof Player self) {
                target = self;
            } else {
                sender.sendMessage(msg("usage", null));
                return true;
            }
        } else {
            target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                sender.sendMessage(msg("player-not-found", null));
                return true;
            }
        }

        UUID id = target.getUniqueId();
        boolean nowImmortal;
        if (immortals.remove(id)) {
            nowImmortal = false;
        } else {
            immortals.add(id);
            nowImmortal = true;
        }
        saveData();

        sender.sendMessage(msg(nowImmortal ? "enabled" : "disabled", target.getName()));
        if (!sender.equals(target)) {
            target.sendMessage(msg(nowImmortal ? "you-enabled" : "you-disabled", target.getName()));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    out.add(p.getName());
                }
            }
        }
        return out;
    }

    // ----------------------------------------------------------------- data

    private void loadData() {
        immortals.clear();
        if (!dataFile.exists()) {
            return;
        }
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(dataFile);
        for (String s : yml.getStringList("immortals")) {
            try {
                immortals.add(UUID.fromString(s));
            } catch (IllegalArgumentException ignored) {
                // bozuk satırı atla
            }
        }
    }

    private void saveData() {
        YamlConfiguration yml = new YamlConfiguration();
        List<String> list = new ArrayList<>();
        for (UUID id : immortals) {
            list.add(id.toString());
        }
        yml.set("immortals", list);
        try {
            getDataFolder().mkdirs();
            yml.save(dataFile);
        } catch (IOException e) {
            getLogger().warning("data.yml kaydedilemedi: " + e.getMessage());
        }
    }
}
