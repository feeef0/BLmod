package com.example.futebol;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * ULT da v40: Modo Sex. 40 segundos de interceptação: com um adversário a até 3 blocos na frente ele abre os braços e vira uma
 * parede que o adversário não atravessa. Quem conduz a bola e bate nela perde a bola. Quem passou para trás dele fica lento.
 * A parede é aplicada no cliente de cada adversário (client.WallClient), que é quem manda no próprio movimento.
 */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BlockerSkill {
    private static final int MODE_TICKS = 40 * 20;
    private static final double REACH = 3.0D;
    private static final int ARMS_TICKS = 10;           // os braços continuam abertos um instante: não ficam piscando
    private static final double HALF_WIDTH = 1.0D;      // a parede tem 2 blocos de largura (um jogador tem 0,6)
    private static final double HEIGHT = 3.0D;          // não dá para pular por cima
    private static final double PUSH_OUT = 0.35D;       // quem já estava dentro dela é empurrado para fora aos poucos

    private static final DustParticleOptions YELLOW = new DustParticleOptions(new Vector3f(1.0F, 0.85F, 0.1F), 1.3F);

    private static final Map<UUID, Long> UNTIL = new HashMap<>();
    private static final Map<UUID, Long> ARMS = new HashMap<>();

    static boolean active(UUID id, long now) {
        Long until = UNTIL.get(id);
        return until != null && now < until;
    }

    /** Está de braços abertos? */
    static boolean guarding(UUID id, long now) {
        Long until = ARMS.get(id);
        return until != null && now < until && active(id, now);
    }

    static boolean cast(ServerPlayer p) {
        UNTIL.put(p.getUUID(), p.level().getGameTime() + MODE_TICKS);
        FootballManager.msg(p, "message.futebol.blocker_on");
        p.serverLevel().sendParticles(YELLOW, p.getX(), p.getY() + 1.0D, p.getZ(), 60, 0.6D, 0.7D, 0.6D, 0.0D);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.0F, 1.3F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4F, 0.7F);
        return true;
    }

    static void cancel(ServerPlayer p) {
        forget(p.getUUID());
    }

    static void forget(UUID id) {
        UNTIL.remove(id);
        ARMS.remove(id);
    }

    /** Chamado todo tick de cada jogador, por FootballManager.tick. */
    static void tick(ServerPlayer p, long now) {
        UUID id = p.getUUID();
        if (UNTIL.isEmpty() || !UNTIL.containsKey(id)) {
            return;
        }
        if (!active(id, now) || !p.isAlive()) {
            forget(id);
            return;
        }
        if (p.isSpectator() || p.isPassenger() || !FootballManager.hasBoots(p)) {
            ARMS.remove(id);
            return;
        }
        double yaw = Math.toRadians(p.getYRot());
        double lookX = -Math.sin(yaw);
        double lookZ = Math.cos(yaw);
        for (LivingEntity other : FootballManager.footballers(p.serverLevel())) {
            double dx = other.getX() - p.getX();
            double dz = other.getZ() - p.getZ();
            if (other == p || dx * dx + dz * dz > REACH * REACH || Math.abs(other.getY() - p.getY()) > 2.5D
                    || !other.isAlive() || other.isSpectator() || Teams.sameTeam(p, other)) {
                continue;
            }
            if (dx * lookX + dz * lookZ > 0.0D) {
                if (!guarding(id, now)) {
                    p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8F, 0.8F);
                }
                ARMS.put(id, now + ARMS_TICKS);
            } else if (now % 5L == 0L) {
                other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 1, false, true)); // 1 = Lentidão II; some logo que ele se afasta
            }
        }
        if (now % 3L == 0L && !p.isInvisible() && guarding(id, now)) { // o contorno da parede, na frente dele
            for (int i = -2; i <= 2; i++) {
                double side = i * HALF_WIDTH / 2.0D;
                double x = p.getX() + lookX * HALF_WIDTH - lookZ * side;
                double z = p.getZ() + lookZ * HALF_WIDTH + lookX * side;
                p.serverLevel().sendParticles(YELLOW, x, p.getY() + 0.2D + p.getRandom().nextDouble() * 2.0D, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    /** No modo ele não toma empurrão de golpe nenhum. */
    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        if (steady(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** Também vale para os empurrões que não são golpe: a explosão do Leão e a investida do Coringa. */
    static boolean steady(LivingEntity e) {
        return e instanceof ServerPlayer p && active(p.getUUID(), p.level().getGameTime());
    }

    // ---------------------------------------------------------------- parede

    public static AABB wall(LivingEntity e) {
        return new AABB(e.getX() - HALF_WIDTH, e.getY() - 0.5D, e.getZ() - HALF_WIDTH, e.getX() + HALF_WIDTH, e.getY() + HEIGHT, e.getZ() + HALF_WIDTH);
    }

    /**
     * Quanto quem estava em "from" anda de verdade ao tentar andar "move" com esta parede no caminho: para nela e desliza de lado, como
     * numa parede de blocos. Se já estava dentro (ele abriu os braços em cima dele), vai saindo pelo lado mais perto.
     */
    public static Vec3 stop(AABB from, Vec3 move, AABB wall) {
        if (from.intersects(wall.deflate(1.0E-4D))) {
            AABB to = from.move(move);
            if (!to.intersects(wall)) {
                return move;
            }
            double west = to.maxX - wall.minX;
            double east = wall.maxX - to.minX;
            double north = to.maxZ - wall.minZ;
            double south = wall.maxZ - to.minZ;
            double x = west < east ? -west : east;
            double z = north < south ? -north : south;
            return Math.abs(x) < Math.abs(z) ? move.add(Math.max(-PUSH_OUT, Math.min(PUSH_OUT, x)), 0.0D, 0.0D)
                    : move.add(0.0D, 0.0D, Math.max(-PUSH_OUT, Math.min(PUSH_OUT, z)));
        }
        List<VoxelShape> shape = List.of(Shapes.create(wall));
        AABB box = from.move(0.0D, move.y, 0.0D);
        if (Math.abs(move.x) >= Math.abs(move.z)) {
            double x = Shapes.collide(Direction.Axis.X, box, shape, move.x);
            return new Vec3(x, move.y, Shapes.collide(Direction.Axis.Z, box.move(x, 0.0D, 0.0D), shape, move.z));
        }
        double z = Shapes.collide(Direction.Axis.Z, box, shape, move.z);
        return new Vec3(Shapes.collide(Direction.Axis.X, box.move(0.0D, 0.0D, z), shape, move.x), move.y, z);
    }

    private BlockerSkill() {}
}