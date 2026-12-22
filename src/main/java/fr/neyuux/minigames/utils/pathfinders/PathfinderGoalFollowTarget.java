package fr.neyuux.minigames.utils.pathfinders;

import net.minecraft.server.v1_8_R3.EntityInsentient;
import net.minecraft.server.v1_8_R3.EntityPlayer;
import net.minecraft.server.v1_8_R3.PathfinderGoal;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public class PathfinderGoalFollowTarget extends PathfinderGoal {

    private final EntityInsentient mob;
    private final Supplier<Player> targetSupplier;
    private final BooleanSupplier pauseCondition;
    private final double speed;
    private Player currentTarget;

    private int recalcTicks = 0;

    public PathfinderGoalFollowTarget(EntityInsentient mob, Supplier<Player> targetSupplier, double speed) {
        this(mob, targetSupplier, () -> false, speed);
    }

    public PathfinderGoalFollowTarget(EntityInsentient mob, Supplier<Player> targetSupplier, BooleanSupplier pauseCondition, double speed) {
        this.mob = mob;
        this.targetSupplier = targetSupplier;
        this.pauseCondition = pauseCondition;
        this.speed = speed;
        this.a(3); // Priorité sur la marche aléatoire et le regard
    }

    private boolean isValidTarget(Player target) {
        return target != null
                && target.isOnline()
                && !target.isDead()
                && target.getWorld() != null
                && target.getWorld().equals(this.mob.getWorld().getWorld());
    }

    @Override
    public boolean a() {
        if (pauseCondition.getAsBoolean()) return false;
        this.currentTarget = targetSupplier.get();
        return isValidTarget(this.currentTarget);
    }

    @Override
    public boolean b() {
        return !pauseCondition.getAsBoolean() && isValidTarget(this.currentTarget);
    }

    @Override
    public void e() {
        if (--this.recalcTicks > 0) return;
        this.recalcTicks = 6;

        this.currentTarget = targetSupplier.get();
        if (!isValidTarget(this.currentTarget)) return;

        EntityPlayer nmsTarget = ((CraftPlayer) this.currentTarget).getHandle();
        this.mob.getControllerLook().a(nmsTarget, 30.0F, 30.0F);
        this.mob.getNavigation().a(nmsTarget, this.speed);
    }

    @Override
    public void d() {
        this.currentTarget = null;
        this.recalcTicks = 0;
        this.mob.getNavigation().n();
    }
}