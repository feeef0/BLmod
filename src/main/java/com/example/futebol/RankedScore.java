package com.example.futebol;

import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.RankedTablePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Pontuação de cada jogador do ranqueado (v40): a tabela do TAB e o melhor da partida. A bola avisa o que aconteceu com ela.
 * Só conta entre quem está na partida: os lados são os do começo dela, trocar de camisa no meio não muda nada.
 */
public final class RankedScore {
    public static final int GOAL = 100;
    public static final int PASS = 25;
    public static final int STEAL = 15;
    public static final int SAVE = 50;

    public static int points(int goals, int passes, int steals, int saves) {
        return goals * GOAL + passes * PASS + steals * STEAL + saves * SAVE;
    }

    static int points(Ranked.Member o) {
        return points(o.goals, o.passes, o.steals, o.saves);
    }

    // ------------------------------------------------------------- contagem

    /** O ranqueado em andamento deste jogador, ou null. */
    @Nullable
    private static MatchData.Entry match(ServerLevel level, @Nullable UUID id) {
        if (id != null) {
            for (MatchData.Entry m : MatchData.get(level).entries.values()) {
                if (m.running && m.ranked != null && m.ranked.phase == Ranked.PLAY && m.ranked.members.containsKey(id)) {
                    return m;
                }
            }
        }
        return null;
    }

    /** Gol dele. Gol contra não dá ponto. */
    static void goal(ServerLevel level, @Nullable UUID scorer, BlockPos net, @Nullable DyeColor color) {
        MatchData.Entry m = match(level, scorer);
        ServerPlayer p = m == null ? null : level.getServer().getPlayerList().getPlayer(scorer);
        if (p == null || own(level, m, p, net, color)) {
            return;
        }
        m.ranked.members.get(scorer).goals++;
        changed(level, m);
    }

    /** O gol é do time dele? O colete vermelho ou azul decide; com outra camisa, vale o lado do Bloco de Times. */
    private static boolean own(ServerLevel level, MatchData.Entry m, ServerPlayer p, BlockPos net, @Nullable DyeColor color) {
        DyeColor vest = Teams.redOrBlue(p);
        if (vest != null && color != null) {
            return vest == color;
        }
        if (!Match.defends(p, net)) {
            return false;
        }
        int side = m.ranked.members.get(p.getUUID()).side;
        for (Ranked.Member o : m.ranked.members.values()) { // os dois times do mesmo lado (blocos na lateral): não dá para saber
            ServerPlayer other = o.side == side ? null : level.getServer().getPlayerList().getPlayer(o.id);
            if (other != null && other.level() == level && Match.defends(other, net)) {
                return false;
            }
        }
        return true;
    }

    /** A bola que "from" chutou ou passou chegou em "to": se são do mesmo time, foi passe. */
    static void received(ServerLevel level, @Nullable UUID from, LivingEntity to) {
        MatchData.Entry m = from == null || from.equals(to.getUUID()) ? null : match(level, from);
        Ranked.Member other = m == null ? null : m.ranked.members.get(to.getUUID());
        if (other != null && other.side == m.ranked.members.get(from).side) {
            m.ranked.members.get(from).passes++;
            changed(level, m);
        }
    }

    /** Tomou a bola que estava com um adversário. */
    static void stolen(ServerLevel level, @Nullable UUID owner, LivingEntity thief) {
        Ranked.Member o = against(level, owner, thief);
        if (o != null) {
            o.steals++;
            changed(level, match(level, owner));
        }
    }

    /** O goleiro ficou com a bola: do adversário é defesa, do companheiro é passe. */
    static void caught(ServerLevel level, @Nullable UUID shooter, LivingEntity keeper) {
        Ranked.Member o = against(level, shooter, keeper);
        if (o != null) {
            o.saves++;
            changed(level, match(level, shooter));
        } else {
            received(level, shooter, keeper);
        }
    }

    /** Quem fez a jogada, se foi mesmo contra um adversário da mesma partida. */
    @Nullable
    private static Ranked.Member against(ServerLevel level, @Nullable UUID rival, LivingEntity who) {
        MatchData.Entry m = match(level, rival);
        Ranked.Member o = m == null ? null : m.ranked.members.get(who.getUUID());
        return o != null && o.side != m.ranked.members.get(rival).side ? o : null;
    }

    // ---------------------------------------------------------------- tabela

    private static void changed(ServerLevel level, MatchData.Entry m) {
        MatchData.get(level).setDirty();
        sendTable(level, m);
    }

    /** Mais pontos primeiro; empatou, mais gols, depois mais defesas. */
    private static final Comparator<Ranked.Member> BEST = Comparator.<Ranked.Member>comparingInt(RankedScore::points)
            .thenComparingInt(o -> o.goals).thenComparingInt(o -> o.saves).reversed();

    private static Set<ServerPlayer> viewers(ServerLevel level, MatchData.Entry m) {
        Set<ServerPlayer> all = new LinkedHashSet<>(Match.playersOn(level, m.mid)); // quem assiste do campo também vê
        for (UUID id : m.ranked.members.keySet()) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            if (p != null) {
                all.add(p);
            }
        }
        return all;
    }

    static void sendTable(ServerLevel level, MatchData.Entry m) {
        List<Ranked.Member> sorted = m.ranked.members.values().stream().sorted(BEST).toList();
        List<RankedTablePacket.Row> rows = sorted.stream().map(o -> new RankedTablePacket.Row(o.name, o.side, o.goals, o.passes, o.steals, o.saves)).toList();
        for (ServerPlayer p : viewers(level, m)) {
            post(p, new RankedTablePacket(sorted.indexOf(m.ranked.members.get(p.getUUID())), rows));
        }
    }

    static void clearTable(ServerLevel level, MatchData.Entry m) {
        viewers(level, m).forEach(p -> post(p, RankedTablePacket.NONE));
    }

    private static void post(ServerPlayer p, RankedTablePacket packet) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), packet);
    }

    /** Aviso do fim: quem fez mais pontos (ou os que empataram em tudo). Null se ninguém pontuou. */
    @Nullable
    static Component best(MatchData.Entry m) {
        if (m.ranked == null || m.ranked.phase != Ranked.PLAY) {
            return null;
        }
        Ranked.Member top = m.ranked.members.values().stream().min(BEST).orElse(null);
        if (top == null || points(top) == 0) {
            return null;
        }
        List<Component> names = m.ranked.members.values().stream().filter(o -> BEST.compare(o, top) == 0)
                .map(o -> (Component) Component.literal(o.name)).toList();
        Component text = ComponentUtils.formatList(names, Component.literal(", "));
        return names.size() > 1 ? Component.translatable("message.futebol.ranked_best_tie", text, points(top))
                : Component.translatable("message.futebol.ranked_best", text, points(top), top.goals, top.passes, top.steals, top.saves);
    }

    private RankedScore() {}
}