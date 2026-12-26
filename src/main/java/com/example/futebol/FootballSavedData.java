package com.example.futebol;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashSet;
import java.util.Set;

/** Posições dos blocos de Meio Campo de uma dimensão (salvas com o mundo). */
public class FootballSavedData extends SavedData {
    private static final String NAME = "futebol_midfield";

    private final Set<Long> midfield = new HashSet<>();

    public static FootballSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FootballSavedData::load, FootballSavedData::new, NAME);
    }

    public static FootballSavedData load(CompoundTag tag) {
        FootballSavedData data = new FootballSavedData();
        for (long packed : tag.getLongArray("Midfield")) {
            data.midfield.add(packed);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        long[] array = new long[midfield.size()];
        int i = 0;
        for (long packed : midfield) {
            array[i++] = packed;
        }
        tag.putLongArray("Midfield", array);
        return tag;
    }

    public void addMidfield(BlockPos pos) {
        if (midfield.add(pos.asLong())) {
            setDirty();
        }
    }

    public void removeMidfield(BlockPos pos) {
        if (midfield.remove(pos.asLong())) {
            setDirty();
        }
    }

    /** Meio campo mais próximo de um ponto, ou null se não houver nenhum. */
    public BlockPos nearest(BlockPos from) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (long packed : midfield) {
            BlockPos pos = BlockPos.of(packed);
            double dist = pos.distSqr(from);
            if (dist < bestDist) {
                bestDist = dist;
                best = pos;
            }
        }
        return best;
    }
}
