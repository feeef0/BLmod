package com.example.futebol;

import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.RankedPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Ranqueado: times pela camisa, banimentos às escondidas do outro time e escolha alternada, tudo antes de a partida começar.
 * O servidor confere cada clique; o cliente só recebe os bans do adversário quando todos confirmaram.
 */
public final class Ranked {
    // fases
    public static final int NONE = -1;
    public static final int TEAMS = 0;
    public static final int BANS = 1;
    public static final int REVEAL = 2;
    public static final int PICKS = 3;
    public static final int PLAY = 4; // a partida está rolando

    // ações da tela
    public static final int READY = 0;
    public static final int BAN = 1;     // marca ou desmarca
    public static final int CONFIRM = 2; // fecha os próprios bans
    public static final int PICK = 3;

    static final int REVEAL_TICKS = 80;
    static final int SHOW_TICKS = 60; // depois da última escolha, antes do apito

    static final class Member {
        final UUID id;
        final String name;
        final int team;  // Teams.teamOf
        int side;        // 0 ou 1; -1 = sem camisa. Na tela de times pode passar de 1
        boolean ready;   // na tela de times: pronto; nos bans: confirmou
        final List<FootballSkill> bans = new ArrayList<>();
        @Nullable FootballSkill pick;
        int goals;
        int passes;
        int steals;
        int saves;

        Member(UUID id, String name, int team) {
            this.id = id;
            this.name = name;
            this.team = team;
        }
    }

    /** O ranqueado de um Bloco de Partida, da tela de times até o fim do jogo. */
    static final class Draft {
        int phase = TEAMS;
        final Map<UUID, Member> members = new LinkedHashMap<>();
        final List<Component> labels = new ArrayList<>(); // nome da camisa de cada lado
        int bansEach;
        int timer;
        final List<UUID> order = new ArrayList<>(); // quem ainda vai escolher
        @Nullable UUID turn;
        int online = -1;

        Set<FootballSkill> banned() {
            Set<FootballSkill> all = EnumSet.noneOf(FootballSkill.class);
            members.values().forEach(o -> all.addAll(o.bans));
            return all;
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            ListTag list = new ListTag();
            for (Member o : members.values()) {
                CompoundTag c = new CompoundTag();
                c.putUUID("Player", o.id);
                c.putString("Name", o.name);
                c.putInt("Team", o.team);
                c.putInt("Side", o.side);
                c.putInt("Pick", o.pick == null ? -1 : o.pick.ordinal());
                c.putIntArray("Bans", o.bans.stream().mapToInt(Enum::ordinal).toArray());
                c.putIntArray("Stats", new int[]{o.goals, o.passes, o.steals, o.saves});
                list.add(c);
            }
            tag.put("Members", list);
            return tag;
        }

        /** Só a partida rolando é salva: reabrir o mundo no meio das escolhas cancela elas. */
        static Draft load(CompoundTag tag) {
            Draft d = new Draft();
            d.phase = PLAY;
            for (Tag t : tag.getList("Members", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                if (!c.hasUUID("Player")) {
                    continue;
                }
                Member o = new Member(c.getUUID("Player"), c.getString("Name"), c.getInt("Team"));
                o.side = c.getInt("Side");
                o.pick = FootballSkill.byId(c.getInt("Pick"));
                for (int id : c.getIntArray("Bans")) {
                    FootballSkill skill = FootballSkill.byId(id);
                    if (skill != null) {
                        o.bans.add(skill);
                    }
                }
                int[] stats = c.getIntArray("Stats");
                if (stats.length == 4) {
                    o.goals = stats[0];
                    o.passes = stats[1];
                    o.steals = stats[2];
                    o.saves = stats[3];
                }
                d.members.put(o.id, o);
            }
            return d;
        }
    }

    /** Bans de cada um pelo tamanho do maior time: 1v1 = 4, 2v2 = 2, 3v3 ou mais = 1. */
    public static int bansFor(int teamSize) {
        return teamSize <= 1 ? 4 : teamSize == 2 ? 2 : 1;
    }

    // --------------------------------------------------------------- consulta

    private record Place(ServerLevel level, MatchData.Entry match, Draft draft, Member member) {}

    @Nullable
    private static Place find(ServerPlayer p) {
        for (ServerLevel level : p.server.getAllLevels()) {
            for (MatchData.Entry m : MatchData.get(level).entries.values()) {
                Member o = m.ranked == null ? null : m.ranked.members.get(p.getUUID());
                if (o != null) {
                    return new Place(level, m, m.ranked, o);
                }
            }
        }
        return null;
    }

    /** Dos banimentos até o fim da partida ninguém troca pelo H. */
    static boolean locked(ServerPlayer p) {
        Place place = find(p);
        return place != null && place.draft.phase != TEAMS;
    }

    /** Banidos e já escolhidos do ranqueado do campo em que ele está: nem quem chega depois nem a ULT do EGO usam. Vazio fora do ranqueado. */
    static Set<FootballSkill> forbidden(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Set<FootballSkill> no = EnumSet.noneOf(FootballSkill.class);
        for (MatchData.Entry m : MatchData.get(level).entries.values()) {
            if (m.ranked == null || m.ranked.phase < REVEAL || !Match.playersOn(level, m.mid).contains(p) && !m.ranked.members.containsKey(p.getUUID())) {
                continue;
            }
            no.addAll(m.ranked.banned());
            no.addAll(Rarity.MASTER.skills);
            for (Member o : m.ranked.members.values()) {
                ServerPlayer other = online(level, o.id);
                FootballSkill now = other == null || m.ranked.phase != PLAY ? o.pick : FootballManager.skill(other); // o EGO pode ter trocado
                if (now != null) {
                    no.add(now);
                }
            }
        }
        return no;
    }

    /** Está no campo (ou na lista) de um ranqueado: lá os Mestres não valem. */
    static boolean noMasters(ServerPlayer p) {
        return forbidden(p).containsAll(Rarity.MASTER.skills);
    }

    @Nullable
    private static ServerPlayer online(ServerLevel level, UUID id) {
        return level.getServer().getPlayerList().getPlayer(id);
    }

    private static List<Member> present(ServerLevel level, Draft d) {
        return d.members.values().stream().filter(o -> o.side >= 0 && online(level, o.id) != null).toList();
    }

    static int total(ServerLevel level, Draft d) {
        return present(level, d).size();
    }

    static int ready(ServerLevel level, Draft d) {
        return (int) present(level, d).stream().filter(o -> d.phase == PICKS ? o.pick != null : o.ready).count();
    }

    // ----------------------------------------------------------------- times

    static void start(ServerPlayer p, ServerLevel level, MatchData.Entry m, BlockPos mid) {
        m.mid = mid;
        m.ranked = new Draft();
        gather(level, m, m.ranked);
        if (m.ranked.members.isEmpty()) {
            m.ranked = null;
            return;
        }
        Component text = Component.translatable("message.futebol.ranked_start", p.getDisplayName());
        Match.playersOn(level, mid).forEach(o -> o.displayClientMessage(text, false));
        Match.refresh(level, m);
    }

    /** Refaz os times pelas camisas de agora. Trocou de camisa: tem de confirmar de novo. */
    private static void gather(ServerLevel level, MatchData.Entry m, Draft d) {
        List<ServerPlayer> here = Match.playersOn(level, m.mid).stream().filter(o -> Match.canMove(o) && !Match.skillLocked(o)).toList();
        List<Integer> teams = new ArrayList<>(new TreeSet<>(here.stream().map(Teams::teamOf).filter(t -> t >= 0).toList()));
        Map<UUID, Member> before = new LinkedHashMap<>(d.members);
        d.members.clear();
        List<Component> labels = new ArrayList<>(Collections.nCopies(teams.size(), Component.empty()));
        boolean changed = before.size() != here.size();
        for (ServerPlayer p : here) {
            int team = Teams.teamOf(p);
            int side = teams.indexOf(team);
            Member o = before.remove(p.getUUID());
            if (o == null || o.team != team || o.side != side) {
                boolean same = o != null && o.team == team;
                Member fresh = new Member(p.getUUID(), p.getScoreboardName(), team);
                fresh.ready = same && o.ready;
                fresh.side = side;
                o = fresh;
                changed = true;
            }
            d.members.put(o.id, o);
            if (side >= 0) {
                labels.set(side, label(p, team));
            }
        }
        d.labels.clear();
        d.labels.addAll(labels);
        for (UUID gone : before.keySet()) {
            ServerPlayer p = online(level, gone);
            if (p != null) {
                post(p, RankedPacket.FREE);
            }
        }
        if (changed) {
            sendAll(level, m);
        }
    }

    /** Nome da camisa; o colete vai com a cor dele. */
    private static Component label(ServerPlayer p, int team) {
        ItemStack shirt = p.getItemBySlot(EquipmentSlot.CHEST);
        Component name = shirt.getHoverName().copy();
        return shirt.getItem() instanceof VestItem ? name.copy().withStyle(s -> s.withColor(team)) : name;
    }

    private static void startBans(ServerLevel level, MatchData.Entry m, Draft d) {
        for (Member o : List.copyOf(d.members.values())) {
            ServerPlayer p = online(level, o.id);
            if (o.side < 0) { // sem camisa: só assiste
                d.members.remove(o.id);
                if (p != null) {
                    post(p, RankedPacket.FREE);
                }
            }
            o.ready = false;
        }
        d.bansEach = bansFor((int) Math.max(size(d, 0), size(d, 1)));
        d.phase = BANS;
        sendAll(level, m);
    }

    private static long size(Draft d, int side) {
        return d.members.values().stream().filter(o -> o.side == side).count();
    }

    // ---------------------------------------------------------------- cliques

    public static void action(ServerPlayer p, int action, int skillId) {
        Place place = find(p);
        if (place == null) {
            return;
        }
        Draft d = place.draft;
        Member me = place.member;
        FootballSkill skill = FootballSkill.byId(skillId);
        boolean changed = false;
        if (d.phase == TEAMS && action == READY && me.side >= 0) {
            me.ready = !me.ready;
            changed = true;
        } else if (d.phase == BANS && action == BAN && !me.ready && skill != null) {
            changed = me.bans.remove(skill) || me.bans.size() < d.bansEach && inPool(place.level, d, skill)
                    && d.members.values().stream().noneMatch(o -> o.side == me.side && o.bans.contains(skill)) // o adversário pode ter o mesmo: ele não fica sabendo
                    && me.bans.add(skill);
        } else if (d.phase == BANS && action == CONFIRM && !me.ready && me.bans.size() == d.bansEach) {
            me.ready = true;
            changed = true;
        } else if (d.phase == PICKS && action == PICK && me.id.equals(d.turn) && me.pick == null && skill != null) {
            if (!FootballManager.isUnlocked(p, skill) || forbidden(p).contains(skill)) {
                return;
            }
            me.pick = skill;
            d.order.remove(me.id);
            d.turn = next(place.level, d);
            d.timer = SHOW_TICKS;
            FootballManager.assign(p, skill, 0.0F);
            changed = true;
        }
        if (changed) {
            sendAll(place.level, place.match);
            Match.refresh(place.level, place.match);
        }
    }

    /** Todos os normais, menos os Mestres, e os secretos que alguém da partida já liberou: se ele pode escolher, dá para banir. */
    private static boolean inPool(ServerLevel level, Draft d, FootballSkill skill) {
        return Rarity.of(skill) != Rarity.MASTER && (!skill.isSecret() || (secrets(level, d) & 1 << skill.ordinal()) != 0);
    }

    private static int secrets(ServerLevel level, Draft d) {
        int mask = 0;
        for (Member o : d.members.values()) {
            ServerPlayer p = online(level, o.id);
            for (FootballSkill s : FootballSkill.values()) {
                if (p != null && s.isSecret() && FootballManager.isUnlocked(p, s)) {
                    mask |= 1 << s.ordinal();
                }
            }
        }
        return mask;
    }

    // ------------------------------------------------------------------ tick

    static void tick(ServerLevel level, MatchData data, MatchData.Entry m) {
        Draft d = m.ranked;
        if (d.phase == PLAY) {
            if (level.getGameTime() % 20 == 0) {
                late(level, data, d);
            }
            if (level.getGameTime() % 40 == 0) {
                RankedScore.sendTable(level, m);
            }
            return;
        }
        if (level.getGameTime() % 10 == 0) {
            BlockPos mid = Match.currentMid(level, m);
            if (mid == null) { // quebraram o meio de campo
                cancel(level, m);
                return;
            }
            m.mid = mid;
            if (d.phase == TEAMS) {
                gather(level, m, d);
            }
        }
        List<Member> here = present(level, d);
        if (d.phase == TEAMS) {
            if (d.members.isEmpty()) {
                cancel(level, m);
            } else if (d.labels.size() == 2 && here.stream().allMatch(o -> o.ready)) {
                startBans(level, m, d);
                Match.refresh(level, m);
            }
            return;
        }
        if (here.stream().noneMatch(o -> o.side == 0) || here.stream().noneMatch(o -> o.side == 1)) {
            cancel(level, m); // um dos times saiu inteiro
            return;
        }
        if (d.online != here.size()) { // quem saiu não é esperado
            d.online = here.size();
            sendAll(level, m);
            Match.refresh(level, m);
        }
        if (d.phase == BANS) {
            if (here.stream().allMatch(o -> o.ready)) {
                d.phase = REVEAL;
                d.timer = REVEAL_TICKS;
                sendAll(level, m);
            }
        } else if (d.phase == REVEAL) {
            if (--d.timer <= 0) {
                d.phase = PICKS;
                d.timer = SHOW_TICKS;
                d.order.addAll(order(d, new Random(level.random.nextLong())));
                d.turn = next(level, d);
                sendAll(level, m);
                Match.refresh(level, m);
            }
        } else {
            UUID turn = next(level, d);
            if (!java.util.Objects.equals(turn, d.turn)) { // quem estava na vez saiu, ou voltou
                d.turn = turn;
                sendAll(level, m);
            }
            if (turn == null && --d.timer <= 0) {
                d.phase = PLAY;
                for (Member o : here) {
                    ServerPlayer p = online(level, o.id);
                    FootballSkill now = p == null ? null : FootballManager.skill(p);
                    if (now != null) {
                        FootballManager.assign(p, now, 0.0F); // ninguém começa com vantagem por ter escolhido antes
                    }
                }
                Match.begin(level, data, m, m.mid);
                sendAll(level, m);
                RankedScore.sendTable(level, m);
            }
        }
    }

    /** Time A, time B, time A... quem começa é sorteado, e dentro de cada time também. Se um time acabar, o outro termina. */
    static List<UUID> order(Draft d, Random random) {
        List<List<UUID>> sides = new ArrayList<>();
        for (int side = 0; side < 2; side++) {
            final int s = side;
            List<UUID> list = new ArrayList<>(d.members.values().stream().filter(o -> o.side == s).map(o -> o.id).toList());
            Collections.shuffle(list, random);
            sides.add(list);
        }
        List<UUID> order = new ArrayList<>();
        for (int side = random.nextInt(2); order.size() < d.members.size(); side ^= 1) {
            if (!sides.get(side).isEmpty()) {
                order.add(sides.get(side).remove(0));
            }
        }
        return order;
    }

    /** O próximo que está no servidor; quem saiu escolhe quando voltar. */
    @Nullable
    private static UUID next(ServerLevel level, Draft d) {
        return d.order.stream().filter(id -> online(level, id) != null).findFirst().orElse(null);
    }

    /** Voltou com a partida já rolando e sem ter escolhido: leva um sorteado entre os que sobraram. */
    private static void late(ServerLevel level, MatchData data, Draft d) {
        for (Member o : d.members.values()) {
            ServerPlayer p = o.pick == null ? online(level, o.id) : null;
            if (p != null) {
                Set<FootballSkill> no = forbidden(p);
                o.pick = Rarity.rollWithout(level.random, no::contains);
                FootballManager.assign(p, o.pick, 0.0F);
                FootballManager.msg(p, "message.futebol.ranked_late", Component.translatable(o.pick.key()));
                data.setDirty();
            }
        }
    }

    // ------------------------------------------------------------------- fim

    /** Desiste antes de começar. Quem já tinha escolhido continua com o personagem. */
    static void cancel(ServerLevel level, MatchData.Entry m) {
        Component text = Component.translatable("message.futebol.ranked_cancel");
        for (UUID id : m.ranked.members.keySet()) {
            ServerPlayer p = online(level, id);
            if (p != null) {
                p.displayClientMessage(text, false);
            }
        }
        release(level, m);
        Match.refresh(level, m);
    }

    /** Acabou: fecha as telas e destrava os personagens. */
    static void release(ServerLevel level, MatchData.Entry m) {
        if (m.ranked == null) {
            return;
        }
        List<UUID> ids = List.copyOf(m.ranked.members.keySet());
        m.ranked = null;
        for (UUID id : ids) {
            ServerPlayer p = online(level, id);
            if (p != null) {
                post(p, RankedPacket.FREE);
            }
        }
    }

    // ------------------------------------------------------------------ rede

    static void joined(ServerPlayer p) {
        Place place = find(p);
        if (place != null) {
            send(p, place.level, place.draft, place.member);
        }
    }


    private static void sendAll(ServerLevel level, MatchData.Entry m) {
        for (Member o : m.ranked.members.values()) {
            ServerPlayer p = online(level, o.id);
            if (p != null) {
                send(p, level, m.ranked, o);
            }
        }
    }

    private static void send(ServerPlayer p, ServerLevel level, Draft d, Member me) {
        List<Member> all = List.copyOf(d.members.values());
        List<RankedPacket.Row> rows = new ArrayList<>();
        int turn = -1;
        for (Member o : all) {
            if (o.id.equals(d.turn) && d.phase == PICKS) {
                turn = rows.size();
            }
            // os bans do outro time só saem daqui depois de todos confirmarem
            List<Integer> bans = o.side == me.side || d.phase >= REVEAL ? o.bans.stream().map(Enum::ordinal).toList() : List.of();
            rows.add(new RankedPacket.Row(o.name, o.side, o.ready, o.pick == null ? -1 : o.pick.ordinal(), bans));
        }
        post(p, new RankedPacket(d.phase, all.indexOf(me), rows, List.copyOf(d.labels), d.bansEach, turn, secrets(level, d)));
    }

    private static void post(ServerPlayer p, RankedPacket packet) {
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), packet);
    }

    private Ranked() {}
}