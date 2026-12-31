package com.example.futebol;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Blocos de Partida de uma dimensão: tempo escolhido, placar e relógio (salvos com o mundo). */
public class MatchData extends SavedData {
    private static final String NAME = "futebol_partidas";

    public static final int MIN_SECONDS = 30;
    public static final int MAX_SECONDS = 3600;
    private static final int DEFAULT_SECONDS = 300;

    static final class Entry {
        final BlockPos pos;
        int seconds = DEFAULT_SECONDS;
        boolean running;
        int left; // ticks que faltam
        int red;
        int blue;
        BlockPos mid = BlockPos.ZERO; // meio de campo desta partida
        @Nullable ServerBossEvent bar; // não é salva: volta sozinha

        /** Partida Aleatória: o sorteio de cada participante. Vazio na partida comum. */
        final Map<UUID, Roulette.Draw> draws = new LinkedHashMap<>();
        boolean drawing; // roleta aberta, a partida ainda não começou. Não é salva: reabrir o mundo cancela o sorteio
        int startIn;     // ticks até começar, depois que todos escolheram
        int shownTotal;  // quantos participantes estavam no servidor no último aviso

        /** Ranqueado: times, bans e escolhas. Null nas outras partidas. */
        @Nullable Ranked.Draft ranked;

        /** Na roleta ou nas telas do ranqueado: a partida ainda não começou. */
        boolean drafting() {
            return drawing || ranked != null && ranked.phase != Ranked.PLAY;
        }

        Entry(BlockPos pos) {
            this.pos = pos.immutable();
        }
    }

    final Map<BlockPos, Entry> entries = new HashMap<>();

    public static MatchData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(MatchData::load, MatchData::new, NAME);
    }

    Entry at(BlockPos pos) {
        return entries.computeIfAbsent(pos.immutable(), Entry::new);
    }

    public static MatchData load(CompoundTag tag) {
        MatchData data = new MatchData();
        for (Tag t : tag.getList("Matches", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Entry e = data.at(BlockPos.of(c.getLong("Pos")));
            e.seconds = Math.max(MIN_SECONDS, Math.min(MAX_SECONDS, c.getInt("Seconds")));
            e.running = c.getBoolean("Running");
            e.left = c.getInt("Left");
            e.red = c.getInt("Red");
            e.blue = c.getInt("Blue");
            e.mid = BlockPos.of(c.getLong("Mid"));
            for (Tag d : c.getList("Draws", Tag.TAG_COMPOUND)) {
                Roulette.Draw.load((CompoundTag) d, e.draws);
            }
            if (e.running && c.contains("Ranked", Tag.TAG_COMPOUND)) {
                e.ranked = Ranked.Draft.load(c.getCompound("Ranked"));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Entry e : entries.values()) {
            CompoundTag c = new CompoundTag();
            c.putLong("Pos", e.pos.asLong());
            c.putInt("Seconds", e.seconds);
            c.putBoolean("Running", e.running);
            c.putInt("Left", e.left);
            c.putInt("Red", e.red);
            c.putInt("Blue", e.blue);
            c.putLong("Mid", e.mid.asLong());
            if (e.running && !e.draws.isEmpty()) {
                ListTag draws = new ListTag();
                e.draws.forEach((id, d) -> draws.add(d.save(id)));
                c.put("Draws", draws);
            }
            if (e.running && e.ranked != null) {
                c.put("Ranked", e.ranked.save());
            }
            list.add(c);
        }
        tag.put("Matches", list);
        return tag;
    }
}
