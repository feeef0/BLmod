package com.example.futebol;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * O Chefe (v41). O buff do time está sempre ligado enquanto ele joga; a ULT só troca de modo:
 * Muralha = mais fácil roubar na trombada, chute mais fraco. Berserker = mais rápido e chute mais forte, mais difícil roubar na trombada.
 */
public final class BossSkill {
    public static final int NONE = 0;
    public static final int WALL = 1;
    public static final int BERSERKER = 2;

    private static final int COPY_TICKS = 30 * 20;     // o Camaleão que copiou não é o Chefe: para ele o buff tem fim
    static final double WALL_REACH = 0.5D;             // quanto a mais o corpo alcança na trombada
    static final int BERSERKER_TICKS = 8;              // quanto tempo encostado para conseguir roubar
    private static final double WALL_KICK = 0.75D;
    private static final double BERSERKER_KICK = 1.25D;

    private static final DustParticleOptions LIGHT_GREEN = new DustParticleOptions(new Vector3f(0.49F, 1.0F, 0.31F), 1.2F);
    private static final String[] COLORS = {"BRANCO", "LARANJA", "MAGENTA", "AZUL-CLARO", "AMARELO", "VERDE-LIMÃO", "ROSA", "CINZA", "CINZA-CLARO",
            "CIANO", "ROXO", "AZUL", "MARROM", "VERDE", "VERMELHO", "PRETO"}; // na ordem de DyeColor

    private static final Map<UUID, Integer> MODE = new HashMap<>();
    private static final Map<UUID, Long> COPIED = new HashMap<>();

    /** Camaleão usando o que copiou dele. */
    static boolean copied(UUID id, long now) {
        Long until = COPIED.get(id);
        return until != null && now < until;
    }

    private static boolean leads(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !MasterSkills.blocked(p.getUUID())
                && (FootballManager.skill(p) == FootballSkill.BOSS || copied(p.getUUID(), p.level().getGameTime()));
    }

    private static int mode(UUID id) {
        return MODE.getOrDefault(id, WALL);
    }

    /** O modo que vale para ele agora: o dele mesmo, se for o Chefe, ou o do Chefe do time mais perto. */
    static int aura(LivingEntity e) {
        if (!(e instanceof ServerPlayer p)) {
            return NONE;
        }
        if (leads(p)) {
            return mode(p.getUUID());
        }
        ServerPlayer boss = null;
        double best = (double) Match.RADIUS * Match.RADIUS;
        for (ServerPlayer other : p.serverLevel().players()) {
            double d = other.distanceToSqr(p);
            if (other != p && d <= best && leads(other) && Teams.sameTeam(p, other)) {
                best = d;
                boss = other;
            }
        }
        return boss == null ? NONE : mode(boss.getUUID());
    }

    static double kick(ServerPlayer p) {
        int aura = aura(p);
        return aura == WALL ? WALL_KICK : aura == BERSERKER ? BERSERKER_KICK : 1.0D;
    }

    static boolean cast(ServerPlayer p) {
        UUID id = p.getUUID();
        if (FootballManager.skill(p) != FootballSkill.BOSS) {
            COPIED.put(id, p.level().getGameTime() + COPY_TICKS);
        }
        int mode = mode(id) == WALL ? BERSERKER : WALL;
        MODE.put(id, mode);
        String message = mode == WALL ? "message.futebol.boss_wall" : "message.futebol.boss_berserker";
        for (ServerPlayer other : p.serverLevel().players()) {
            if (other == p || (Teams.sameTeam(p, other) && other.distanceToSqr(p) <= (double) Match.RADIUS * Match.RADIUS)) {
                FootballManager.msg(other, message);
            }
        }
        for (int i = 0; i < 40; i++) { // onda verde-clara no chão
            double turn = i * Math.PI / 20.0D;
            for (double r = 1.0D; r <= 3.0D; r += 1.0D) {
                p.serverLevel().sendParticles(LIGHT_GREEN, p.getX() + Math.cos(turn) * r, p.getY() + 0.15D, p.getZ() + Math.sin(turn) * r, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 3.0F, mode == WALL ? 0.8F : 1.1F);
        return true;
    }

    static void cancel(ServerPlayer p) {
        COPIED.remove(p.getUUID());
    }

    /** Saiu do servidor: volta na Muralha. */
    static void forget(UUID id) {
        MODE.remove(id);
        COPIED.remove(id);
    }

    /** Chamado todo tick de cada jogador, por FootballManager.tick. */
    static void tick(ServerPlayer p, long now) {
        if (now % 10L != 0L || p.isSpectator() || !p.isAlive() || !FootballManager.hasBoots(p)) {
            return;
        }
        int aura = aura(p);
        if (aura == NONE) {
            return;
        }
        if (aura == BERSERKER) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 0, true, false, true)); // não troca uma velocidade maior que ele já tenha
        }
        if (!p.isInvisible()) {
            SkillFx.feet(p, LIGHT_GREEN);
        }
    }

    // --------------------------------------------------------- nome do time

    /** Como a fala chama o time dele: o nome da camisa (sem a palavra "Camisa") ou a cor do colete. */
    static String teamName(ServerPlayer p) {
        ItemStack shirt = p.getItemBySlot(EquipmentSlot.CHEST);
        if (shirt.hasCustomHoverName() && Teams.teamOf(p) >= 0) {
            return shirt.getHoverName().getString();
        }
        if (shirt.getItem() instanceof JerseyItem jersey) {
            return jersey.teamName();
        }
        if (!(shirt.getItem() instanceof VestItem vest)) {
            return "MEU TIME";
        }
        int rgb = vest.getColor(shirt);
        DyeColor best = DyeColor.WHITE;
        float nearest = Float.MAX_VALUE;
        for (DyeColor dye : DyeColor.values()) {
            float[] c = dye.getTextureDiffuseColors();
            float r = c[0] * 255.0F - (rgb >> 16 & 255);
            float g = c[1] * 255.0F - (rgb >> 8 & 255);
            float b = c[2] * 255.0F - (rgb & 255);
            float d = r * r + g * g + b * b;
            if (d < nearest) {
                nearest = d;
                best = dye;
            }
        }
        return "TIME " + COLORS[best.ordinal()];
    }

    static String shout(ServerPlayer p) {
        return teamName(p).toUpperCase(Locale.ROOT);
    }

    private BossSkill() {}
}