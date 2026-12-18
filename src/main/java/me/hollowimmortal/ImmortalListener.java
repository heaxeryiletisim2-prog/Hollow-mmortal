package me.hollowimmortal;

import org.bukkit.EntityEffect;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static me.hollowimmortal.HollowImmortal.EPS;
import static me.hollowimmortal.HollowImmortal.MIN_HEALTH;

public final class ImmortalListener implements Listener {

    private final HollowImmortal plugin;
    private final Set<UUID> pendingPops = new HashSet<>();
    private final EntityEffect totemAnimation = resolveTotemAnimation();

    public ImmortalListener(HollowImmortal plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !plugin.isImmortal(p.getUniqueId())) {
            return;
        }

        double health = p.getHealth();
        double finalDamage = e.getFinalDamage();

        // Can yarım kalbin altına inmeyecekse hiçbir şeye karışma.
        if (health - finalDamage >= MIN_HEALTH - EPS) {
            return;
        }

        boolean holdsTotem = hasTotem(p);

        // Hasarı, canı tam yarım kalpte bırakacak kadar kıs (vuruş efekti/knockback korunur).
        double allowed = Math.max(0.0, health - MIN_HEALTH);
        if (finalDamage > 0) {
            e.setDamage(e.getDamage() * (allowed / finalDamage));
        }
        if (e.getFinalDamage() > allowed + EPS) {
            // Hasar kısılamadıysa iptal et ve canı elle ayarla.
            e.setCancelled(true);
            if (health > MIN_HEALTH) {
                p.setHealth(MIN_HEALTH);
            }
        }

        UUID id = p.getUniqueId();
        if (holdsTotem && pendingPops.add(id)) {
            // Totem elindeyken yarım kalbin altına inecekti -> totem patlar.
            plugin.getServer().getScheduler().runTask(plugin, () -> popTotem(p));
        } else {
            plugin.getServer().getScheduler().runTask(plugin, () -> clamp(p));
        }
    }

    // ------------------------------------------------------------- helpers

    private boolean hasTotem(Player p) {
        PlayerInventory inv = p.getInventory();
        return inv.getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
                || inv.getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING;
    }

    /** Hasar sonrası emniyet: can yarım kalbin altındaysa yarım kalbe çek. */
    private void clamp(Player p) {
        if (p.isOnline() && !p.isDead() && plugin.isImmortal(p.getUniqueId())
                && p.getHealth() < MIN_HEALTH) {
            p.setHealth(MIN_HEALTH);
        }
        if (p.isOnline() && !p.isDead() && plugin.isImmortal(p.getUniqueId())) {
            plugin.applyRegenIfNeeded(p);
        }
    }

    private void popTotem(Player p) {
        pendingPops.remove(p.getUniqueId());
        if (!p.isOnline() || p.isDead() || !plugin.isImmortal(p.getUniqueId())) {
            return;
        }

        PlayerInventory inv = p.getInventory();
        ItemStack main = inv.getItemInMainHand();
        ItemStack off = inv.getItemInOffHand();

        if (main.getType() == Material.TOTEM_OF_UNDYING) {
            inv.setItemInMainHand(shrink(main));
        } else if (off.getType() == Material.TOTEM_OF_UNDYING) {
            inv.setItemInOffHand(shrink(off));
        } else {
            clamp(p); // totem arada elden çıkmış
            return;
        }

        p.setHealth(MIN_HEALTH);

        if (plugin.getConfig().getBoolean("totem.vanilla-effects", true)) {
            for (PotionEffect active : p.getActivePotionEffects()) {
                p.removePotionEffect(active.getType());
            }
            addEffect(p, "regeneration", 900, 1);
            addEffect(p, "absorption", 100, 1);
            addEffect(p, "fire_resistance", 800, 0);
        }

        if (totemAnimation != null) {
            try {
                p.playEffect(totemAnimation);
            } catch (Throwable ignored) {
                // animasyon oynatılamazsa sorun değil
            }
        }

        plugin.applyRegenIfNeeded(p);
    }

    private static ItemStack shrink(ItemStack item) {
        if (item.getAmount() <= 1) {
            return new ItemStack(Material.AIR);
        }
        ItemStack copy = item.clone();
        copy.setAmount(item.getAmount() - 1);
        return copy;
    }

    private static void addEffect(Player p, String name, int ticks, int amp) {
        PotionEffectType type = HollowImmortal.findEffect(name);
        if (type != null) {
            p.addPotionEffect(new PotionEffect(type, ticks, amp));
        }
    }

    /** Totem animasyonunun adı sürümler arasında değişti; ikisini de dene. */
    private static EntityEffect resolveTotemAnimation() {
        for (String name : new String[]{"PROTECTED_FROM_DEATH", "TOTEM_RESURRECT"}) {
            try {
                return EntityEffect.valueOf(name);
            } catch (Throwable ignored) {
                // sıradakini dene
            }
        }
        return null;
    }
}
