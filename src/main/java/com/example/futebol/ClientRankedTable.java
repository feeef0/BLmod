package com.example.futebol;

import com.example.futebol.network.RankedTablePacket;

/** Cópia, no cliente, da tabela do ranqueado. O servidor repete a cada 2 segundos; sem notícia, ela some sozinha. Sem imports de cliente. */
public final class ClientRankedTable {
    private static final long KEEP_MS = 6000L;
    private static RankedTablePacket table = RankedTablePacket.NONE;
    private static long until;

    public static void receive(RankedTablePacket packet) {
        table = packet;
        until = System.currentTimeMillis() + KEEP_MS;
    }

    /** A tabela de agora, ou null fora de um ranqueado. */
    public static RankedTablePacket get() {
        return table.rows().isEmpty() || System.currentTimeMillis() > until ? null : table;
    }

    public static void reset() {
        table = RankedTablePacket.NONE;
    }

    private ClientRankedTable() {}
}