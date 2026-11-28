package relish.relishTravel.config;

import org.bukkit.configuration.file.FileConfiguration;
import relish.relishTravel.RelishTravel;

import java.util.List;

public class ConfigManager {
    
    private final RelishTravel plugin;
    private FileConfiguration config;
    private final ConfigUpdater updater;
    private java.util.Map<String, Integer> boostPermissionLimitsCache;
    private String cachedChargeTrigger;
    private String cachedBoostTrigger;
    private boolean legacySneakJumpTrigger;
    
    public ConfigManager(RelishTravel plugin) {
        this.plugin = plugin;
        this.updater = new ConfigUpdater(plugin);
    }
    
    public void loadConfig() {
        updater.updateConfig();
        plugin.reloadConfig();
        this.config = plugin.getConfig();
        this.boostPermissionLimitsCache = null;
        this.cachedChargeTrigger = computeChargeTrigger();
        this.cachedBoostTrigger = computeBoostTrigger();
        this.legacySneakJumpTrigger = config.isString("charge.trigger")
                && "SNEAK_JUMP".equalsIgnoreCase(config.getString("charge.trigger", "").trim());
    }
    
    public FileConfiguration getConfig() {
        return config;
    }
    
    public boolean isEnabled() {
        return true;
    }
    
    public boolean isDebugMode() {
        return config != null && config.getBoolean("debug", false);
    }
    
    public double getChargeMaxTime() {
        return config.getDouble("charge.max-time", 2.5);
    }
    
    public boolean isCancelOnMove() {
        return config.getBoolean("charge.cancel-on-move", true);
    }

    /**
     * Returns the charge trigger mode.
     * Valid values: SNEAK, SNEAK_JUMP, JUMP_SNEAK
     * All modes release/launch on sneak release.
     */
    public String getChargeTrigger() {
        return cachedChargeTrigger != null ? cachedChargeTrigger : computeChargeTrigger();
    }

    private String computeChargeTrigger() {
        // New single-key format
        if (config.contains("charge.trigger") && config.isString("charge.trigger")) {
            String val = config.getString("charge.trigger", "SNEAK_JUMP");
            if (val != null) {
                String upper = val.trim().toUpperCase();
                if (upper.equals("SNEAK") || upper.equals("SNEAK_JUMP") || upper.equals("JUMP_SNEAK")) {
                    return upper;
                }
            }
        }

        // Legacy: charge.trigger.first/second
        if (config.contains("charge.trigger.first")) {
            String first = config.getString("charge.trigger.first", "SNEAK").trim().toUpperCase();
            String second = config.getString("charge.trigger.second", "JUMP").trim().toUpperCase();
            if (first.equals("SNEAK") && second.equals("NONE")) return "SNEAK";
            if (first.equals("SNEAK") && second.equals("JUMP")) return "SNEAK_JUMP";
            if (first.equals("JUMP") && second.equals("SNEAK")) return "JUMP_SNEAK";
            return "SNEAK_JUMP";
        }

        return "SNEAK_JUMP";
    }

    public String getChargeTriggerFirst() {
        String t = getChargeTrigger();
        if (t.equals("JUMP_SNEAK")) return "JUMP";
        return "SNEAK";
    }

    public String getChargeTriggerSecond() {
        String t = getChargeTrigger();
        if (t.equals("SNEAK")) return "NONE";
        return "JUMP";
    }
    
    public double getMinPower() {
        return config.getDouble("launch.min-power", 0.6);
    }
    
    public double getMaxPower() {
        return config.getDouble("launch.max-power", 1.4);
    }
    
    public double getForwardMomentum() {
        return config.getDouble("launch.forward-momentum", 0.3);
    }
    
    public double getVerticalBoost() {
        return config.getDouble("launch.vertical-boost", 1.5);
    }
    
    public int getCooldownSeconds() {
        return config.getInt("launch.cooldown-seconds", 5);
    }
    
    public boolean isAutoGlideEnabled() {
        return config.getBoolean("launch.auto-glide", true);
    }
    
    public double getForwardBoostSpeed() {
        return config.getDouble("launch.forward-boost-speed", 0.5);
    }
    
    public boolean isRightClickBoostEnabled() {
        return config.getBoolean("launch.boost.enabled", true);
    }

    public boolean isBoostSoundEnabled() {
        return config.getBoolean("launch.boost.sound-enabled", true);
    }
    
    public String getBoostTrigger() {
        return cachedBoostTrigger != null ? cachedBoostTrigger : computeBoostTrigger();
    }

    private String computeBoostTrigger() {
        String val = config.getString("launch.boost.trigger", "SNEAK");
        if (val == null) return "SNEAK";
        String upper = val.trim().toUpperCase();
        if (upper.equals("SNEAK") || upper.equals("LEFT_CLICK") || upper.equals("RIGHT_CLICK")) {
            return upper;
        }
        return "SNEAK";
    }

    /**
     * True when the raw config uses the literal "SNEAK_JUMP" trigger string
     * (pre-v5 migration check). Cached at loadConfig time.
     */
    public boolean isLegacySneakJumpTrigger() {
        return legacySneakJumpTrigger;
    }

    public double getRightClickBoostSpeed() {
        return config.getDouble("launch.boost.speed", 0.8);
    }
    
    public int getRightClickBoostCooldown() {
        return config.getInt("launch.boost.cooldown-seconds", 3);
    }
    
    public int getMaxBoostsPerGlide() {
        return config.getInt("launch.boost.default-limit", 3);
    }
    
    public java.util.Map<String, Integer> getBoostPermissionLimits() {
        if (boostPermissionLimitsCache != null) {
            return boostPermissionLimitsCache;
        }
        java.util.Map<String, Integer> limits = new java.util.HashMap<>();
        org.bukkit.configuration.ConfigurationSection section = config.getConfigurationSection("launch.boost.permission-limits");
        if (section == null) {
            boostPermissionLimitsCache = limits;
            return limits;
        }

        // Bukkit treats dots in YAML keys as path separators, so a key like
        // "relishtravel.boost.vip-plus" may be loaded as nested sections.
        // Flatten the tree back into permission nodes.
        flattenPermissionLimits(section, "", limits);
        boostPermissionLimitsCache = limits;
        return limits;
    }

    private void flattenPermissionLimits(org.bukkit.configuration.ConfigurationSection section,
                                         String prefix,
                                         java.util.Map<String, Integer> out) {
        for (String key : section.getKeys(false)) {
            Object value = section.get(key);
            String fullKey = prefix.isEmpty() ? key : prefix + "." + key;

            if (value instanceof org.bukkit.configuration.ConfigurationSection nested) {
                flattenPermissionLimits(nested, fullKey, out);
                continue;
            }

            if (value instanceof Number number) {
                out.put(fullKey, number.intValue());
            }
        }
    }
    
    public boolean requireEmptyHandForBoost() {
        return config.getBoolean("launch.boost.require-empty-hand", false);
    }
    
    public boolean isAllowBoostForNormalElytra() {
        return config.getBoolean("launch.boost.allow-for-normal-elytra", true);
    }
    
    public boolean isAllowVirtual() {
        return config.getBoolean("elytra.allow-virtual", true);
    }
    
    public boolean isPreventKineticDamage() {
        return config.getBoolean("elytra.prevent-kinetic-damage", true);
    }
    
    public boolean isPreventFallDamage() {
        return config.getBoolean("elytra.prevent-fall-damage", true);
    }
    
    public boolean isVirtualElytraVisible() {
        return true;
    }
    
    public boolean isAutoEquipFromInventory() {
        return config.getBoolean("elytra.auto-equip-from-inventory", true);
    }

    public boolean isAutoSwapChestplate() {
        return config.getBoolean("elytra.auto-swap-chestplate", false);
    }
    
    public List<String> getDisabledWorlds() {
        return config.getStringList("worlds.disabled-worlds");
    }
    
    public boolean isActionBarEnabled() {
        String mode = getHudMode();
        if (mode == null) {
            return true;
        }
        String m = mode.trim().toUpperCase();
        return m.equals("ACTION_BAR");
    }
    
    public boolean isSpeedDisplayEnabled() {
        return config.getBoolean("effects.speed-display", true);
    }
    
    public boolean isBoostDisplayEnabled() {
        return config.getBoolean("effects.boost-display", true);
    }

    public String getHudMode() {
        return config.getString("effects.hud.mode", "ACTION_BAR");
    }

    private String getHudModeNormalized() {
        String raw = getHudMode();
        if (raw == null) {
            return "ACTION_BAR";
        }
        String upper = raw.trim().toUpperCase();
        // Backwards compatibility
        if (upper.equals("BOTH") || upper.equals("ALL")) {
            return "ACTION_BAR";
        }
        return upper;
    }

    public String getBossBarColor() {
        return config.getString("effects.hud.bossbar.color", "BLUE");
    }

    public String getBossBarOverlay() {
        return config.getString("effects.hud.bossbar.overlay", "PROGRESS");
    }

    public int getSpeedUpdateTicks() {
        return config.getInt("effects.action-bar-update-ticks", 4);
    }
    
    public int getActionBarUpdateTicks() {
        return config.getInt("effects.action-bar-update-ticks", 4);
    }
    
    public boolean isSoundsEnabled() {
        // Deprecated: global sounds toggle removed. Keep method for compatibility; treat as "enabled".
        return true;
    }

    public boolean isChargeSoundEnabled() {
        return config.getBoolean("effects.charge-sound.enabled", true);
    }
    
    public String getSoundType() {
        // Charging sound type (legacy: effects.sound-type)
        if (config.contains("effects.charge-sound.type")) {
            return config.getString("effects.charge-sound.type", "BLOCK_BEACON_ACTIVATE");
        }
        return config.getString("effects.sound-type", "BLOCK_BEACON_ACTIVATE");
    }
    
    public float getSoundVolume() {
        // Charging sound volume (legacy: effects.sound-volume)
        if (config.contains("effects.charge-sound.volume")) {
            return (float) config.getDouble("effects.charge-sound.volume", 0.5);
        }
        return (float) config.getDouble("effects.sound-volume", 0.5);
    }
    
    public float getSoundPitchMin() {
        // Charging sound pitch min (legacy: effects.sound-pitch-min)
        if (config.contains("effects.charge-sound.pitch-min")) {
            return (float) config.getDouble("effects.charge-sound.pitch-min", 0.5);
        }
        return (float) config.getDouble("effects.sound-pitch-min", 0.5);
    }
    
    public float getSoundPitchMax() {
        // Charging sound pitch max (legacy: effects.sound-pitch-max)
        if (config.contains("effects.charge-sound.pitch-max")) {
            return (float) config.getDouble("effects.charge-sound.pitch-max", 2.0);
        }
        return (float) config.getDouble("effects.sound-pitch-max", 2.0);
    }

    public boolean isForwardBoostSoundEnabled() {
        return config.getBoolean("launch.forward-boost-sound-enabled", true);
    }

    public boolean isAutoGlideEquipSoundEnabled() {
        return config.getBoolean("launch.auto-glide-equip-sound-enabled", true);
    }
    
    public boolean isParticlesEnabled() {
        return config.getBoolean("effects.particles", true);
    }
    
    public String getParticleType() {
        return config.getString("effects.particle-type", "ELECTRIC_SPARK");
    }
    
    public int getParticleCount() {
        return config.getInt("effects.particle-count", 5);
    }
    
    public double getParticleRadiusMin() {
        return config.getDouble("effects.particle-radius-min", 0.5);
    }
    
    public double getParticleRadiusMax() {
        return config.getDouble("effects.particle-radius-max", 1.0);
    }
    
    public boolean isLaunchSoundEnabled() {
        return config.getBoolean("effects.launch-sound-enabled", true);
    }
    
    public float getLaunchSoundVolume() {
        return (float) config.getDouble("effects.launch-sound-volume", 1.0);
    }
    
    public float getLaunchSoundPitch() {
        return (float) config.getDouble("effects.launch-sound-pitch", 1.5);
    }
    
    public double getMaxHorizontalVelocity() {
        return config.getDouble("velocity.max-horizontal", 3.0);
    }
    
    public double getMaxVerticalVelocity() {
        return config.getDouble("velocity.max-vertical", 2.0);
    }
    
    public int getGlideHeightThreshold() {
        return config.getInt("safety.glide-height-threshold", 5);
    }
    
    public boolean isBlockVanillaAchievements() {
        return config.getBoolean("achievements.block-vanilla-achievements", true);
    }
    
    public boolean isGrantRelishAchievement() {
        return config.getBoolean("achievements.grant-relish-achievement", true);
    }
    
    public String getCustomAchievementTitle() {
        return config.getString("achievements.custom-achievement.title", "Sky Traveler");
    }
    
    public String getCustomAchievementDescription() {
        return config.getString("achievements.custom-achievement.description", "Soar through the skies with RelishTravel. Sneak while gliding to boost!");
    }
    
    public String getLanguage() {
        return config.getString("language", "en");
    }
}
