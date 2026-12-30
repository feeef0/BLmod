package com.example.futebol;

import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.RoulettePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Partida Aleatória: a roleta que dá um personagem a cada participante. O servidor sorteia e confere tudo;
 * o cliente só anima até o resultado. O relógio e o placar continuam em Match.
 */
public final class Roulette {
    // ações da tela
    public static final int CONFIRM = 0;
    public static final int REROLL = 1;

    /** Depois que todos escolheram, a partida espera isto: dá tempo de o último ver o resultado. */
    static final int SHOW = 40;

    /** O sorteio de um participante. Vale até o fim da partida, mesmo que ele saia do servidor e volte. */
    static final class Draw {
        FootballSkill skill;
        int seed;          // muda a cada giro: é por ele que o cliente sabe que é uma roleta nova
        long end;          // tempo do mundo em que a animação acaba
        boolean rerolled;
        boolean confirmed;
        boolean zeroed;    // a barra já foi zerada no começo da partida

        private void spin(ServerLevel level, @Nullable FootballSkill except) {
            skill = Rarity.roll(level.random, except);
            seed = level.random.nextInt();
            end = level.getGameTime() + RouletteMath.SPIN;
        }

        CompoundTag save(UUID id) {
            CompoundTag c = new CompoundTag();
            c.putUUID("Player", id);
            c.putInt("Skill", skill.ordinal());
            c.putInt("Seed", seed);
            c.putLong("End", end);
            c.putBoolean("Rerolled", rerolled);
            c.putBoolean("Confirmed", confirmed);
            c.putBoolean("Zeroed", zeroed);
            return c;
        }

        static void load(CompoundTag c, Map<UUID, Draw> to) {
            Draw d = new Draw();
            d.skill = FootballSkill.byId(c.getInt("Skill"));
            if (d.skill == null || !c.hasUUID("Player")) {
                return;
            }
            d.seed = c.getInt("Seed");
            d.end = c.getLong("End");
            d.rerolled = c.getBoolean("Rerolled");
            d.confirmed = c.getBoolean("Confirmed");
            d.zeroed = c.getBoolean("Zeroed");
            to.put(c.getUUID("Player"), d);
        }
    }

    /** A partida (em sorteio ou rolando) em que este jogador tem um personagem sorteado, e a dimensão dela. */
    private record Place(ServerLevel level, MatchData.Entry match, Draw draw) {}

    @Nullable
    private static Place find(ServerPlayer p) {
        for (ServerLevel level : p.server.getAllLevels()) {
            for (MatchData.Entry m : MatchData.get(level).entries.values()) {
                Draw d = m.draws.get(p.getUUID());
                if (d != null) {
                    return new Place(level, m, d);
                }
            }
        }
        return null;
    }

    static boolean locked(ServerPlayer p) {
        return find(p) != null;
    }

    @Nullable
    private static ServerPlayer online(ServerLevel level, UUID id) {
        return level.getServer().getPlayerList().getPlayer(id);
    }

    /** Participantes que estão no servidor: só eles são esperados. */
    static int total(ServerLevel level, MatchData.Entry m) {
        return (int) m.draws.keySet().stream().filter(id -> online(level, id) != null).count();
    }

    static int ready(ServerLevel level, MatchData.Entry m) {
        return (int) m.draws.entrySet().stream().filter(e -> e.getValue().confirmed && online(level, e.getKey()) != null).count();
    }

    // -------------------------------------------------------------- sorteio

    /** Abre a roleta para quem tem Bloco de Times neste campo; se ninguém tiver, para todos os que estão nele. */
    static void start(ServerPlayer p, ServerLevel level, MatchData.Entry m, BlockPos mid) {
        List<ServerPlayer> here = Match.playersOn(level, mid).stream().filter(o -> Match.canMove(o) && !locked(o)).toList();
        List<ServerPlayer> team = here.stream().filter(o -> Match.spawnOf(o, mid) != null).toList();
        List<ServerPlayer> chosen = team.isEmpty() ? here : team;
        if (chosen.isEmpty()) {
            FootballManager.msg(p, "message.futebol.roulette_nobody");
            return;
        }
        m.drawing = true;
        m.mid = mid;
        m.startIn = SHOW;
        m.draws.clear();
        chosen.forEach(o -> add(level, m, o));
        chosen.forEach(o -> send(o, level, m));
        Component text = Component.translatable("message.futebol.roulette_start");
        Match.playersOn(level, mid).forEach(o -> o.displayClientMessage(text, false));
        Match.refresh(level, m);
    }

    private static void add(ServerLevel level, MatchData.Entry m, ServerPlayer p) {
        Draw d = new Draw();
        d.spin(level, null);
        m.draws.put(p.getUUID(), d);
    }

    /** Clique na tela da roleta. Antes de a animação acabar, depois de confirmado ou fora do sorteio, não vale nada. */
    public static void action(ServerPlayer p, int action) {
        Place place = find(p);
        if (place == null || place.draw.confirmed || place.level.getGameTime() < place.draw.end) {
            return;
        }
        if (action == CONFIRM) {
            confirm(p, place.level, place.match, place.draw);
        } else if (action == REROLL && !place.draw.rerolled) {
            place.draw.rerolled = true;
            place.draw.spin(place.level, place.draw.skill);
            MatchData.get(place.level).setDirty();
            send(p, place.level, place.match);
        }
    }

    private static void confirm(ServerPlayer p, ServerLevel level, MatchData.Entry m, Draw d) {
        d.confirmed = true;
        d.zeroed = m.running; // entrou com o jogo rolando: a barra dele já começa do zero aqui
        FootballManager.assign(p, d.skill, 0.0F);
        MatchData.get(level).setDirty();
        if (m.drawing) {
            m.startIn = SHOW;
            sendAll(level, m); // o "esperando X/Y" muda para todos
            Match.refresh(level, m);
        } else {
            send(p, level, m);
        }
    }

    /** Todo tick, com o sorteio aberto ou com a partida aleatória rolando. */
    static void tick(ServerLevel level, MatchData data, MatchData.Entry m) {
        if (level.getGameTime() % 20 == 0) {
            if (m.drawing) {
                BlockPos mid = Match.currentMid(level, m);
                if (mid == null) { // quebraram o meio de campo
                    cancel(level, m);
                    return;
                }
                m.mid = mid;
            }
            newcomers(level, data, m);
        }
        for (Map.Entry<UUID, Draw> e : m.draws.entrySet()) {
            Draw d = e.getValue();
            ServerPlayer p = online(level, e.getKey());
            if (p == null) {
                continue;
            }
            if (!d.confirmed && d.rerolled && level.getGameTime() >= d.end) {
                confirm(p, level, m, d); // o rerrol é definitivo
            } else if (m.running && d.confirmed && !d.zeroed) {
                zero(p, d); // tinha saído depois de escolher e voltou com o jogo rolando
                data.setDirty();
            }
        }
        if (!m.drawing) {
            return;
        }
        int total = total(level, m);
        if (total == 0) {
            cancel(level, m);
            return;
        }
        if (total != m.shownTotal) { // alguém entrou ou saiu
            m.shownTotal = total;
            sendAll(level, m);
            Match.refresh(level, m);
        }
        if (ready(level, m) < total) {
            m.startIn = SHOW;
        } else if (--m.startIn <= 0) {
            m.drawing = false;
            m.draws.forEach((id, d) -> {
                ServerPlayer p = online(level, id);
                if (p != null) {
                    zero(p, d);
                }
            });
            Match.begin(level, data, m, m.mid);
            sendAll(level, m);
        }
    }

    /** Ninguém começa com vantagem por ter escolhido antes. Vale o personagem de agora: o EGO pode ter trocado. */
    private static void zero(ServerPlayer p, Draw d) {
        FootballSkill now = FootballManager.skill(p);
        FootballManager.assign(p, now == null ? d.skill : now, 0.0F);
        d.zeroed = true;
    }

    /** Quem chegou depois, com Bloco de Times deste campo, também sorteia. O jogo não para. */
    private static void newcomers(ServerLevel level, MatchData data, MatchData.Entry m) {
        for (ServerPlayer p : Match.playersOn(level, m.mid)) {
            if (Match.canMove(p) && !locked(p) && Match.spawnOf(p, m.mid) != null) {
                add(level, m, p);
                data.setDirty();
                send(p, level, m);
            }
        }
    }

    // ------------------------------------------------------------------ fim

    /** Desiste do sorteio: ninguém fica preso. Quem já tinha escolhido continua com o personagem. */
    static void cancel(ServerLevel level, MatchData.Entry m) {
        Component text = Component.translatable("message.futebol.roulette_cancel");
        for (UUID id : m.draws.keySet()) {
            ServerPlayer p = online(level, id);
            if (p != null) {
                p.displayClientMessage(text, false);
            }
        }
        m.drawing = false;
        release(level, m);
        Match.refresh(level, m);
    }

    /** Solta os participantes: fecha a roleta de quem ainda estiver nela e libera a troca de personagem. */
    static void release(ServerLevel level, MatchData.Entry m) {
        List<UUID> ids = List.copyOf(m.draws.keySet());
        m.draws.clear();
        m.shownTotal = 0;
        for (UUID id : ids) {
            ServerPlayer p = online(level, id);
            if (p != null) {
                post(p, RoulettePacket.FREE);
            }
        }
    }

    // ---------------------------------------------------------------- rede

    /** Entrou no servidor: se estiver num sorteio, volta para a mesma roleta, no mesmo ponto. */
    static void joined(ServerPlayer p) {
        Place place = find(p);
        if (place != null) {
            send(p, place.level, place.match);
        }
    }

    private static void sendAll(ServerLevel level, MatchData.Entry m) {
        for (UUID id : m.draws.keySet()) {
            ServerPlayer p = online(level, id);
            if (p != null) {
                send(p, level, m);
            }
        }
    }

    private static void send(ServerPlayer p, ServerLevel level, MatchData.Entry m) {
        Draw d = m.draws.get(p.getUUID());
        int elapsed = (int) Math.max(0L, Math.min(RouletteMath.SPIN, level.getGameTime() - (d.end - RouletteMath.SPIN)));
        post(p, new RoulettePacket(true, d.skill.ordinal(), d.seed, elapsed, d.rerolled, d.confirmed, m.drawing, ready(level, m), total(level, m)));
    }

    private static void post(ServerPlayer p, RoulettePacket packet) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), packet);
    }

    private Roulette() {}
}
