package com.example.futebol;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Efeitos visuais das skills (no servidor, para todo mundo ver). */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SkillFx {
    public static final DustParticleOptions GREEN = dust(0.1F, 0.9F, 0.2F, 1.2F);
    public static final DustParticleOptions GREEN_HEAD = dust(0.0F, 0.6F, 0.1F, 2.2F);
    public static final DustParticleOptions CYAN = dust(0.0F, 0.95F, 1.0F, 1.2F);
    public static final DustParticleOptions RED = dust(1.0F, 0.05F, 0.05F, 1.5F);
    public static final DustParticleOptions PINK = dust(1.0F, 0.2F, 0.55F, 1.3F);
    public static final DustParticleOptions PINK_TRAIL = dust(1.0F, 0.35F, 0.65F, 2.5F); // maior = dura mais
    public static final DustParticleOptions ORANGE = dust(1.0F, 0.55F, 0.0F, 1.2F);

    private static final int SNAKE_TICKS = 12;
    private static final List<Snake> SNAKES = new ArrayList<>();
    private static final List<Fire> FIRES = new ArrayList<>();

    private record Snake(ServerLevel level, Vec3 from, Vec3 to, long start) {}

    private record Fire(ServerLevel level, BlockPos pos, long end) {}

    private static DustParticleOptions dust(float r, float g, float b, float size) {
        return new DustParticleOptions(new Vector3f(r, g, b), size);
    }

    public static void snake(ServerLevel level, Vec3 from, Vec3 to) {
        SNAKES.add(new Snake(level, from.add(0.0D, 0.15D, 0.0D), to.add(0.0D, 0.3D, 0.0D), level.getGameTime()));
    }

    /** O fogo do chute do Leão some sozinho depois de 2 segundos. */
    public static void trackFire(ServerLevel level, BlockPos pos) {
        FIRES.add(new Fire(level, pos.immutable(), level.getGameTime() + 40));
    }

    public static void body(ServerPlayer p, DustParticleOptions color) {
        p.serverLevel().sendParticles(color, p.getX(), p.getY() + 1.0D, p.getZ(), 4, 0.35D, 0.55D, 0.35D, 0.0D);
    }

    public static void back(ServerPlayer p, DustParticleOptions color) {
        double yaw = Math.toRadians(p.getYRot());
        p.serverLevel().sendParticles(color, p.getX() + Math.sin(yaw) * 0.4D, p.getY() + 1.15D,
                p.getZ() - Math.cos(yaw) * 0.4D, 4, 0.15D, 0.3D, 0.15D, 0.0D);
    }

    public static void feet(ServerPlayer p, DustParticleOptions color) {
        p.serverLevel().sendParticles(color, p.getX(), p.getY() + 0.1D, p.getZ(), 2, 0.15D, 0.03D, 0.15D, 0.0D);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        SNAKES.removeIf(s -> {
            if (s.level() != level) {
                return false;
            }
            long age = now - s.start();
            if (age >= SNAKE_TICKS) {
                return true;
            }
            Vec3 line = s.to().subtract(s.from());
            Vec3 side = new Vec3(-line.z, 0.0D, line.x).normalize();
            for (int i = 0; i <= 5; i++) {
                double t = (age + i / 5.0D) / SNAKE_TICKS;
                Vec3 p = s.from().add(line.scale(t)).add(side.scale(Math.sin(t * Math.PI * 5.0D) * 0.45D));
                level.sendParticles(i == 5 ? GREEN_HEAD : GREEN, p.x, p.y, p.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            return false;
        });
        FIRES.removeIf(f -> {
            if (f.level() != level || now < f.end() || !level.hasChunkAt(f.pos())) {
                return false;
            }
            if (level.getBlockState(f.pos()).getBlock() instanceof BaseFireBlock) {
                level.removeBlock(f.pos(), false);
            }
            return true;
        });
    }

    private SkillFx() {}
}
