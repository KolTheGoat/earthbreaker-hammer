package com.modforge.earthbreaker;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

public final class EarthbreakerHammerPlugin extends JavaPlugin implements Listener, CommandExecutor {
    private static final long SMASH_COOLDOWN_MS = 5_500;
    private static final double SMASH_RADIUS = 5.25;
    private static final double SMASH_DAMAGE = 11.0;

    private NamespacedKey hammerKey;
    private NamespacedKey recipeKey;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    @Override
    public void onEnable() {
        hammerKey = new NamespacedKey(this, "earthbreaker_hammer");
        recipeKey = new NamespacedKey(this, "earthbreaker_hammer_recipe");

        Bukkit.getPluginManager().registerEvents(this, this);
        registerRecipe();

        if (getCommand("earthbreaker") != null) {
            getCommand("earthbreaker").setExecutor(this);
        }
    }

    @Override
    public void onDisable() {
        cooldowns.clear();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can receive an Earthbreaker Hammer.");
            return true;
        }

        player.getInventory().addItem(createHammer());
        player.sendMessage(ChatColor.GREEN + "Earthbreaker Hammer added to your inventory.");
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Player player = event.getPlayer();
        if (!isEarthbreaker(player.getInventory().getItemInMainHand())) {
            return;
        }

        event.setCancelled(true);
        long now = System.currentTimeMillis();
        long lastSmash = cooldowns.getOrDefault(player.getUniqueId(), 0L);
        long remaining = SMASH_COOLDOWN_MS - (now - lastSmash);

        if (remaining > 0) {
            player.sendActionBar(ChatColor.RED + "Earthbreaker recharging: " + String.format("%.1f", remaining / 1000.0) + "s");
            return;
        }

        cooldowns.put(player.getUniqueId(), now);
        smash(player);
    }

    private void smash(Player player) {
        player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ANVIL_LAND, 1.0f, 0.55f);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_GENERIC_EXPLODE, 0.55f, 0.75f);

        for (int ring = 1; ring <= 4; ring++) {
            double radius = ring * 1.25;
            for (int point = 0; point < 36; point++) {
                double angle = Math.toRadians(point * 10);
                double x = Math.cos(angle) * radius;
                double z = Math.sin(angle) * radius;
                player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation().add(x, 0.12, z), 1, 0.03, 0.02, 0.03, 0.01);
            }
        }

        player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0, 0.4, 0), 90, 2.4, 0.3, 2.4, 0.18);

        for (Entity nearby : player.getNearbyEntities(SMASH_RADIUS, SMASH_RADIUS, SMASH_RADIUS)) {
            if (!(nearby instanceof LivingEntity target) || target.equals(player)) {
                continue;
            }

            double distance = Math.max(1.0, target.getLocation().distance(player.getLocation()));
            double damage = Math.max(4.0, SMASH_DAMAGE - distance);
            target.damage(damage, player);

            Vector knockback = target.getLocation().toVector().subtract(player.getLocation().toVector()).normalize();
            knockback.multiply(1.65).setY(0.55);
            target.setVelocity(knockback);
        }

        player.sendActionBar(ChatColor.GOLD + "Earthbreaker Smash!");
    }

    private void registerRecipe() {
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, createHammer());
        recipe.shape("ONO", " D ", " S ");
        recipe.setIngredient('O', Material.OBSIDIAN);
        recipe.setIngredient('N', Material.NETHERITE_SCRAP);
        recipe.setIngredient('D', Material.DIAMOND_BLOCK);
        recipe.setIngredient('S', Material.STICK);
        Bukkit.addRecipe(recipe);
    }

    private ItemStack createHammer() {
        ItemStack item = new ItemStack(Material.MACE);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "Earthbreaker Hammer");
        meta.setLore(java.util.List.of(
                ChatColor.GRAY + "Right-click to smash the ground.",
                ChatColor.GRAY + "Deals area damage and launches enemies back.",
                ChatColor.DARK_GRAY + "Craftable ModForge weapon"));
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        meta.getPersistentDataContainer().set(hammerKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isEarthbreaker(ItemStack item) {
        if (item == null || item.getType() != Material.MACE || !item.hasItemMeta()) {
            return false;
        }

        Byte marker = item.getItemMeta().getPersistentDataContainer().get(hammerKey, PersistentDataType.BYTE);
        return marker != null && marker == (byte) 1;
    }
}
