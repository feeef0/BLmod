package com.example.futebol;

import com.example.futebol.network.AnimationPacket;
import com.example.futebol.network.CobraPacket;
import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.PlayerFxPacket;
import com.example.futebol.network.SyncFootballPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.UUID;

/** Regras de jogo no servidor: dash, carrinho, chute, passe e ULT. Tudo só vale com as chuteiras (o goleiro está em Keeper). */
public final class FootballManager {
    private static final String ROOT = "FutebolData";

    private static final Map<UUID, Long> DASH_CD = new HashMap<>();
    private static final Map<UUID, Long> KICK_CD = new HashMap<>();
    private static final Map<UUID, Long> TACKLE_CD = new HashMap<>();
    private static final Map<UUID, Long> PASS_CD = new HashMap<>();
    private static final Map<UUID, Motion> MOTION = new HashMap<>();
    private static final Map<UUID, Long> DESTROYER_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> LION_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> STREET_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> BELO_UNTIL = new HashMap<>();
    private static final Map<UUID, BeloWall> BELO_WALL = new HashMap<>();
    private static final Map<UUID, Long> MONK_UNTIL = new HashMap<>();
    private static final int BELO_TICKS = 100;
    private static final Set<UUID> BELO_PASSED = new HashSet<>(); // já cabeceou neste pulo
    private static final Map<UUID, Long> EMPEROR_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> SHARK_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> LEOPARD_STEAL_CD = new HashMap<>();
    private static final Map<UUID, Long> LION_AURA_UNTIL = new HashMap<>();
    private static final Map<UUID, Vec3> LAST_POS = new HashMap<>();
    private static final Map<UUID, Integer> FX_SENT = new HashMap<>();
    private static final Map<UUID, Integer> VISION_SYNCED = new HashMap<>(); // 1 = Estilo de Rua, 2 = Destruidor
    private static final Map<UUID, Long> DRIBBLE_CD = new HashMap<>();
    private static final Map<UUID, Long> DRIBBLE_UNTIL = new HashMap<>();
    private static final Map<UUID, Vec3> DRIBBLE_FROM = new HashMap<>(); // onde estava ao apertar: dá a direção do empurrãozinho
    private static final Map<UUID, Long> NINJA_UNTIL = new HashMap<>();
    private static final Map<UUID, RookEntity> ROOKS = new HashMap<>(); // última torre de cada Gotham
    private static final Map<UUID, Long> HALO_SPIN = new HashMap<>(); // auréola do General girando
    private static final Map<UUID, Long> RITUAL = new HashMap<>(); // animação de "O Rei" em andamento

    /** Carrinho, ou defesa do goleiro, em andamento. */
    private static final class Motion {
        final long end;
        final boolean slide;
        final boolean dive;
        boolean done;

        Vec3 last; // posição no tick anterior

        Motion(long end, boolean slide, boolean dive) {
            this.end = end;
            this.slide = slide;
            this.dive = dive;
        }
    }

    // ---------------------------------------------------------------- estado

    public static boolean hasBoots(LivingEntity e) {
        return e.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof FootballBootsItem;
    }

    public static boolean isDestroyerActive(UUID id, long now) {
        Long until = DESTROYER_UNTIL.get(id);
        return until != null && now < until;
    }

    private static boolean isLionArmed(UUID id, long now) {
        Long until = LION_UNTIL.get(id);
        return until != null && now < until;
    }

    /** A ULT desta skill ainda está fazendo efeito no jogador? */
    private static boolean isRunning(FootballSkill skill, ServerPlayer p, long now) {
        UUID id = p.getUUID();
        return switch (skill) {
            case DESTROYER -> isDestroyerActive(id, now);
            case LION -> isLionArmed(id, now);
            case LEOPARD -> isLeopardActive(p, now);
            case STREET -> isStreetActive(id, now);
            case EMPEROR -> isArmed(EMPEROR_UNTIL, id, now);
            case SHARK -> isArmed(SHARK_UNTIL, id, now);
            case NINJA -> isArmed(NINJA_UNTIL, id, now) && p.hasEffect(MobEffects.INVISIBILITY);
            case BELO -> isArmed(BELO_UNTIL, id, now);
            case MONK -> isArmed(MONK_UNTIL, id, now);
            case GOTHAM -> ROOKS.containsKey(id) && !ROOKS.get(id).isRemoved();
            case JOKER -> NewSkills.jokerActive(id, now);
            case GUARDIAN -> NewSkills.guardianActive(id, now);
            case MAGE -> NewSkills.mageActive(id, now);
            case ZOMBIE -> ModeSkills.zombieActive(id, now);
            case GENIUS -> ModeSkills.geniusActive(id, now);
            case GHOUL -> ModeSkills.ghoulActive(id, now);
            case DEMON -> DemonSkill.active(id, now);
            case DRIBBLER -> DribblerSkill.active(id, now);
            case EGOIST -> EgoistSkill.active(id, now);
            case VAMPIRE -> VampireSkill.active(id);
            case UMBER -> UmberSkill.active(id, now);
            case SECOND -> SecondSkill.active(id, now);
            case SPEEDSTER -> SpeedsterSkill.active(id, now);
            case BLOCKER -> BlockerSkill.active(id, now);
            case BEST -> MasterSkills.best(id, now);
            case BOSS -> BossSkill.copied(id, now); // a do Chefe de verdade só troca o modo: age na hora
            case BODY -> MasterSkills.body(id, now);
            case DANCER -> MasterSkills.dancer(id, now);
            case COBRA, CROW, DRAGON, CHAMELEON, GENERAL, EGO -> false; // agem na hora
        };
    }

    private static boolean isArmed(Map<UUID, Long> map, UUID id, long now) {
        Long until = map.get(id);
        return until != null && now < until;
    }

    public static boolean isStreetActive(UUID id, long now) {
        Long until = STREET_UNTIL.get(id);
        return until != null && now < until;
    }

    /** Em cima da torre do Gotham (ou levado por ela) não dá para usar os movimentos. */
    private static boolean onRook(Player p) {
        return p.getVehicle() instanceof RookEntity;
    }

    private static boolean isLeopardActive(ServerPlayer p, long now) {
        return data(p).getLong("LeopardUntil") > now;
    }

    private static CompoundTag data(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(ROOT, Tag.TAG_COMPOUND)) {
            root.put(ROOT, new CompoundTag());
        }
        return root.getCompound(ROOT);
    }

    public static FootballSkill skill(Player p) {
        CompoundTag d = data(p);
        return d.contains("Skill") ? FootballSkill.byId(d.getInt("Skill")) : null;
    }

    public static float ult(Player p) {
        return data(p).getFloat("Ult");
    }

    private static void setUlt(ServerPlayer p, float value) {
        data(p).putFloat("Ult", value);
        sync(p);
    }

    /** Porcentagem que aparece na barra: só chega a 100 quando a ULT pode mesmo ser usada. */
    private static int percent(float ult) {
        return ult >= 99.9F ? 100 : (int) ult;
    }

    /** Para o Egoista ver: -1 = sem skill, -2 = ULT em uso, 0 = pronta, ou quantos segundos faltam para ela carregar. */
    static int ultLeft(ServerPlayer p) {
        FootballSkill skill = skill(p);
        if (skill == null) {
            return -1;
        }
        if (data(p).contains("UltRunning")) {
            return -2;
        }
        float ult = ult(p);
        return ult >= 99.9F ? 0 : Math.max(1, Mth.ceil((100.0F - ult) / 100.0F * skill.rechargeSeconds()));
    }

    /** Usou a ULT: a barra fica cheia até o efeito acabar. */
    private static void ultUsed(ServerPlayer p, FootballSkill skill) {
        data(p).putInt("UltRunning", skill.ordinal());
        tickCharge(p, p.level().getGameTime()); // as que agem na hora já zeram aqui
        sync(p);
    }

    /** A barra carrega sozinha com o tempo. Quando o efeito da ULT acaba, ela zera e começa de novo. */
    private static void tickCharge(ServerPlayer p, long now) {
        CompoundTag d = data(p);
        if (d.contains("UltRunning")) {
            FootballSkill running = FootballSkill.byId(d.getInt("UltRunning"));
            if (running == null || !isRunning(running, p, now)) {
                d.remove("UltRunning");
                setUlt(p, 0.0F);
            }
            return;
        }
        FootballSkill skill = skill(p);
        float before = ult(p);
        if (skill == null || before >= 99.9F) {
            return;
        }
        float after = Math.min(100.0F, before + 100.0F / (skill.rechargeSeconds() * 20));
        d.putFloat("Ult", after);
        if (percent(after) != percent(before)) {
            sync(p);
        }
    }

    /** ULTs que são um "modo" com duração: um gol acaba com elas. Chutes e passes já preparados (Leão, Imperador, Tubarão) não são modo. */
    private static final Set<FootballSkill> MODES = java.util.EnumSet.of(FootballSkill.DESTROYER, FootballSkill.LEOPARD, FootballSkill.STREET,
            FootballSkill.NINJA, FootballSkill.JOKER, FootballSkill.GUARDIAN, FootballSkill.MAGE, FootballSkill.ZOMBIE, FootballSkill.GENIUS,
            FootballSkill.GHOUL, FootballSkill.DEMON, FootballSkill.DRIBBLER, FootballSkill.EGOIST, FootballSkill.VAMPIRE, FootballSkill.UMBER,
            FootballSkill.SECOND, FootballSkill.SPEEDSTER, FootballSkill.BLOCKER, FootballSkill.BEST, FootballSkill.BOSS, FootballSkill.BODY, FootballSkill.DANCER);

    /** Gol: acaba com o modo em andamento e a barra volta a carregar do zero. */
    static void endModes(ServerPlayer p) {
        long now = p.level().getGameTime();
        if (MODES.stream().noneMatch(s -> isRunning(s, p, now))) {
            return;
        }
        CompoundTag d = data(p);
        FootballSkill running = d.contains("UltRunning") ? FootballSkill.byId(d.getInt("UltRunning")) : null;
        float charge = running != null && MODES.contains(running) ? 0.0F : ult(p); // já tinha trocado de personagem: não perde a barra do novo
        int copied = d.contains("Copied") ? d.getInt("Copied") : -1;
        cancelUlt(p);
        if (copied >= 0) {
            d.putInt("Copied", copied);
        }
        setUlt(p, charge);
    }

    /** Troca o personagem por sorteio (roleta e EGO): encerra a ULT em uso e deixa a barra em charge (0 a 100). */
    static void assign(ServerPlayer p, FootballSkill skill, float charge) {
        cancelUlt(p);
        data(p).putInt("Skill", skill.ordinal());
        setUlt(p, charge);
        sendFx(p, p.level().getGameTime());
    }

    public static void setSkill(ServerPlayer p, FootballSkill skill) {
        if (Match.skillLocked(p)) {
            msg(p, "message.futebol.skill_locked");
            return;
        }
        if (Ranked.forbidden(p).contains(skill)) { // chegou depois no campo de um ranqueado
            msg(p, "message.futebol.ranked_forbidden");
            return;
        }
        if (!isUnlocked(p, skill)) {
            msg(p, "message.futebol.locked");
            return;
        }
        CompoundTag d = data(p);
        boolean same = skill(p) == skill && d.contains("UltRunning");
        if (!same) { // escolher de novo a skill que está em uso não adianta a recarga dela
            boolean running = isRunning(skill, p, p.level().getGameTime());
            d.putInt("Skill", skill.ordinal());
            d.remove("Copied");
            if (running) { // voltou para uma skill que ainda está fazendo efeito
                d.putInt("UltRunning", skill.ordinal());
            } else {
                d.remove("UltRunning");
            }
            setUlt(p, running ? 100.0F : 0.0F); // a skill nova começa a carregar do zero
        }
        msg(p, "message.futebol.skill_selected", Component.translatable(skill.key()));
    }

    public static void fillUlt(ServerPlayer p) {
        data(p).remove("UltRunning");
        setUlt(p, 100.0F);
    }

    public static void sync(ServerPlayer p) {
        FootballSkill s = skill(p);
        long now = p.level().getGameTime();
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                new SyncFootballPacket(s == null ? -1 : s.ordinal(), percent(ult(p)), data(p).contains("UltRunning"), isStreetActive(p.getUUID(), now),
                        isDestroyerActive(p.getUUID(), now), unlockedSecrets(p)));
    }

    /** Personagens secretos liberados para este jogador: um bit para cada, na posição do ordinal. */
    private static int unlockedSecrets(ServerPlayer p) {
        int mask = 0;
        for (FootballSkill s : FootballSkill.values()) {
            if (s.isSecret() && isUnlocked(p, s)) {
                mask |= 1 << s.ordinal();
            }
        }
        return mask;
    }

    public static void copyData(Player from, Player to) {
        CompoundTag old = from.getPersistentData();
        if (old.contains(ROOT, Tag.TAG_COMPOUND)) {
            CompoundTag copy = old.getCompound(ROOT).copy();
            copy.remove("LeopardUntil"); // morrer encerra os efeitos
            to.getPersistentData().put(ROOT, copy);
            STREET_UNTIL.remove(from.getUUID());
            DESTROYER_UNTIL.remove(from.getUUID());
        }
        NewSkills.forget(from.getUUID());
        ModeSkills.forget(from.getUUID());
        DemonSkill.forget(from.getUUID());
        DribblerSkill.forget(from.getUUID());
        EgoistSkill.forget(from.getUUID());
        VampireSkill.forget(from.getUUID());
        UmberSkill.forget(from.getUUID());
        SecondSkill.forget(from.getUUID());
        SpeedsterSkill.forget(from.getUUID());
        BlockerSkill.forget(from.getUUID());
        MasterSkills.forget(from.getUUID());
    }

    /** Barra cheia ou ULT fazendo efeito (a barra também fica cheia nessa hora). */
    static boolean hasFullUlt(ServerPlayer p) {
        return ult(p) >= 99.9F || data(p).contains("UltRunning");
    }

    /** General Divino: zera a barra e acaba com tudo o que a ULT do jogador está fazendo, inclusive chute e passe já preparados. */
    static void cancelUlt(ServerPlayer p) {
        UUID id = p.getUUID();
        long now = p.level().getGameTime();
        CompoundTag d = data(p);
        boolean street = isStreetActive(id, now);
        boolean ninja = isArmed(NINJA_UNTIL, id, now);
        if (street || ninja || isDestroyerActive(id, now) || isLeopardActive(p, now)) {
            p.removeEffect(MobEffects.MOVEMENT_SPEED);
        }
        if (street) {
            p.removeEffect(MobEffects.BLINDNESS);
        }
        if (ninja) {
            p.removeEffect(MobEffects.INVISIBILITY);
        }
        DESTROYER_UNTIL.remove(id);
        LION_UNTIL.remove(id);
        LION_AURA_UNTIL.remove(id);
        STREET_UNTIL.remove(id);
        EMPEROR_UNTIL.remove(id);
        SHARK_UNTIL.remove(id);
        NINJA_UNTIL.remove(id);
        BELO_UNTIL.remove(id);
        BELO_WALL.remove(id);
        BELO_PASSED.remove(id);
        MONK_UNTIL.remove(id);
        d.remove("LeopardUntil"); // sem o cansaço do fim
        NewSkills.cancel(p);
        ModeSkills.cancel(p);
        DemonSkill.cancel(p);
        DribblerSkill.cancel(p);
        EgoistSkill.cancel(p);
        VampireSkill.cancel(p);
        UmberSkill.cancel(p);
        SecondSkill.cancel(p);
        SpeedsterSkill.cancel(p);
        BlockerSkill.cancel(p);
        MasterSkills.cancel(p);
        BossSkill.cancel(p);
        RookEntity rook = ROOKS.remove(id);
        if (rook != null && !rook.isRemoved()) {
            rook.crash();
        }
        d.remove("Copied");
        d.remove("UltRunning");
        setUlt(p, 0.0F);
    }

    public static void forget(UUID id) {
        DASH_CD.remove(id);
        KICK_CD.remove(id);
        TACKLE_CD.remove(id);
        PASS_CD.remove(id);
        Keeper.forget(id);
        MOTION.remove(id);
        DESTROYER_UNTIL.remove(id);
        LION_UNTIL.remove(id);
        VISION_SYNCED.remove(id);
        DRIBBLE_CD.remove(id);
        DRIBBLE_UNTIL.remove(id);
        DRIBBLE_FROM.remove(id);
        LION_AURA_UNTIL.remove(id);
        LAST_POS.remove(id);
        FX_SENT.remove(id);
        LEOPARD_STEAL_CD.remove(id);
        EMPEROR_UNTIL.remove(id);
        SHARK_UNTIL.remove(id);
        BELO_UNTIL.remove(id);
        BELO_WALL.remove(id);
        BELO_PASSED.remove(id);
        MONK_UNTIL.remove(id);
        RITUAL.remove(id);
        HALO_SPIN.remove(id);
        NINJA_UNTIL.remove(id);
        ROOKS.remove(id);
        NewSkills.forget(id);
        ModeSkills.forget(id);
        DemonSkill.forget(id);
        DribblerSkill.forget(id);
        EgoistSkill.forget(id);
        Speech.forget(id);
        VampireSkill.forget(id);
        UmberSkill.forget(id);
        SecondSkill.forget(id);
        SpeedsterSkill.forget(id);
        BlockerSkill.forget(id);
        MasterSkills.forget(id);
        BossSkill.forget(id);
        EgoSkill.forget(id);
    }

    /** Aviso na tela dele. O Jogador NPC não tem tela: não faz nada. */
    static void msg(LivingEntity e, String key, Object... args) {
        if (e instanceof ServerPlayer p) {
            p.displayClientMessage(Component.translatable(key, args), true);
        }
    }

    /** Todos os que jogam neste mundo: os jogadores e os NPC "Jogador". */
    static List<? extends LivingEntity> footballers(ServerLevel level) {
        if (PlayerNpc.LOADED.isEmpty()) {
            return level.players();
        }
        List<LivingEntity> all = new ArrayList<>(level.players());
        for (PlayerNpc npc : PlayerNpc.LOADED) {
            if (npc.level() == level && npc.isAlive()) {
                all.add(npc);
            }
        }
        return all;
    }

    /** O jogador (de qualquer mundo) ou o NPC "Jogador" com este id. */
    @Nullable
    static LivingEntity footballer(ServerLevel level, @Nullable UUID id) {
        if (id == null) {
            return null;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
        return player != null ? player : level.getEntity(id) instanceof PlayerNpc npc ? npc : null;
    }

    static boolean ready(Map<UUID, Long> cooldowns, ServerPlayer p, int ticks) {
        long now = p.level().getGameTime();
        Long last = cooldowns.get(p.getUUID());
        if (last != null && now - last < ticks) {
            return false;
        }
        cooldowns.put(p.getUUID(), now);
        return true;
    }

    // ----------------------------------------------------------------- dash

    /** Direção no chão a partir de para onde ele olha. forward: 1 frente, -1 trás; strafe: 1 esquerda, -1 direita. */
    static Vec3 direction(ServerPlayer p, int forward, int strafe) {
        double yaw = Math.toRadians(p.getYRot());
        Vec3 fwd = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
        Vec3 left = new Vec3(Math.cos(yaw), 0.0D, Math.sin(yaw));
        return fwd.scale(forward).add(left.scale(strafe)).normalize();
    }

    /** forward: 1 frente, -1 trás; strafe: 1 esquerda, -1 direita. */
    public static void dash(ServerPlayer p, int forward, int strafe) {
        forward = Mth.clamp(forward, -1, 1);
        strafe = Mth.clamp(strafe, -1, 1);
        if (MasterSkills.held(p)) {
            return;
        }
        if (forward == 0 && strafe != 0 && Keeper.inStance(p)) { // goleiro na postura defensiva: reposicionamento
            Keeper.sidestep(p, strafe);
            return;
        }
        if (!hasBoots(p) || p.isSpectator() || onRook(p) || MOTION.containsKey(p.getUUID()) || !p.onGround()) {
            return;
        }
        if ((forward == 0 && strafe == 0) || !ready(DASH_CD, p, FutebolConfig.DASH_COOLDOWN.get())) {
            return;
        }
        Vec3 dir = direction(p, forward, strafe).scale(FutebolConfig.DASH_SPEED.get());
        p.setDeltaMovement(dir.x, Math.max(p.getDeltaMovement().y, 0.1D), dir.z);
        p.hurtMarked = true;
        ServerLevel level = p.serverLevel();
        level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1D, p.getZ(), 8, 0.2D, 0.05D, 0.2D, 0.02D);
        level.playSound(null, p.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    // -------------------------------------------------------------- carrinho

    /** Carrinho (F). O parâmetro ctrl vem do pacote e não muda mais nada. */
    public static void tackle(ServerPlayer p, boolean ctrl) {
        if (!hasBoots(p) || p.isSpectator() || onRook(p) || MasterSkills.held(p) || !ready(TACKLE_CD, p, FutebolConfig.TACKLE_COOLDOWN.get())) {
            return;
        }
        long now = p.level().getGameTime();
        Vec3 look = p.getLookAngle();
        Vec3 fwd = new Vec3(look.x, 0.0D, look.z).normalize();
        double speed = FutebolConfig.SLIDE_SPEED.get();
        Motion motion = new Motion(now + FutebolConfig.SLIDE_TICKS.get(), true, false);
        motion.last = p.position();
        MOTION.put(p.getUUID(), motion);
        p.setDeltaMovement(fwd.x * speed, p.getDeltaMovement().y, fwd.z * speed);
        p.hurtMarked = true;
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 0.9F);
    }

    /** O carrinho só rouba se o corpo (pernas) realmente bater na bola, inclusive no trajeto entre dois ticks. */
    private static boolean tackleTouch(ServerPlayer p, Motion m) {
        AABB body = p.getBoundingBox();
        AABB legs = new AABB(body.minX, body.minY, body.minZ, body.maxX, body.minY + 0.7D, body.maxZ);
        Vec3 back = (m.last == null ? p.position() : m.last).subtract(p.position());
        if (back.lengthSqr() > 16.0D) {
            back = Vec3.ZERO; // foi teleportado (gol, partida): o caminho não conta
        }
        AABB swept = legs.minmax(legs.move(back));
        if (!DRIBBLE_UNTIL.isEmpty() || DribblerSkill.any() || MasterSkills.anyDancer()) {
            for (ServerPlayer other : p.serverLevel().players()) {
                if (other != p && !Teams.sameTeam(p, other) && swept.intersects(other.getBoundingBox()) && conducts(other) && MasterSkills.trip(other, p)) {
                    return true; // carrinho no corpo do Dançarino: quem dança é ele
                }
                if (other != p && (isDribbling(other) || DribblerSkill.flowing(other)) && !Teams.sameTeam(p, other) && swept.intersects(other.getBoundingBox()) && conducts(other)) {
                    dodged(other, p); // o carrinho acertou o corpo de quem estava driblando
                    return true;
                }
            }
        }
        for (BallEntity ball : p.serverLevel().getEntitiesOfClass(BallEntity.class, swept)) {
            if (ball.isDead() || p.getUUID().equals(ball.getController()) || ball.getHolder() != null) {
                continue; // na mão do goleiro não dá para tirar no carrinho
            }
            LivingEntity owner = footballer(p.serverLevel(), ball.getController());
            if (owner instanceof ServerPlayer rival && !Teams.sameTeam(p, rival) && MasterSkills.trip(rival, p)) {
                return true;
            }
            if (owner instanceof ServerPlayer rival && (isDribbling(rival) || (DribblerSkill.flowing(rival) && !Teams.sameTeam(p, rival)))) {
                dodged(rival, p);
                return true;
            }
            if (owner != null && DemonSkill.safe(owner.getUUID(), p.level().getGameTime())) {
                msg(p, "message.futebol.demon_safe", owner.getDisplayName());
                return true;
            }
            if (ball.isProtectedFrom(p)) {
                msg(p, "message.futebol.protected");
            } else {
                ball.stolenBy(p);
                p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.9F, 1.2F);
            }
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- drible

    /** Drible (Q): por um instante, nem carrinho nem trombada tiram a bola dele. */
    public static void dribble(ServerPlayer p) {
        if (!hasBoots(p) || !p.isAlive() || p.isSpectator() || onRook(p) || MasterSkills.held(p) || MOTION.containsKey(p.getUUID())
                || !ready(DRIBBLE_CD, p, FutebolConfig.DRIBBLE_COOLDOWN.get())) {
            return;
        }
        DRIBBLE_UNTIL.put(p.getUUID(), p.level().getGameTime() + FutebolConfig.DRIBBLE_TICKS.get());
        DRIBBLE_FROM.put(p.getUUID(), p.position());
        DribblerSkill.dribbled(p);
        if (Speech.dribbles(p) && conducts(p)) {
            Speech.ole(p);
        }
        p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1D, p.getZ(), 5, 0.25D, 0.03D, 0.25D, 0.02D);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WOOL_STEP, SoundSource.PLAYERS, 1.0F, 1.5F);
    }

    /** Está com a bola no pé? */
    private static boolean conducts(ServerPlayer p) {
        return !p.serverLevel().getEntitiesOfClass(BallEntity.class, p.getBoundingBox().inflate(3.0D),
                b -> p.getUUID().equals(b.getController())).isEmpty();
    }

    static boolean isDribbling(ServerPlayer p) {
        Long until = DRIBBLE_UNTIL.get(p.getUUID());
        return until != null && p.level().getGameTime() <= until;
    }

    /** Escapou de um carrinho driblando: um empurrãozinho para onde ele já ia. */
    static void dodged(ServerPlayer p, ServerPlayer tackler) {
        Vec3 from = DribblerSkill.dodging(p, tackler); // no fluxo do Monstro ele não apertou nada: vale por onde vinha
        if (from != null) {
            DRIBBLE_FROM.put(p.getUUID(), from);
        }
        // continua seguro até sair de perto de quem deu o carrinho
        DRIBBLE_UNTIL.put(p.getUUID(), p.level().getGameTime() + FutebolConfig.DRIBBLE_TICKS.get());
        Vec3 dir = p.position().subtract(DRIBBLE_FROM.getOrDefault(p.getUUID(), p.position())).multiply(1.0D, 0.0D, 1.0D);
        dir = dir.lengthSqr() < 9.0E-4D || dir.lengthSqr() > 64.0D ? direction(p, 1, 0) : dir.normalize();
        p.setDeltaMovement(dir.x * 0.35D, p.getDeltaMovement().y, dir.z * 0.35D);
        p.hurtMarked = true;
        msg(p, "message.futebol.dribbled");
        if (Speech.dribbles(p)) {
            Speech.ole(p);
        }
        msg(tackler, "message.futebol.got_dribbled", p.getDisplayName());
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 1.0F, 1.5F);
    }

    private static boolean stealBall(ServerPlayer p, double reach) {
        BallEntity ball = nearestBall(p, reach);
        if (ball == null) {
            return false;
        }
        if (ball.isProtectedFrom(p)) {
            msg(p, "message.futebol.protected");
            return true; // tentou e a bola é protegida: encerra a tentativa
        }
        ball.stolenBy(p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.9F, 1.2F);
        return true;
    }

    // -------------------------------------------------------- goleiro e animações

    /** Goleiro no meio de um carrinho ou mergulho. */
    public static boolean isDiving(UUID id) {
        Motion m = MOTION.get(id);
        return m != null && m.dive;
    }

    static boolean isMoving(UUID id) {
        return MOTION.containsKey(id);
    }

    static void startDive(ServerPlayer p, int ticks) {
        MOTION.put(p.getUUID(), new Motion(p.level().getGameTime() + ticks, false, true));
    }

    /** Toca uma animação (constantes de ClientAnimData) no jogador, para quem estiver vendo ele. */
    public static void animate(ServerPlayer p, int type) {
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new AnimationPacket(p.getId(), type));
    }

    // ------------------------------------------------------------ chute e passe

    public static BallEntity nearestBall(ServerPlayer p, double reach) {
        BallEntity best = null;
        double bestDist = reach * reach;
        for (BallEntity b : p.serverLevel().getEntitiesOfClass(BallEntity.class, p.getBoundingBox().inflate(reach))) {
            if (b.isDead()) {
                continue;
            }
            double d = b.distanceToSqr(p);
            if (d <= bestDist) {
                bestDist = d;
                best = b;
            }
        }
        return best;
    }

    /** Bola para chutar ou passar: a que está com ele ou, se não tiver nenhuma, a livre mais perto do pé. */
    static BallEntity playableBall(ServerPlayer p) {
        BallEntity best = null;
        double reach = FutebolConfig.KICK_REACH.get();
        double bestDist = reach * reach;
        for (BallEntity b : p.serverLevel().getEntitiesOfClass(BallEntity.class, p.getBoundingBox().inflate(3.0D))) {
            if (b.isDead() || b.isGrabbed()) {
                continue;
            }
            if (p.getUUID().equals(b.getHolder()) || p.getUUID().equals(b.getController())) {
                return b;
            }
            double d = b.distanceToSqr(p);
            if (d <= bestDist && b.getHolder() == null && b.getController() == null) {
                bestDist = d;
                best = b;
            }
        }
        return best;
    }

    /** Bola no pé (não na mão) do aliado mais perto, se estiver ao alcance de um passo. */
    private static BallEntity allyBall(ServerPlayer p) {
        BallEntity best = null;
        double bestDist = 2.5D * 2.5D;
        for (BallEntity b : p.serverLevel().getEntitiesOfClass(BallEntity.class, p.getBoundingBox().inflate(3.0D))) {
            if (b.isDead() || b.isPassenger() || b.getController() == null || b.getHolder() != null) {
                continue;
            }
            LivingEntity owner = footballer(p.serverLevel(), b.getController());
            double d = b.distanceToSqr(p);
            if (owner != null && isAlly(p, owner) && d <= bestDist) {
                bestDist = d;
                best = b;
            }
        }
        return best;
    }

    public static void kick(ServerPlayer p, int chargeTicks, boolean lob, float spin) {
        if (!hasBoots(p) || p.isSpectator() || onRook(p) || MasterSkills.held(p) || !ready(KICK_CD, p, 6)) {
            return;
        }
        MasterSkills.kicked(p);
        long now = p.level().getGameTime();
        BallEntity ball = playableBall(p);
        if (!lob && isLionArmed(p.getUUID(), now) && (ball == null || !p.getUUID().equals(ball.getController()))) {
            BallEntity fromAlly = allyBall(p); // Leão: tira a bola do pé do amigo para dar o chutão
            ball = fromAlly != null ? fromAlly : ball;
        }
        if (ball == null) {
            return;
        }
        double t = Mth.clamp(chargeTicks / (double) FutebolConfig.CHARGE_FULL_TICKS.get(), 0.0D, 1.0D);
        double speed = Mth.lerp(t, FutebolConfig.KICK_MIN_SPEED.get(), FutebolConfig.KICK_MAX_SPEED.get());
        boolean mage = !lob && NewSkills.takeSuperShot(p); // super chute dado pelo Mago: vai antes dos outros porque dura pouco
        boolean lion = !lob && !mage && isLionArmed(p.getUUID(), now); // o chute por cima não gasta o chute do Leão
        if (lion) {
            speed = FutebolConfig.LION_SPEED.get();
            LION_UNTIL.remove(p.getUUID());
            sync(p);
        }
        if (mage) {
            speed = FutebolConfig.MAGE_SHOT_SPEED.get();
        }
        boolean emperor = !lob && !lion && !mage && isArmed(EMPEROR_UNTIL, p.getUUID(), now);
        if (emperor) {
            speed = FutebolConfig.EMPEROR_SPEED.get();
            EMPEROR_UNTIL.remove(p.getUUID());
            sync(p);
        }
        Vec3 look = p.getLookAngle();
        Vec3 dir = new Vec3(look.x, Math.max(look.y, 0.04D), look.z).normalize();
        if (lob) { // sobe em arco: a direção vem da mira, a inclinação é fixa
            speed = Mth.lerp(t, FutebolConfig.LOB_MIN_SPEED.get(), FutebolConfig.LOB_MAX_SPEED.get());
            speed *= 0.6D / FutebolConfig.BALL_SPEED_SCALE.get(); // mantém altura para passar por cima
            double angle = Math.toRadians(FutebolConfig.LOB_ANGLE.get());
            double yaw = Math.toRadians(p.getYRot());
            dir = new Vec3(-Math.sin(yaw) * Math.cos(angle), Math.sin(angle), Math.cos(yaw) * Math.cos(angle));
        }
        if (!lob && !emperor && !mage) { // chute normal: sai do pé e sobe em curva até a mira
            double scale = FutebolConfig.BALL_SPEED_SCALE.get();
            dir = aimVelocity(p, ball, speed * scale);
            speed = 1.0D / scale; // dir já é a velocidade final
        }
        if (!lion && !emperor && !mage && isLeopardActive(p, now)) { // chute potente do Leopardo
            speed *= FutebolConfig.LEOPARD_KICK_BOOST.get();
        }
        if (!lion && !emperor && !mage && EgoistSkill.active(p.getUUID(), now)) {
            speed *= FutebolConfig.EGOIST_KICK_BOOST.get();
        }
        if (!lion && !emperor && !mage && NewSkills.jokerActive(p.getUUID(), now) && NewSkills.nearGoal(p)) { // Coringa perto do gol
            speed *= FutebolConfig.JOKER_GOAL_BOOST.get();
        }
        if (!lion && !emperor && !mage) { // Perfect Body e o modo do Chefe do time
            speed *= MasterSkills.kick(p, now) * BossSkill.kick(p);
        }
        ball.setOnGround(false); // sem atrito do chão no primeiro tick
        ball.launch(dir.scale(speed), p, lion);
        if (!lion && !emperor && !mage && MasterSkills.body(p.getUUID(), now)) {
            ball.startZigzag();
        }
        DemonSkill.kicked(p, ball); // antes dos efeitos do chute: a bola invisível não pode soltar nenhum
        if (emperor) { // sai reto, sem curva
            ball.startEmperor();
        } else if (mage) {
            ball.startMageShot();
        } else if (Float.isFinite(spin)) { // efeito: puxa a bola para o lado onde a bolinha estava
            double yaw = Math.toRadians(p.getYRot());
            double angle = Math.toRadians(spin);
            double side = Math.sin(angle);
            double up = FutebolConfig.BALL_CURVE.get(); // para cima não muda: mais que isso venceria a gravidade e a bola sumiria no céu
            side *= isDestroyerActive(p.getUUID(), now) ? FutebolConfig.DESTROYER_CURVE.get() : up;
            ball.setCurve(new Vec3(-Math.cos(yaw) * side, Math.cos(angle) * up, -Math.sin(yaw) * side));
        }

        animate(p, ClientAnimData.KICK);
        if (lion) {
            LION_AURA_UNTIL.put(p.getUUID(), now + 60L);
        }
        ServerLevel level = p.serverLevel();
        level.playSound(null, p.blockPosition(), lion ? SoundEvents.BLAZE_SHOOT : SoundEvents.PLAYER_ATTACK_STRONG,
                SoundSource.PLAYERS, 1.0F, lion ? 0.6F : (float) (1.4D - t * 0.5D));
        if (!ball.isHidden()) {
            level.sendParticles(ParticleTypes.CLOUD, ball.getX(), ball.getY() + 0.2D, ball.getZ(), 6, 0.15D, 0.1D, 0.15D, 0.03D);
        }
    }

    /**
     * Velocidade para a bola subir do pé até o ponto da mira, sem passar acima dele.
     * Repete a conta da física da bola (gravidade 0.04 e resistência do ar) em BallEntity.
     */
    private static Vec3 aimVelocity(ServerPlayer p, BallEntity ball, double speed) {
        Vec3 look = p.getLookAngle();
        HitResult hit = p.pick(30.0D, 1.0F, false);
        // mirando no vazio: considera um ponto 12 blocos à frente
        Vec3 target = hit.getType() == HitResult.Type.MISS ? p.getEyePosition().add(look.scale(12.0D)) : hit.getLocation();
        Vec3 from = ball.position().add(0.0D, ball.getBbHeight() / 2.0D, 0.0D);

        double yaw = Math.toRadians(p.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
        Vec3 flat = new Vec3(target.x - from.x, 0.0D, target.z - from.z);
        double dist = flat.length();
        Vec3 dir;
        if (dist < 1.0D || flat.dot(forward) <= 0.0D) { // mirando no próprio pé
            dir = forward;
            dist = 1.0D;
        } else {
            dir = flat.scale(1.0D / dist);
        }

        double height = target.y - from.y;
        double air = FutebolConfig.BALL_AIR_DRAG.get();
        // ticks para a bola chegar no alto da curva
        int apex = Math.max(1, (int) Math.round(Math.sqrt(2.0D * Math.max(height, 0.0D) / 0.04D)));

        int ticks = 0;
        double sum = 0.0D;
        double drag = 1.0D;
        while (ticks < apex && sum * speed < dist) {
            drag *= air;
            sum += drag;
            ticks++;
        }
        // chute forte: chega na mira; chute fraco: sobe até a altura da mira e cai antes
        double horizontal = sum * speed >= dist ? dist / sum : speed;
        if (sum * speed >= dist) {
            apex = ticks;
        }

        double rise = 0.0D; // quanto sobe por unidade de velocidade inicial
        double fall = 0.0D; // quanto a gravidade puxa para baixo
        double up = 1.0D;
        double gravity = 0.0D;
        for (int i = 0; i < apex; i++) {
            up *= 0.99D;
            rise += up;
            gravity = (gravity - 0.04D) * 0.99D;
            fall += gravity;
        }
        double vertical = height <= 0.0D ? 0.0D : Mth.clamp((height - fall) / rise, 0.0D, 1.8D);
        return new Vec3(dir.x * horizontal, vertical, dir.z * horizontal);
    }

    /** Só larga a bola que o jogador está conduzindo ou segurando, sem chutar. */
    public static void drop(ServerPlayer p) {
        if (p.isSpectator() || MasterSkills.held(p)) {
            return;
        }
        for (BallEntity ball : p.serverLevel().getEntitiesOfClass(BallEntity.class, p.getBoundingBox().inflate(4.0D))) {
            if (p.getUUID().equals(ball.getController()) || p.getUUID().equals(ball.getHolder())) {
                ball.drop(p);
                return;
            }
        }
    }

    /** Cabeçada: no ar, com a bola solta na altura da cabeça, manda para onde está olhando. */
    public static void header(ServerPlayer p) {
        if (!hasBoots(p) || p.isSpectator() || onRook(p) || MasterSkills.held(p) || p.onGround()) {
            return;
        }
        for (BallEntity ball : p.serverLevel().getEntitiesOfClass(BallEntity.class, p.getBoundingBox().inflate(2.0D))) {
            if (ball.isDead() || ball.isGrabbed() || ball.getController() != null || ball.getHolder() != null
                    || ball.getBoundingBox().getCenter().distanceTo(p.getEyePosition()) > 1.8D
                    || !ready(KICK_CD, p, 6)) {
                continue;
            }
            Vec3 look = p.getLookAngle();
            ball.launch(new Vec3(look.x, Math.max(look.y, -0.3D) + 0.1D, look.z).normalize().scale(1.7D), p, false);
            animate(p, ClientAnimData.KICK);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.1F);
            p.serverLevel().sendParticles(ParticleTypes.CRIT, ball.getX(), ball.getY() + 0.3D, ball.getZ(), 10, 0.2D, 0.2D, 0.2D, 0.2D);
            return;
        }
    }

    public static void pass(ServerPlayer p) {
        if (!hasBoots(p) || p.isSpectator() || onRook(p) || MasterSkills.held(p) || !ready(PASS_CD, p, 8)) {
            return;
        }
        BallEntity ball = playableBall(p);
        if (ball == null) {
            return;
        }
        if (NewSkills.magePass(p, ball)) {
            sync(p);
            return;
        }
        if (!isArmed(SHARK_UNTIL, p.getUUID(), p.level().getGameTime()) && DribblerSkill.pass(p, ball)) {
            return;
        }
        if (!isArmed(SHARK_UNTIL, p.getUUID(), p.level().getGameTime()) && SecondSkill.pass(p, ball)) {
            return;
        }
        LivingEntity ally = nearestAlly(p, 60.0D);
        if (ally == null) {
            msg(p, "message.futebol.no_ally");
            return;
        }
        long now = p.level().getGameTime();
        if (isArmed(SHARK_UNTIL, p.getUUID(), now)) {
            SHARK_UNTIL.remove(p.getUUID());
            ball.startShark(p, ally);
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,
                    FutebolConfig.SHARK_BUFF_SECONDS.get() * 20, 1, false, true)); // amplificador 1 = Velocidade II
            animate(p, ClientAnimData.KICK);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 0.9F, 1.1F);
            sync(p);
            return;
        }
        if (DemonSkill.pass(p, ball)) {
            return;
        }
        arcPass(p, ball, ally);
    }

    /** Passe em arco que cai no pé do aliado. */
    private static void arcPass(ServerPlayer p, BallEntity ball, LivingEntity ally) {
        Vec3 to = ally.position().subtract(ball.position());
        double dist = Math.sqrt(to.x * to.x + to.z * to.z);
        if (dist < 0.01D) {
            return;
        }
        int ticks = passTicks(to);
        ball.setOnGround(false); // sem atrito do chão no primeiro tick
        ball.launch(Keeper.arc(to, ticks).scale(1.0D / FutebolConfig.BALL_SPEED_SCALE.get()), p, false);
        ball.passTo(ally);
        animate(p, ClientAnimData.KICK);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 0.8F, 1.3F);
    }

    /** Tempo de voo do passe: mais forte que um passe rasteiro, num arco que cai no pé do aliado. */
    static int passTicks(Vec3 to) {
        double dist = to.horizontalDistance();
        int ticks = Math.max(2, (int) Math.round(Math.min(dist / 0.85D, 4.0D + dist * 0.58D)));
        return Math.max(ticks, (int) Math.ceil(4.2D * Math.sqrt(Math.abs(to.y)))); // aliado bem mais alto: sobe com calma, sem virar foguete
    }

    static boolean isAlly(ServerPlayer p, LivingEntity other) {
        return other != p && other.isAlive() && !other.isSpectator() && Teams.sameTeam(p, other);
    }

    static LivingEntity nearestAlly(ServerPlayer p, double range) {
        LivingEntity best = null;
        double bestDist = range * range;
        for (LivingEntity other : footballers(p.serverLevel())) {
            if (!isAlly(p, other)) {
                continue;
            }
            double d = other.distanceToSqr(p);
            if (d <= bestDist) {
                bestDist = d;
                best = other;
            }
        }
        return best;
    }

    // -------------------------------------------------------------------- ULT

    /** O goleiro sem chuteiras só pode usar a ULT do Guardião (escolhida ou copiada). */
    private static boolean canUlt(ServerPlayer p) {
        if (hasBoots(p)) {
            return true;
        }
        CompoundTag d = data(p);
        return Keeper.is(p) && (gloveSkill(skill(p)) || (d.contains("Copied") && gloveSkill(FootballSkill.byId(d.getInt("Copied"))))
                || UmberSkill.active(p.getUUID(), p.level().getGameTime()));
    }

    /** Skills que o goleiro usa mesmo sem chuteiras. */
    private static boolean gloveSkill(FootballSkill skill) {
        return skill == FootballSkill.GUARDIAN || skill == FootballSkill.UMBER;
    }

    public static void useUlt(ServerPlayer p) {
        if (!canUlt(p) || p.isSpectator() || onRook(p) || MasterSkills.held(p)) {
            return;
        }
        if (data(p).contains("UltRunning") && data(p).getInt("UltRunning") == FootballSkill.JOKER.ordinal()
                && NewSkills.jokerActive(p.getUUID(), p.level().getGameTime())) {
            NewSkills.jokerDash(p); // no modo da Carta Coringa, cada R é uma investida
            return;
        }
        if (data(p).contains("UltRunning") && data(p).getInt("UltRunning") == FootballSkill.UMBER.ordinal()
                && Keeper.is(p) && UmberSkill.active(p.getUUID(), p.level().getGameTime())) {
            UmberSkill.magicHand(p); // goleiro no modo do Umber: cada R é uma Mão Mágica
            return;
        }
        FootballSkill skill = skill(p);
        if (skill == null) {
            msg(p, "message.futebol.no_skill");
            return;
        }
        boolean copy = skill == FootballSkill.CHAMELEON && data(p).contains("Copied");
        if (MasterSkills.is(copy ? FootballSkill.byId(data(p).getInt("Copied")) : skill) && Ranked.noMasters(p)) {
            msg(p, "message.futebol.master_ranked");
            return;
        }
        if (data(p).contains("UltRunning")) {
            msg(p, "message.futebol.ult_active");
            return;
        }
        if (ult(p) < 99.9F) {
            msg(p, "message.futebol.ult_not_ready");
            return;
        }
        if (skill == FootballSkill.CHAMELEON) {
            useChameleon(p);
            return;
        }
        boolean ok = switch (skill) {
            case COBRA -> castCobra(p);
            case CHAMELEON -> false; // tratado acima
            case DESTROYER -> castDestroyer(p);
            case LION -> castLion(p);
            case LEOPARD -> castLeopard(p);
            case STREET -> castStreet(p);
            case EMPEROR -> castEmperor(p);
            case SHARK -> castShark(p);
            case CROW -> castCrow(p);
            case DRAGON -> castDragon(p);
            case NINJA -> castNinja(p);
            case BELO -> castBelo(p);
            case MONK -> castMonk(p);
            case GOTHAM -> castGotham(p);
            case JOKER -> NewSkills.castJoker(p);
            case GUARDIAN -> NewSkills.castGuardian(p);
            case MAGE -> NewSkills.castMage(p);
            case GENERAL -> NewSkills.castGeneral(p);
            case ZOMBIE -> ModeSkills.castZombie(p);
            case GENIUS -> ModeSkills.castGenius(p);
            case GHOUL -> ModeSkills.castGhoul(p);
            case DEMON -> DemonSkill.cast(p);
            case DRIBBLER -> DribblerSkill.cast(p);
            case EGOIST -> EgoistSkill.cast(p);
            case VAMPIRE -> VampireSkill.cast(p);
            case UMBER -> UmberSkill.cast(p);
            case SECOND -> SecondSkill.cast(p);
            case SPEEDSTER -> SpeedsterSkill.cast(p);
            case EGO -> EgoSkill.cast(p);
            case BLOCKER -> BlockerSkill.cast(p);
            case BEST -> MasterSkills.castBest(p);
            case BOSS -> BossSkill.cast(p);
            case BODY -> MasterSkills.castBody(p);
            case DANCER -> MasterSkills.castDancer(p);
        };
        if (ok) {
            ultUsed(p, skill);
            Speech.ult(p, skill);
        }
    }

    /** Cobra: teleporta até a bola solta e domina ela (como o Corvo), deixa o adversário mais próximo lento e passa para o aliado mais próximo. */
    private static boolean castCobra(ServerPlayer p) {
        BallEntity ball = looseBall(p, FutebolConfig.COBRA_RANGE.get(), false);
        if (ball == null) {
            msg(p, "message.futebol.no_loose_ball");
            return false;
        }
        teleportToBall(p, ball, 0.7D, 0.0D);
        ball.stolenBy(p);
        LivingEntity rival = null;
        double best = 8.0D * 8.0D;
        for (LivingEntity other : footballers(p.serverLevel())) {
            double d = other.distanceToSqr(p);
            if (d <= best && other != p && other.isAlive() && !other.isSpectator() && !Teams.sameTeam(p, other)) {
                best = d;
                rival = other;
            }
        }
        if (rival != null) {
            rival.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FutebolConfig.COBRA_SLOW_SECONDS.get() * 20, 4, false, true)); // 4 = Lentidão V
        }
        LivingEntity ally = nearestAlly(p, 60.0D);
        Vec3 aim = ally == null ? direction(p, 1, 0) : ally.position().subtract(p.position());
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), new CobraPacket(p.position(), aim));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.CAT_HISS, SoundSource.PLAYERS, 1.5F, 0.6F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6F, 0.7F);
        if (ally == null) {
            msg(p, "message.futebol.cobra_alone"); // sem ninguém para receber, fica com ela
        } else {
            arcPass(p, ball, ally);
        }
        return true;
    }

    /** Camaleão: o primeiro R copia (fica azul), o segundo usa a skill copiada. */
    private static void useChameleon(ServerPlayer p) {
        CompoundTag d = data(p);
        if (d.contains("Copied")) {
            FootballSkill copied = FootballSkill.byId(d.getInt("Copied"));
            boolean ok = copied != null && switch (copied) {
                case COBRA -> castCobra(p);
                case DESTROYER -> castDestroyer(p);
                case LION -> castLion(p);
                case LEOPARD -> castLeopard(p);
                case STREET -> castStreet(p);
                case EMPEROR -> castEmperor(p);
                case SHARK -> castShark(p);
                case CROW -> castCrow(p);
                case DRAGON -> castDragon(p);
                case NINJA -> castNinja(p);
                case BELO -> castBelo(p);
                case MONK -> castMonk(p);
                case GOTHAM -> castGotham(p);
                case JOKER -> NewSkills.castJoker(p);
                case GUARDIAN -> NewSkills.castGuardian(p);
                case MAGE -> NewSkills.castMage(p);
                case GENERAL -> NewSkills.castGeneral(p);
                case ZOMBIE -> ModeSkills.castZombie(p);
                case GENIUS -> ModeSkills.castGenius(p);
                case GHOUL -> ModeSkills.castGhoul(p);
                case DEMON -> DemonSkill.cast(p);
                case DRIBBLER -> DribblerSkill.cast(p);
                case EGOIST -> EgoistSkill.cast(p);
                case VAMPIRE -> VampireSkill.cast(p);
                case UMBER -> UmberSkill.cast(p);
                case SECOND -> SecondSkill.cast(p);
                case SPEEDSTER -> SpeedsterSkill.cast(p);
                case EGO -> EgoSkill.cast(p);
                case BLOCKER -> BlockerSkill.cast(p);
                case BEST -> MasterSkills.castBest(p);
                case BOSS -> BossSkill.cast(p);
                case BODY -> MasterSkills.castBody(p);
                case DANCER -> MasterSkills.castDancer(p);
                case CHAMELEON -> false;
            };
            if (ok) {
                d.remove("Copied");
                ultUsed(p, copied);
                Speech.ult(p, copied);
            }
            return;
        }
        ServerPlayer target = lookTarget(p, 30.0D);
        if (target == null) {
            msg(p, "message.futebol.no_target");
            return;
        }
        FootballSkill copied = skill(target);
        if (copied == null || copied == FootballSkill.CHAMELEON) {
            msg(p, "message.futebol.cant_copy");
            return;
        }
        d.putInt("Copied", copied.ordinal());
        Speech.ult(p, FootballSkill.CHAMELEON);
        msg(p, "message.futebol.copied", Component.translatable(copied.key()));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.6F);
    }

    /** Destruidor: fluxo com Velocidade III, visão azul escura, a bola brilhando e chutes com muita curva. */
    private static boolean castDestroyer(ServerPlayer p) {
        int seconds = FutebolConfig.DESTROYER_SECONDS.get();
        long now = p.level().getGameTime();
        DESTROYER_UNTIL.put(p.getUUID(), now + seconds * 20L);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, seconds * 20,
                FutebolConfig.DESTROYER_SPEED_LEVEL.get() - 1, false, true));
        msg(p, "message.futebol.destroyer_on");
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.5F, 1.6F);
        SkillFx.destroyerBurst(p);
        sync(p);
        return true;
    }

    /** Leão: o próximo chute é o super chute. */
    private static boolean castLion(ServerPlayer p) {
        long now = p.level().getGameTime();
        LION_UNTIL.put(p.getUUID(), now + FutebolConfig.LION_ARMED_SECONDS.get() * 20L);
        msg(p, "message.futebol.lion_ready");
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BLAZE_AMBIENT, SoundSource.PLAYERS, 1.0F, 0.6F);
        sync(p);
        return true;
    }

    /** Leopardo: muito rápido e toma a bola ao encostar; depois fica lento. */
    private static boolean castLeopard(ServerPlayer p) {
        int ticks = FutebolConfig.LEOPARD_SECONDS.get() * 20;
        data(p).putLong("LeopardUntil", p.level().getGameTime() + ticks);
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        p.removeEffect(MobEffects.MOVEMENT_SPEED);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 4, false, true)); // 1 nível acima do Estilo de Rua
        msg(p, "message.futebol.leopard_on");
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PHANTOM_SWOOP, SoundSource.PLAYERS, 1.0F, 0.6F);
        sync(p);
        return true;
    }

    /** Estilo de Rua: cego, muito rápido, vê a bola brilhando e ninguém tira a bola dele. */
    private static boolean castStreet(ServerPlayer p) {
        int ticks = FutebolConfig.STREET_SECONDS.get() * 20;
        STREET_UNTIL.put(p.getUUID(), p.level().getGameTime() + ticks);
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 3, false, true));
        msg(p, "message.futebol.street_on");
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 0.7F);
        sync(p);
        return true;
    }

    /** Imperador: o próximo chute (botão de chute) é o super chute. */
    private static boolean castEmperor(ServerPlayer p) {
        return arm(p, EMPEROR_UNTIL, "message.futebol.emperor_ready", SoundEvents.BEACON_ACTIVATE);
    }

    /** Tubarão: o próximo passe vira o passe do tubarão. */
    private static boolean castShark(ServerPlayer p) {
        return arm(p, SHARK_UNTIL, "message.futebol.shark_ready", SoundEvents.PLAYER_SPLASH);
    }

    private static boolean arm(ServerPlayer p, Map<UUID, Long> map, String message, SoundEvent sound) {
        map.put(p.getUUID(), p.level().getGameTime() + FutebolConfig.ARMED_SECONDS.get() * 20L);
        msg(p, message);
        p.serverLevel().playSound(null, p.blockPosition(), sound, SoundSource.PLAYERS, 1.0F, 1.0F);
        sync(p);
        return true;
    }

    /** Corvo: teleporta até a bola que não está no pé nem na mão de ninguém e domina ela. */
    private static boolean castCrow(ServerPlayer p) {
        BallEntity ball = looseBall(p, FutebolConfig.CROW_RANGE.get(), false);
        if (ball == null) {
            msg(p, "message.futebol.no_loose_ball");
            return false;
        }
        Vec3 from = p.position();
        teleportToBall(p, ball, 0.7D, 0.0D);
        ball.stolenBy(p);
        SkillFx.crow(p, from);
        return true;
    }

    /** Dragão: teleporta até a bola no ar e chuta para onde o jogador está olhando. */
    private static boolean castDragon(ServerPlayer p) {
        BallEntity ball = looseBall(p, FutebolConfig.DRAGON_RANGE.get(), true);
        if (ball == null) {
            msg(p, "message.futebol.no_air_ball");
            return false;
        }
        Vec3 from = p.position();
        teleportToBall(p, ball, 0.6D, 0.8D);
        ball.setOnGround(false);
        ball.launch(p.getLookAngle().normalize().scale(FutebolConfig.DRAGON_SPEED.get()), p, false);
        animate(p, ClientAnimData.KICK);
        SkillFx.dragon(p, from, ball.position());
        return true;
    }

    /** Bola mais próxima que ninguém está conduzindo nem segurando. */
    private static BallEntity looseBall(ServerPlayer p, double range, boolean onlyAir) {
        BallEntity best = null;
        double bestDist = range * range;
        for (BallEntity b : p.serverLevel().getEntitiesOfClass(BallEntity.class, p.getBoundingBox().inflate(range))) {
            if (b.isDead() || b.isFiery() || b.getController() != null || b.getHolder() != null
                    || b.isProtectedFrom(p) || (onlyAir && b.onGround())) {
                continue;
            }
            double d = b.distanceToSqr(p);
            if (d <= bestDist) {
                bestDist = d;
                best = b;
            }
        }
        return best;
    }

    /** Coloca o jogador atrás da bola (em relação à mira), sem prender ele dentro de um bloco. */
    private static void teleportToBall(ServerPlayer p, BallEntity ball, double behind, double below) {
        double yaw = Math.toRadians(p.getYRot());
        Vec3 base = ball.position();
        Vec3 back = base.add(Math.sin(yaw) * behind, 0.0D, -Math.cos(yaw) * behind);
        Vec3[] options = {back.add(0.0D, -below, 0.0D), back, base.add(0.0D, -below, 0.0D), base};
        Vec3 target = base;
        for (Vec3 option : options) {
            Vec3 move = option.subtract(p.position());
            if (p.level().noCollision(p, p.getBoundingBox().move(move.x, move.y, move.z))) {
                target = option;
                break;
            }
        }
        p.teleportTo(target.x, target.y, target.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0.0F;
        p.hurtMarked = true;
    }

    /** Ninja: fumaça verde, invisibilidade e Velocidade I. */
    private static boolean castNinja(ServerPlayer p) {
        NINJA_UNTIL.put(p.getUUID(), p.level().getGameTime() + 14 * 20);
        SkillFx.smoke(p);
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 14 * 20, 0, false, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 14 * 20, 0, false, false, true));
        return true;
    }

    /** Muralha do Belo: onde ele pulou, para onde olhava e até que altura ela já subiu. */
    private static final class BeloWall {
        final Vec3 base;
        final float yaw;
        double top;

        BeloWall(Vec3 base, float yaw) {
            this.base = base;
            this.yaw = yaw;
            this.top = base.y;
        }
    }

    /** Belo: pulo alto sem dano de queda, roubando as bolas que chegam perto até pousar. */
    private static boolean castBelo(ServerPlayer p) {
        BELO_PASSED.remove(p.getUUID());
        BELO_UNTIL.put(p.getUUID(), p.level().getGameTime() + BELO_TICKS);
        BELO_WALL.put(p.getUUID(), new BeloWall(p.position(), p.getYRot()));
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, 0.95D, v.z);
        p.hurtMarked = true;
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1.0F, 1.2F);
        sync(p);
        return true;
    }

    public static boolean isBeloJumping(UUID id) {
        return BELO_UNTIL.containsKey(id);
    }

    private static void tickBelo(ServerPlayer p, long now) {
        Long until = BELO_UNTIL.get(p.getUUID());
        if (until == null) {
            return;
        }
        long age = BELO_TICKS - (until - now);
        if (now >= until || !p.isAlive() || !hasBoots(p) || (age > 8 && p.onGround())) {
            BELO_UNTIL.remove(p.getUUID());
            BELO_WALL.remove(p.getUUID());
            sync(p);
            return;
        }
        BeloWall wall = BELO_WALL.get(p.getUUID());
        if (wall != null && p.getY() > wall.top + 0.05D && p.getY() - wall.top < 6.0D) { // subindo: a muralha cresce junto
            SkillFx.beloWall(p.serverLevel(), wall.base, wall.yaw, wall.top, p.getY());
            wall.top = p.getY();
        }
        if (BELO_PASSED.contains(p.getUUID())) {
            return; // um passe por pulo
        }
        Vec3 center = p.position().add(0.0D, 0.9D, 0.0D);
        for (BallEntity ball : p.serverLevel().getEntitiesOfClass(BallEntity.class, p.getBoundingBox().inflate(3.0D))) {
            if (ball.isDead() || ball.isFiery() || ball.getHolder() != null || ball.isProtectedFrom(p)
                    || ball.position().distanceToSqr(center) > 9.0D || isMineOrTeammate(p, ball)) {
                continue;
            }
            ball.stolenBy(p);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 0.6F);
            beloHeader(p, ball);
            break;
        }
    }

    /** Cabeceia a bola recém-roubada para o aliado mais próximo. Sem aliado, o Belo fica com ela. */
    private static void beloHeader(ServerPlayer p, BallEntity ball) {
        LivingEntity ally = nearestAlly(p, 60.0D);
        if (ally == null) {
            return;
        }
        double yaw = Math.toRadians(p.getYRot());
        ball.setPos(p.getX() - Math.sin(yaw) * 0.5D, p.getEyeY(), p.getZ() + Math.cos(yaw) * 0.5D);
        Vec3 to = ally.position().subtract(ball.position());
        double dist = Math.sqrt(to.x * to.x + to.z * to.z);
        if (dist < 0.01D) {
            return;
        }
        double speed = Mth.clamp(0.5D + dist * 0.045D, 0.8D, 2.0D);
        Vec3 vel = new Vec3(to.x / dist * speed, 0.1D + dist * 0.012D, to.z / dist * speed)
                .scale(0.8D / FutebolConfig.BALL_SPEED_SCALE.get());
        ball.launch(vel, p, false);
        BELO_PASSED.add(p.getUUID());
        animate(p, ClientAnimData.KICK);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0F, 1.1F);
        p.serverLevel().sendParticles(ParticleTypes.CRIT, ball.getX(), ball.getY() + 0.3D, ball.getZ(), 10, 0.2D, 0.2D, 0.2D, 0.2D);
    }

    static boolean isMineOrTeammate(ServerPlayer p, BallEntity ball) {
        UUID owner = ball.getController();
        if (owner == null) {
            return false;
        }
        if (owner.equals(p.getUUID())) {
            return true;
        }
        LivingEntity other = footballer(p.serverLevel(), owner);
        return other != null && Teams.sameTeam(p, other);
    }

    /** Monge: dash curtinho na direção do olhar. */
    private static boolean castMonk(ServerPlayer p) {
        double yaw = Math.toRadians(p.getYRot());
        p.setDeltaMovement(-Math.sin(yaw) * 0.55D, 0.12D, Math.cos(yaw) * 0.55D);
        p.hurtMarked = true;
        MONK_UNTIL.put(p.getUUID(), p.level().getGameTime() + 8L);
        SkillFx.monk(p);
        p.serverLevel().playSound(null, p.blockPosition(), ModSounds.PEIDO.get(), SoundSource.PLAYERS, 1.3F, 1.0F);
        return true;
    }

    private static void tickMonk(ServerPlayer p, long now) {
        Long until = MONK_UNTIL.get(p.getUUID());
        if (until == null) {
            return;
        }
        if (now >= until) {
            MONK_UNTIL.remove(p.getUUID());
            return;
        }
        SkillFx.monk(p);
    }

    /** Gotham: THE ROOOOOOK. Sobe na torre, que vai reto levando tudo o que estiver na frente até bater na parede. */
    private static boolean castGotham(ServerPlayer p) {
        RookEntity rook = RookEntity.summon(p);
        if (rook == null) {
            msg(p, "message.futebol.no_room");
            return false;
        }
        ROOKS.put(p.getUUID(), rook);
        MOTION.remove(p.getUUID());
        p.serverLevel().playSound(null, p, ModSounds.THE_ROOK.get(), SoundSource.PLAYERS, 4.0F, 1.0F); // o som acompanha a torre
        return true;
    }

    // ------------------------------------------------------- "O Rei" e o Gotham

    /** Personagem secreto só vale para quem usou o item dele (o Gotham, só depois de a animação de "O Rei" terminar). */
    public static boolean isUnlocked(Player p, FootballSkill skill) {
        if (!skill.isSecret()) {
            return true;
        }
        if (skill == FootballSkill.GENERAL) {
            return data(p).getBoolean("General");
        }
        if (skill == FootballSkill.VAMPIRE) {
            return data(p).getBoolean("Vampiro");
        }
        if (skill == FootballSkill.UMBER) {
            return data(p).getBoolean("Umber");
        }
        return data(p).getBoolean("Gotham") && !RITUAL.containsKey(p.getUUID());
    }

    /** Usou a Auréola Divina: libera o General Divino. Devolve false se o item não deve ser gasto. */
    public static boolean useHalo(ServerPlayer p) {
        if (data(p).getBoolean("General")) {
            msg(p, "message.futebol.halo_used");
            return false;
        }
        data(p).putBoolean("General", true);
        SkillFx.haloEnter(p);
        p.displayClientMessage(Component.translatable("message.futebol.general_unlocked"), false);
        sync(p);
        p.server.getCommands().sendCommands(p);
        return true;
    }

    /** Usou a Máscara de Pedra: libera o Deus Vampiro. Devolve false se o item não deve ser gasto. */
    public static boolean useMask(ServerPlayer p) {
        if (data(p).getBoolean("Vampiro")) {
            msg(p, "message.futebol.mask_used");
            return false;
        }
        data(p).putBoolean("Vampiro", true);
        SkillFx.maskEnter(p);
        p.displayClientMessage(Component.translatable("message.futebol.vampire_unlocked"), false);
        sync(p);
        p.server.getCommands().sendCommands(p);
        return true;
    }

    /** Usou os Óculos Aurudo: libera o Umber. Devolve false se o item não deve ser gasto. */
    public static boolean useUmberGlasses(ServerPlayer p) {
        if (data(p).getBoolean("Umber")) {
            msg(p, "message.futebol.umber_used");
            return false;
        }
        data(p).putBoolean("Umber", true);
        UmberSkill.unlocked(p);
        p.displayClientMessage(Component.translatable("message.futebol.umber_unlocked"), false);
        sync(p);
        p.server.getCommands().sendCommands(p);
        return true;
    }

    /** A auréola gira por 2 segundos na cabeça de quem usou a ULT do General. */
    public static void spinHalo(ServerPlayer p) {
        HALO_SPIN.put(p.getUUID(), p.level().getGameTime() + 40L);
        sendFx(p, p.level().getGameTime());
    }

    /** Usou "O Rei": começa a animação que desbloqueia o Gotham. Devolve false se o item não deve ser gasto. */
    public static boolean useKing(ServerPlayer p) {
        if (data(p).getBoolean("Gotham")) {
            if (!RITUAL.containsKey(p.getUUID())) {
                msg(p, "message.futebol.king_used");
            }
            return false;
        }
        ServerLevel level = p.serverLevel();
        KingSpiritEntity king = ModEntities.KING_SPIRIT.get().create(level);
        if (king == null) {
            return false;
        }
        king.follow(p);
        level.addFreshEntity(king);
        data(p).putBoolean("Gotham", true); // grava já: sair no meio da animação não perde o desbloqueio
        RITUAL.put(p.getUUID(), level.getGameTime() + KingSpiritEntity.TOTAL_TICKS);
        level.playSound(null, p, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 0.7F);
        return true;
    }

    private static void tickRitual(ServerPlayer p, long now) {
        Long end = RITUAL.get(p.getUUID());
        if (end == null || now < end) {
            return;
        }
        RITUAL.remove(p.getUUID());
        SkillFx.kingEnter(p);
        p.displayClientMessage(Component.translatable("message.futebol.gotham_unlocked"), false);
        sync(p);
        p.server.getCommands().sendCommands(p); // /futebol skill gotham passa a aparecer para ele
    }

    private static void tickLeopard(ServerPlayer p, long now) {
        long until = data(p).getLong("LeopardUntil");
        if (until == 0L) {
            return;
        }
        if (now >= until) { // acabou: vem o cansaço
            data(p).remove("LeopardUntil");
            int slow = FutebolConfig.LEOPARD_SLOW_SECONDS.get() * 20;
            if (slow > 0) {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slow, 3, false, true)); // Lentidão IV
            }
            sync(p);
            return;
        }
        if (!hasBoots(p) || p.isSpectator()) {
            return;
        }
        BallEntity ball = nearestBall(p, 1.6D);
        if (ball == null || ball.getController() == null || ball.getController().equals(p.getUUID())) {
            return;
        }
        LivingEntity owner = footballer(p.serverLevel(), ball.getController());
        if (owner != null && !Teams.sameTeam(p, owner) && ready(LEOPARD_STEAL_CD, p, 20)) {
            stealBall(p, 1.6D);
        }
    }

    static ServerPlayer lookTarget(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        ServerPlayer best = null;
        double bestDot = 0.97D;
        double nearest = Double.MAX_VALUE; // com alguém bem na mira, vale o da frente, não o que está atrás dele
        Vec3 end = eye.add(look.scale(range));
        for (ServerPlayer other : p.serverLevel().players()) {
            if (other == p || !other.isAlive() || other.isSpectator()) {
                continue;
            }
            Vec3 to = other.getEyePosition().subtract(eye);
            double dist = to.length();
            if (dist > range || dist < 0.5D) {
                continue;
            }
            if (dist < nearest && other.getBoundingBox().inflate(0.2D).clip(eye, end).isPresent()) {
                nearest = dist;
                best = other;
            }
            double dot = to.scale(1.0D / dist).dot(look);
            if (nearest == Double.MAX_VALUE && dot > bestDot) {
                bestDot = dot;
                best = other;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------- tick

    /** Chamado todo tick de cada jogador no servidor. Só mexe em mapas pequenos: custo mínimo. */
    public static void tick(ServerPlayer p) {
        EgoSkill.tick(p, p.level().getGameTime()); // só mostra coisas: vale até com o tempo parado
        if (VampireSkill.frozen(p)) {
            return; // o tempo parou para ele: nada carrega nem acontece
        }
        UUID id = p.getUUID();
        long now = p.level().getGameTime();

        tickLeopard(p, now);
        tickBelo(p, now);
        tickMonk(p, now);
        tickRitual(p, now);
        NewSkills.tick(p, now);
        ModeSkills.tick(p, now);
        DemonSkill.tick(p, now);
        DribblerSkill.tick(p, now);
        EgoistSkill.tick(p, now);
        UmberSkill.tick(p, now);
        SecondSkill.tick(p, now);
        SpeedsterSkill.tick(p, now);
        BlockerSkill.tick(p, now);
        MasterSkills.tick(p, now);
        BossSkill.tick(p, now);
        tickCharge(p, now);

        Motion m = MOTION.get(id);
        if (m != null) {
            if (now > m.end || !(m.dive ? Keeper.is(p) : hasBoots(p))) {
                MOTION.remove(id);
            } else {
                if (m.slide || m.dive) {
                    p.setPose(Pose.SWIMMING); // deitado no carrinho / no mergulho
                }
                if (!m.dive && !m.done && tackleTouch(p, m)) {
                    m.done = true;
                }
                m.last = p.position();
            }
        }

        effects(p, id, now);
        if (now % 10L == 0L) { // avisa o cliente quando o Estilo de Rua ou o Destruidor termina
            int vision = (isStreetActive(id, now) ? 1 : 0) | (isDestroyerActive(id, now) ? 2 : 0);
            Integer last = VISION_SYNCED.put(id, vision);
            if (last == null || last != vision) {
                sync(p);
            }
        }
    }

    private static void effects(ServerPlayer p, UUID id, long now) {
        boolean leopard = isLeopardActive(p, now);
        boolean street = isStreetActive(id, now);
        if (leopard) { // rastro só enquanto anda
            Vec3 last = LAST_POS.put(id, p.position());
            if (last != null && last.distanceToSqr(p.position()) > 0.01D) {
                SkillFx.feet(p, SkillFx.PINK_TRAIL);
            }
        }
        if (isDestroyerActive(id, now) && !p.isSpectator() && !p.isInvisible()) {
            SkillFx.destroyer(p, now);
        }
        if (now % 2L == 0L && !p.isSpectator() && !p.isInvisible()) {
            if (leopard) {
                SkillFx.back(p, SkillFx.PINK);
                SkillFx.back(p, SkillFx.RED);
                SkillFx.feet(p, SkillFx.PINK);
            }
            if (street) {
                SkillFx.body(p, SkillFx.ORANGE);
            }
            if (now < LION_AURA_UNTIL.getOrDefault(id, 0L)) {
                SkillFx.back(p, SkillFx.RED);
            }
            if (isArmed(EMPEROR_UNTIL, id, now)) {
                SkillFx.back(p, SkillFx.BLUE);
            }
            if (isArmed(SHARK_UNTIL, id, now)) {
                SkillFx.feet(p, SkillFx.PINK);
            }
            if (isLionArmed(id, now)) {
                SkillFx.back(p, SkillFx.RED);
                p.serverLevel().sendParticles(ParticleTypes.SMOKE, p.getX(), p.getY() + 0.3D, p.getZ(), 3, 0.25D, 0.1D, 0.25D, 0.02D);
            }
        }
        if (now % 5L == 0L) { // avisa quem vê o jogador
            sendFx(p, now);
        }
    }

    /** Manda a aparência agora, sem esperar o próximo aviso. */
    static void refreshFx(ServerPlayer p) {
        sendFx(p, p.level().getGameTime());
    }

    /** Aparência do jogador: 1 = azul do Camaleão, 2 = óculos, 4 = auréola do General, 8 = auréola girando, 16 = peças do Egoista, 2048 = Óculos Aurudo do Umber. */
    private static void sendFx(ServerPlayer p, long now) {
        UUID id = p.getUUID();
        int flags = (data(p).contains("Copied") ? 1 : 0) | (isStreetActive(id, now) ? 2 : 0)
                | (skill(p) == FootballSkill.GENERAL ? 4 : 0) | (isArmed(HALO_SPIN, id, now) ? 12 : 0) | (EgoistSkill.active(id, now) ? 16 : 0)
                | (UmberSkill.active(id, now) ? ClientPlayerFx.UMBER : 0) | (BlockerSkill.guarding(id, now) ? ClientPlayerFx.GUARD : 0)
                | (MasterSkills.best(id, now) ? ClientPlayerFx.BEST : 0) | (MasterSkills.dancer(id, now) ? ClientPlayerFx.DANCER : 0)
                | (MasterSkills.stunned(id, now) ? ClientPlayerFx.STUNNED : 0);
        int aura = BossSkill.aura(p);
        flags |= aura == BossSkill.WALL ? ClientPlayerFx.BOSS_WALL : aura == BossSkill.BERSERKER ? ClientPlayerFx.BOSS_BERSERKER : 0;
        if (!p.isInvisible() && !p.isSpectator()) { // as figuras de partículas, desenhadas em cada cliente
            flags |= (isLionArmed(id, now) || now < LION_AURA_UNTIL.getOrDefault(id, 0L) ? ClientPlayerFx.LION : 0)
                    | (isLeopardActive(p, now) ? ClientPlayerFx.LEOPARD : 0)
                    | (ModeSkills.geniusActive(id, now) ? ClientPlayerFx.SKULL : 0)
                    | (ModeSkills.ghoulActive(id, now) ? ClientPlayerFx.GHOUL : 0)
                    | (NewSkills.jokerActive(id, now) ? ClientPlayerFx.JOKER : 0)
                    | (NewSkills.inRitual(id, now) ? ClientPlayerFx.RITUAL : 0);
        }
        Integer sent = FX_SENT.put(id, flags);
        if (flags != 0 || (sent != null && sent != 0)) {
            ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
                    new PlayerFxPacket(p.getId(), flags));
        }
    }

    private FootballManager() {}
}
