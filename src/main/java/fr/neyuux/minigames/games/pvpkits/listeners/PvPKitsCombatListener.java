package fr.neyuux.minigames.games.pvpkits.listeners;

import fr.neyuux.minigames.GameListener;
import fr.neyuux.minigames.GamePlayer;
import fr.neyuux.minigames.Plugin;
import fr.neyuux.minigames.games.pvpkits.PKPlayer;
import fr.neyuux.minigames.games.pvpkits.PvPKits;
import fr.neyuux.minigames.games.pvpkits.PvPKitsGame;
import fr.neyuux.minigames.games.pvpkits.kits.KitType;
import fr.neyuux.minigames.games.pvpkits.kits.impl.LoupGarouKit;
import fr.neyuux.minigames.games.pvpkits.kits.impl.MilitaireKit;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import javax.annotation.Nullable;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Optional;
import java.util.UUID;

/**
 * Gère l'ensemble des combats, passifs de dégâts, immunités, infections LG
 * et l'attribution fiable des éliminations pendant la phase {@code COMBAT}.
 */
public class PvPKitsCombatListener extends GameListener {

    private static final double LAST_HIT_TIMEOUT_SECONDS = 10.0;

    private final PvPKits pvpkits;

    public PvPKitsCombatListener(PvPKits pvpkits) {
        this.pvpkits = pvpkits;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        PvPKitsGame game = pvpkits.getCurrentGame();
        if (game == null || !game.isCombatPhase()) return;

        Entity victimEntity = event.getEntity();
        Entity damager = event.getDamager();

        if (!(victimEntity instanceof Player)) return;
        Player victimPlayer = (Player) victimEntity;
        PKPlayer victim = game.getPKPlayer(victimPlayer.getUniqueId());
        if (victim == null || !victim.isAliveInGame()) {
            event.setCancelled(true);
            return;
        }

        if (damager instanceof Arrow) {
            handleArrowHit(event, game, victim, victimPlayer, (Arrow) damager);
        } else if (damager instanceof Player) {
            handleMeleeHit(event, game, victim, victimPlayer, (Player) damager);
        } else if (damager instanceof TNTPrimed) {
            handleTntHit(event, game, victim, victimPlayer, (TNTPrimed) damager);
        } else if (damager instanceof ThrownPotion) {
            handlePotionHit(event, game, victim, victimPlayer, (ThrownPotion) damager);
        } else if (damager instanceof Zombie) {
            handleZombieHit(event, game, victim, victimPlayer, (Zombie) damager);
        } else {
            event.setCancelled(true);
        }
    }

    private void handleArrowHit(EntityDamageByEntityEvent event, PvPKitsGame game, PKPlayer victim, Player victimPlayer, Arrow arrow) {
        if (!(arrow.getShooter() instanceof Player)) return;
        Player shooterPlayer = (Player) arrow.getShooter();
        PKPlayer shooter = game.getPKPlayer(shooterPlayer.getUniqueId());
        if (shooter == null) return;

        if (victim.isSameTeam(shooter)) {
            event.setCancelled(true);
            return;
        }

        double finalDamage = event.getFinalDamage();
        victim.recordDamager(shooter.getPlayerUuid(), "flèche");
        shooter.addDamageDealt(finalDamage);

        if (shooter.getActiveKit() instanceof MilitaireKit && ((MilitaireKit) shooter.getActiveKit()).isArrowRainActive()) {
            extendSpeedTwo(shooterPlayer, 5);
        }

        NumberFormat format = NumberFormat.getInstance();
        format.setRoundingMode(RoundingMode.DOWN);
        format.setMaximumFractionDigits(1);
        double remainingHearts = Math.max(0.0, (victimPlayer.getHealth() - finalDamage) / 2.0);
        shooterPlayer.sendMessage(Plugin.getPrefix() + victimPlayer.getDisplayName()
                + " §cest maintenant à §4§l" + format.format(remainingHearts) + " \u2764");

        if (victimPlayer.getHealth() <= finalDamage) {
            if (!tryInfect(game, shooter, victim)) {
                event.setDamage(0.0);
                event.setCancelled(true);
                game.eliminate(victim, shooter, Plugin.getPrefix() + victimPlayer.getDisplayName()
                        + " §cs'est fait tuer par la flèche de " + shooterPlayer.getDisplayName() + "§c.");
            } else {
                event.setDamage(0.0);
                event.setCancelled(true);
            }
        }
    }

    private void handleMeleeHit(EntityDamageByEntityEvent event, PvPKitsGame game, PKPlayer victim, Player victimPlayer, Player attackerPlayer) {
        PKPlayer attacker = game.getPKPlayer(attackerPlayer.getUniqueId());
        if (attacker == null || !attacker.isAliveInGame()) {
            event.setCancelled(true);
            return;
        }
        if (victim.isSameTeam(attacker)) {
            event.setCancelled(true);
            return;
        }

        if (victim.getActiveKit() instanceof MilitaireKit && ((MilitaireKit) victim.getActiveKit()).isBowSpamActive()) {
            event.setCancelled(true);
            return;
        }
        if (attacker.getActiveKit() instanceof MilitaireKit && ((MilitaireKit) attacker.getActiveKit()).isBowSpamActive()) {
            event.setDamage(event.getDamage() / 4.0);
        }

        if (victim.getActiveKit() instanceof LoupGarouKit && attacker.getActiveKit() instanceof LoupGarouKit) {
            LoupGarouKit victimLg = (LoupGarouKit) victim.getActiveKit();
            if (victimLg.isAmnesiacActive()) {
                victimPlayer.addPotionEffect(new PotionEffect(PotionEffectType.INCREASE_DAMAGE, 20 * 3, 1), true);
            }
        }

        if (attacker.getActiveKit() instanceof LoupGarouKit) {
            LoupGarouKit attackerLg = (LoupGarouKit) attacker.getActiveKit();
            attackerLg.reveal(attackerPlayer, true);
            if (attackerLg.isGmlActive()) {
                double heal = event.getFinalDamage() / 10.0;
                attackerPlayer.setHealth(Math.min(attackerPlayer.getMaxHealth(), attackerPlayer.getHealth() + heal));
            }
        }

        double finalDamage = event.getFinalDamage();
        victim.recordDamager(attacker.getPlayerUuid(), "coup");
        attacker.addDamageDealt(finalDamage);

        if (victimPlayer.getHealth() <= finalDamage) {
            if (!tryInfect(game, attacker, victim)) {
                event.setDamage(0.0);
                event.setCancelled(true);
                game.eliminate(victim, attacker, Plugin.getPrefix() + victimPlayer.getDisplayName()
                        + " §ca été éliminé par " + attackerPlayer.getDisplayName() + "§c.");
            } else {
                event.setDamage(0.0);
                event.setCancelled(true);
            }
        }
    }

    private void handleTntHit(EntityDamageByEntityEvent event, PvPKitsGame game, PKPlayer victim, Player victimPlayer, TNTPrimed tnt) {
        PKPlayer owner = null;
        if (tnt.getSource() instanceof Player) {
            owner = game.getPKPlayer(tnt.getSource().getUniqueId());
        } else {
            owner = game.findTntOwner(tnt);
        }

        if (owner != null) {
            if (victim.isSameTeam(owner) && !victim.equals(owner)) {
                event.setCancelled(true);
                return;
            }
            if (!victim.equals(owner)) {
                victim.recordDamager(owner.getPlayerUuid(), "explosion de TNT");
                owner.addDamageDealt(event.getFinalDamage());
            }
        }

        if (victimPlayer.getHealth() <= event.getFinalDamage()) {
            event.setDamage(0.0);
            event.setCancelled(true);
            String msg;
            if (owner != null && owner.getPlayer() != null && !owner.equals(victim)) {
                msg = Plugin.getPrefix() + victimPlayer.getDisplayName()
                        + " §ca été pulvérisé par la TNT de " + owner.getPlayer().getDisplayName() + "§c.";
            } else {
                msg = Plugin.getPrefix() + victimPlayer.getDisplayName() + " §ca explosé !";
            }
            game.eliminate(victim, (owner != null && !owner.equals(victim)) ? owner : null, msg);
        }
    }

    private void handlePotionHit(EntityDamageByEntityEvent event, PvPKitsGame game, PKPlayer victim, Player victimPlayer, ThrownPotion potion) {
        if (victim.isKit(KitType.SORCIERE)) {
            for (PotionEffect effect : potion.getEffects()) {
                if (effect.getType().equals(PotionEffectType.HARM)) {
                    event.setCancelled(true);
                    victimPlayer.setHealth(Math.min(victimPlayer.getMaxHealth(), victimPlayer.getHealth() + event.getFinalDamage()));
                    return;
                }
            }
        }

        PKPlayer shooter = (potion.getShooter() instanceof Player)
                ? game.getPKPlayer(((Player) potion.getShooter()).getUniqueId())
                : null;
        if (shooter != null && victim.isSameTeam(shooter)) {
            event.setCancelled(true);
            return;
        }
        if (shooter != null) {
            victim.recordDamager(shooter.getPlayerUuid(), "potion");
            shooter.addDamageDealt(event.getFinalDamage());
        }

        if (victimPlayer.getHealth() <= event.getFinalDamage()) {
            event.setDamage(0.0);
            event.setCancelled(true);
            String msg = (shooter != null && shooter.getPlayer() != null)
                    ? Plugin.getPrefix() + victimPlayer.getDisplayName() + " §cs'est fait potté par " + shooter.getPlayer().getDisplayName() + "§c."
                    : Plugin.getPrefix() + victimPlayer.getDisplayName() + " §cest mort d'une potion.";
            game.eliminate(victim, shooter, msg);
        }
    }

    private void handleZombieHit(EntityDamageByEntityEvent event, PvPKitsGame game, PKPlayer victim, Player victimPlayer, Zombie zombie) {
        PKPlayer owner = game.findZombieOwner(zombie);
        if (owner != null && (victim.equals(owner) || victim.isSameTeam(owner))) {
            event.setCancelled(true);
            return;
        }

        String context = (zombie.getCustomName() != null && zombie.getCustomName().contains("Gilet Jaune"))
                ? "Gilet Jaune"
                : "CRS";
        if (owner != null) {
            victim.recordDamager(owner.getPlayerUuid(), context);
            owner.addDamageDealt(event.getFinalDamage());
        }

        if (victimPlayer.getHealth() <= event.getFinalDamage()) {
            event.setDamage(0.0);
            event.setCancelled(true);
            String ownerName = (owner != null && owner.getPlayer() != null) ? owner.getPlayer().getDisplayName() : "Macron";
            String msg = context.equals("Gilet Jaune")
                    ? Plugin.getPrefix() + victimPlayer.getDisplayName() + " §ca été réformé par les §eGilets Jaunes §cde " + ownerName + "§c."
                    : Plugin.getPrefix() + victimPlayer.getDisplayName() + " §ca été emmené au poste par les §9CRS §cde " + ownerName + "§c.";
            game.eliminate(victim, owner, msg);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEnvironmentalDamage(EntityDamageEvent event) {
        PvPKitsGame game = pvpkits.getCurrentGame();
        if (game == null || !game.isCombatPhase()) return;

        Entity entity = event.getEntity();
        if (entity instanceof Zombie) {
            PKPlayer macron = game.findZombieOwner((Zombie) entity);
            if (macron != null && macron.isAliveInGame() && macron.getPlayer() != null) {
                Player mp = macron.getPlayer();
                mp.setHealth(Math.min(mp.getMaxHealth(), mp.getHealth() + event.getFinalDamage()));
            }
            return;
        }

        if (!(entity instanceof Player)) return;
        Player victimPlayer = (Player) entity;
        PKPlayer victim = game.getPKPlayer(victimPlayer.getUniqueId());
        if (victim == null || !victim.isAliveInGame()) {
            event.setCancelled(true);
            return;
        }

        if (victim.getActiveKit() != null) {
            victim.getActiveKit().onTakeDamage(event);
            if (event.isCancelled()) {
                return;
            }
        }

        // Les dégâts directs par entité sont déjà traités dans onDamageByEntity
        if (event instanceof EntityDamageByEntityEvent) {
            return;
        }

        double finalDamage = event.getFinalDamage();
        if (victimPlayer.getHealth() > finalDamage) {
            return;
        }

        event.setDamage(0.0);
        event.setCancelled(true);

        Optional<GamePlayer.DamageRecord> lastHit = victim.getLastDamageRecord(LAST_HIT_TIMEOUT_SECONDS);
        UUID killerUuid = lastHit.map(GamePlayer.DamageRecord::getDamagerUuid).orElse(null);
        PKPlayer killer = (killerUuid != null) ? game.getPKPlayer(killerUuid) : null;
        String killerName = (killer != null && killer.getPlayer() != null) ? killer.getPlayer().getDisplayName() : null;
        String ctx = lastHit.map(GamePlayer.DamageRecord::getContext).orElse(null);

        String deathMessage = buildEnvironmentalDeathMessage(victimPlayer.getDisplayName(), event.getCause(), killerName, ctx);
        game.eliminate(victim, killer, deathMessage);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAllahuPassiveHeal(EntityDamageEvent event) {
        PvPKitsGame game = pvpkits.getCurrentGame();
        if (game == null || !game.isCombatPhase()) return;
        if (!(event.getEntity() instanceof Player)) return;

        PKPlayer victim = game.getPKPlayer(event.getEntity().getUniqueId());
        if (victim == null || victim.isKit(KitType.ALLAHU_AKBAR)) return;

        double heal = event.getFinalDamage() / 6.0;
        if (heal <= 0.0) return;

        for (PKPlayer pkp : game.getAlivePlayers()) {
            if (!pkp.isKit(KitType.ALLAHU_AKBAR)) continue;
            Player p = pkp.getPlayer();
            if (p != null && p.isOnline()) {
                p.setHealth(Math.min(p.getMaxHealth(), p.getHealth() + heal));
            }
        }
    }

    private boolean tryInfect(PvPKitsGame game, PKPlayer attacker, PKPlayer victim) {
        if (!(attacker.getActiveKit() instanceof LoupGarouKit)) {
            return false;
        }
        LoupGarouKit lg = (LoupGarouKit) attacker.getActiveKit();
        if (!lg.isInfectActive()) {
            return false;
        }
        return game.infectPlayer(attacker, victim, lg);
    }

    private void extendSpeedTwo(Player player, int extraSeconds) {
        int durationTicks = extraSeconds * 20;
        for (PotionEffect effect : player.getActivePotionEffects()) {
            if (effect.getType().equals(PotionEffectType.SPEED) && effect.getAmplifier() >= 1) {
                durationTicks += effect.getDuration();
                break;
            }
        }
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, durationTicks, 1), true);
    }

    private String buildEnvironmentalDeathMessage(
            String victimName,
            EntityDamageEvent.DamageCause cause,
            @Nullable String killerName,
            @Nullable String context
    ) {
        String by = (killerName != null)
                ? " §cà cause de " + (context != null ? context + " de " : "") + killerName
                : "";
        switch (cause) {
            case FALL:
                return Plugin.getPrefix() + victimName + " §cs'est éclaté au sol" + by + "§c.";
            case FIRE:
            case FIRE_TICK:
            case LAVA:
                return Plugin.getPrefix() + victimName + " §ca échoué au : §nLe Sol C'est De La Lave" + by + "§c.";
            case THORNS:
                return Plugin.getPrefix() + victimName + " §cs'est fait tuer par le karma" + (killerName != null ? " de " + killerName : "") + "§c.";
            case WITHER:
                return Plugin.getPrefix() + victimName + " §ca succombé au Wither" + by + "§c.";
            case POISON:
                return Plugin.getPrefix() + victimName + " §ca succombé au poison" + by + "§c.";
            case VOID:
                return Plugin.getPrefix() + victimName + " §cest tombé dans le vide" + by + "§c.";
            case SUICIDE:
                return Plugin.getPrefix() + victimName + " §cs'est fait /kill !";
            default:
                return Plugin.getPrefix() + victimName + " §cest mort" + by + "§c.";
        }
    }
}
