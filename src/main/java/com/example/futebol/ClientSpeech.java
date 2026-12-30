package com.example.futebol;

import net.minecraft.Util;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Deque;

/** Falas que estão na tela deste cliente. Sem imports de cliente. Conta em milissegundos: continua com o tempo parado. */
public final class ClientSpeech {
    private static final int MAX_WAITING = 3;
    private static final int MIN_MILLIS = 1400; // com outra esperando, fica pelo menos isto

    public record Line(int speaker, Component name, FootballSkill skill, String text, int millis) {}

    private static final Deque<Line> WAITING = new ArrayDeque<>();
    @Nullable private static Line ult;
    private static long ultStart;
    @Nullable private static Line goal;
    private static long goalStart;

    public static void add(int speaker, Component name, int skillId, String line, boolean isGoal) {
        add(speaker, name, skillId, line, isGoal, "");
    }

    /** target = nick que entra no lugar do %s da fala. Troca literal: nem o nick nem um "99%" no texto quebram nada. */
    public static void add(int speaker, Component name, int skillId, String line, boolean isGoal, String target) {
        FootballSkill skill = FootballSkill.byId(skillId);
        String key = skill == null ? "" : "speech.futebol." + skill.id() + "." + line;
        if (skill == null || !Language.getInstance().has(key)) {
            return; // este personagem não tem esta fala
        }
        String text = Language.getInstance().getOrDefault(key).replace("%s", target).trim();
        if (text.isEmpty()) {
            return;
        }
        if (isGoal) {
            goal = new Line(speaker, name, skill, text, Mth.clamp(2500 + text.length() * 45, 3500, 6000));
            goalStart = Util.getMillis();
            return;
        }
        if (WAITING.size() >= MAX_WAITING) {
            WAITING.removeFirst();
        }
        WAITING.addLast(new Line(speaker, name, skill, text, Mth.clamp(1500 + text.length() * 45, 2000, 5500)));
    }

    /** Fala de ULT que deve aparecer agora: uma de cada vez, na ordem em que chegaram. */
    @Nullable
    public static Line ult() {
        long age = Util.getMillis() - ultStart;
        if (ult == null || age >= ult.millis() || (!WAITING.isEmpty() && age >= MIN_MILLIS)) {
            ult = WAITING.pollFirst();
            ultStart = Util.getMillis();
        }
        return ult;
    }

    public static int ultAge() {
        return (int) (Util.getMillis() - ultStart);
    }

    @Nullable
    public static Line goal() {
        if (goal != null && goalAge() >= goal.millis()) {
            goal = null;
        }
        return goal;
    }

    public static int goalAge() {
        return (int) (Util.getMillis() - goalStart);
    }

    public static void clear() {
        WAITING.clear();
        ult = null;
        goal = null;
    }

    private ClientSpeech() {}
}
