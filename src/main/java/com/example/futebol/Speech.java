package com.example.futebol;

import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.SpeechPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Falas dos personagens (v32): uma ao usar a ULT, em cima da hotbar, e uma ao fazer gol, grande na tela.
 * Aqui só se escolhe qual fala sai e quem vê. O texto está nos arquivos de idioma, em "speech.futebol.<skill>.<fala>".
 */
public final class Speech {
    private static final int OLE_TICKS = 20;

    private static final Map<UUID, Long> OLE = new HashMap<>(); // último "Olé" de cada um

    static void forget(UUID id) {
        OLE.remove(id);
    }

    /** Usou a ULT desta skill (o Camaleão fala ao copiar e, depois, com a voz de quem copiou). */
    static void ult(ServerPlayer p, FootballSkill skill) {
        String line = switch (skill) {
            case EMPEROR -> NewSkills.mageTarget(p.getUUID(), p.level().getGameTime()) ? "mago"
                    : someone(p, FootballSkill.EGOIST, false) ? "egoista" : "ult";
            case EGOIST -> someone(p, FootballSkill.EMPEROR, false) ? "imperador" : "ult";
            case ZOMBIE -> someone(p, FootballSkill.LION, true) ? "leao" : "ult";
            case DEMON -> p.getRandom().nextInt(10) == 0 ? "secreta" : "ult";
            default -> "ult";
        };
        say(p.serverLevel(), p, p.position(), skill, line, false, skill == FootballSkill.EGO ? EgoSkill.takeBenched(p) : filling(p, skill));
        if (skill == FootballSkill.BOSS) { // três falas seguidas; a do meio é do Leão, se houver um no time
            ServerPlayer lion = mate(p, FootballSkill.LION);
            ServerPlayer who = lion == null ? p : lion;
            say(p.serverLevel(), who, p.position(), lion == null ? skill : FootballSkill.LION, "horda", false);
            say(p.serverLevel(), p, p.position(), skill, "torcida", false, BossSkill.teamName(p));
        }
        if (skill == FootballSkill.MAGE) {
            UUID marked = NewSkills.mageAlly(p.getUUID());
            ServerPlayer ally = marked == null ? null : p.server.getPlayerList().getPlayer(marked);
            if (ally != null && FootballManager.skill(ally) == FootballSkill.EMPEROR) {
                say(p.serverLevel(), ally, ally.position(), FootballSkill.EMPEROR, "mago", false); // responde: a tela mostra uma depois da outra
            }
        }
    }

    /** Fez um gol. Gol contra não se comemora. */
    static void goal(ServerLevel level, ServerPlayer p, Vec3 at, @Nullable DyeColor net) {
        FootballSkill skill = FootballManager.skill(p);
        if (skill != null && (net == null || Teams.redOrBlue(p) != net)) {
            say(level, p, at, skill, "gol", true, filling(p, skill));
        }
    }

    /** O que entra no lugar do %s das falas dos Mestres: o nome do time ou o nick dele. */
    private static String filling(ServerPlayer p, FootballSkill skill) {
        return switch (skill) {
            case BOSS -> BossSkill.shout(p);
            case BODY, DANCER -> p.getScoreboardName();
            default -> "";
        };
    }

    /** É o Monstro dos Dribles, ou está no fluxo dele? */
    static boolean dribbles(ServerPlayer p) {
        return FootballManager.skill(p) == FootballSkill.DRIBBLER || DribblerSkill.flowing(p);
    }

    static void ole(ServerPlayer p) {
        if (FootballManager.ready(OLE, p, OLE_TICKS)) {
            say(p.serverLevel(), p, p.position(), FootballSkill.DRIBBLER, "drible", false);
        }
    }

    /** Há outro jogador com esta skill no campo (ou, com mates, no time dele)? */
    private static boolean someone(ServerPlayer p, FootballSkill skill, boolean mates) {
        return find(p, skill, mates) != null;
    }

    @Nullable
    private static ServerPlayer mate(ServerPlayer p, FootballSkill skill) {
        return find(p, skill, true);
    }

    @Nullable
    private static ServerPlayer find(ServerPlayer p, FootballSkill skill, boolean mates) {
        for (ServerPlayer other : p.serverLevel().players()) {
            if (other != p && !other.isSpectator() && FootballManager.skill(other) == skill
                    && other.distanceToSqr(p) <= (double) Match.RADIUS * Match.RADIUS && (!mates || Teams.sameTeam(p, other))) {
                return other;
            }
        }
        return null;
    }

    private static void say(ServerLevel level, ServerPlayer p, Vec3 at, FootballSkill skill, String line, boolean goal) {
        say(level, p, at, skill, line, goal, "");
    }

    private static void say(ServerLevel level, ServerPlayer p, Vec3 at, FootballSkill skill, String line, boolean goal, String target) {
        double range = FutebolConfig.SPEECH_RANGE.get();
        if (range <= 0.0D) {
            return;
        }
        SpeechPacket packet = new SpeechPacket(p.getId(), p.getDisplayName(), skill.ordinal(), line, goal, target);
        for (ServerPlayer viewer : level.players()) {
            if (viewer == p || viewer.position().distanceToSqr(at) <= range * range) {
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), packet);
            }
        }
    }

    private Speech() {}
}
