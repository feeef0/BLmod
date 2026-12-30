package com.example.futebol;

import com.example.futebol.network.ModNetwork;
import com.example.futebol.network.TimeStopPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * ULT da v31: Deus Vampiro. Para o tempo por 9 segundos ou até um gol: jogadores, bola, bichos e objetos em volta ficam parados.
 * Quem ele toca (bate, clica, domina, chuta) volta a se mexer. O cliente de cada um também congela, por TimeStopPacket.
 */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VampireSkill {
    static final int STOP_TICKS = 9 * 20;
    private static final double RANGE = 160.0D;  // em volta de onde ele estava ao usar
    private static final int GRACE = 10;         // ticks até o aviso chegar no cliente de quem parou
    private static final int MAX_IDS = 2048;

    private static final Map<Level, Stop> STOPS = new HashMap<>(); // no máximo um por mundo

    /** Alguém ou algo parado. */
    private static final class Held {
        final Entity entity;
        final long since;
        final Vec3 speed;      // devolvida quando ele se soltar
        final boolean mayfly;  // só jogador
        Vec3 at;

        Held(Entity entity, long now) {
            this.entity = entity;
            this.since = now;
            this.speed = entity.getDeltaMovement();
            this.at = entity.position();
            this.mayfly = entity instanceof Player p && p.getAbilities().mayfly;
        }
    }

    private static final class Stop {
        final UUID owner;
        final Vec3 center;
        final long until;
        final Map<UUID, Held> held = new LinkedHashMap<>();
        final Set<UUID> free = new HashSet<>(); // já soltos: não param de novo

        Stop(ServerPlayer owner, long until) {
            this.owner = owner.getUUID();
            this.center = owner.position();
            this.until = until;
        }
    }

    // ---------------------------------------------------------------- estado

    static boolean active(UUID id) {
        for (Stop stop : STOPS.values()) {
            if (stop.owner.equals(id)) {
                return true;
            }
        }
        return false;
    }

    static boolean stopped(Level level) {
        return !STOPS.isEmpty() && STOPS.containsKey(level);
    }

    /** Está parado no tempo? Só responde no servidor. */
    static boolean frozen(Entity e) {
        if (STOPS.isEmpty() || e.level().isClientSide) {
            return false;
        }
        Stop stop = STOPS.get(e.level());
        return stop != null && stop.held.containsKey(e.getUUID());
    }

    static boolean cast(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (stopped(level)) {
            FootballManager.msg(p, "message.futebol.vampire_busy");
            return false;
        }
        long now = level.getGameTime();
        Stop stop = new Stop(p, now + STOP_TICKS);
        for (Entity e : level.getAllEntities()) {
            boolean his = e.getRootVehicle() == p.getRootVehicle()
                    || (e instanceof BallEntity ball && (p.getUUID().equals(ball.getController()) || p.getUUID().equals(ball.getHolder())));
            if (!his && inRange(stop, e) && !(e instanceof Player other && !canHold(other))) {
                hold(stop, e, now);
            }
        }
        STOPS.put(level, stop);
        FootballManager.msg(p, "message.futebol.vampire_on");
        level.playSound(null, p, ModSounds.ZA_WARUDO.get(), SoundSource.PLAYERS, 4.0F, 1.0F); // 4 = ouvido a 64 blocos
        for (int i = 0; i < 48; i++) { // anel dourado no chão
            double turn = i * Math.PI / 24.0D;
            for (double r = 1.0D; r <= 3.0D; r += 1.0D) {
                level.sendParticles(SkillFx.GOLD, p.getX() + Math.cos(turn) * r, p.getY() + 0.15D, p.getZ() + Math.sin(turn) * r, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
        level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.0D, p.getZ(), 40, 0.3D, 0.6D, 0.3D, 0.2D);
        tell(level, stop);
        return true;
    }

    private static boolean inRange(Stop stop, Entity e) {
        return e.distanceToSqr(stop.center) <= RANGE * RANGE;
    }

    private static boolean canHold(Player p) {
        return p.isAlive() && !p.isSpectator();
    }

    private static void hold(Stop stop, Entity e, long now) {
        if (e instanceof BallEntity ball) {
            ball.dropGrab(); // vinha pelas Mãos Mágicas: para no ar
        }
        stop.held.put(e.getUUID(), new Held(e, now));
        e.setDeltaMovement(Vec3.ZERO);
    }

    /** Alguém tocou nele: volta a se mexer. Não faz nada com quem não está parado. */
    static void release(Entity e) {
        if (!frozen(e)) {
            return;
        }
        Stop stop = STOPS.get(e.level());
        thaw(stop.held.remove(e.getUUID()));
        stop.free.add(e.getUUID());
        tell((ServerLevel) e.level(), stop); // na hora: o empurrão do golpe vem logo depois
    }

    private static void thaw(Held held) {
        if (held.entity instanceof ServerPlayer p) {
            if (!p.isCreative() && !p.isSpectator()) {
                p.getAbilities().mayfly = held.mayfly;
            }
        } else if (!held.entity.isRemoved()) {
            held.entity.setDeltaMovement(held.speed);
            held.entity.hasImpulse = true;
            held.entity.hurtMarked = true; // manda a velocidade de volta para os clientes
        }
    }

    private static void end(Level level) {
        Stop stop = STOPS.remove(level);
        if (stop == null) {
            return;
        }
        stop.held.values().forEach(VampireSkill::thaw);
        TimeStopPacket off = new TimeStopPacket(false, 0, 0, new int[0]);
        ServerLevel server = (ServerLevel) level;
        ServerPlayer owner = server.getServer().getPlayerList().getPlayer(stop.owner);
        for (ServerPlayer p : server.players()) {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), off);
        }
        if (owner != null && owner.level() == level) {
            level.playSound(null, owner.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 2.0F, 1.4F);
        }
    }

    /** Gol: o tempo volta. */
    static void goal(ServerLevel level) {
        end(level);
    }

    /** General Divino. */
    static void cancel(ServerPlayer p) {
        endOf(p.getUUID());
    }

    private static void endOf(UUID owner) {
        for (Level level : new ArrayList<>(STOPS.keySet())) {
            if (STOPS.get(level).owner.equals(owner)) {
                end(level);
            }
        }
    }

    /** Saiu do servidor ou morreu: se era o dono, o tempo volta; se estava parado, solta antes de o jogo salvar ele. */
    static void forget(UUID id) {
        if (STOPS.isEmpty()) {
            return;
        }
        endOf(id);
        for (Stop stop : STOPS.values()) {
            Held held = stop.held.remove(id);
            if (held != null) {
                thaw(held);
            }
        }
    }

    /** Lista completa de quem está parado, para todo mundo: o cliente congela eles também. */
    private static void tell(ServerLevel level, Stop stop) {
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(stop.owner);
        int[] ids = stop.held.values().stream().limit(MAX_IDS).mapToInt(h -> h.entity.getId()).toArray();
        TimeStopPacket packet = new TimeStopPacket(true, owner == null ? 0 : owner.getId(), (int) Math.max(0L, stop.until - level.getGameTime()), ids);
        for (ServerPlayer p : level.players()) {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), packet);
        }
    }

    // ------------------------------------------------------------------ tick

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || STOPS.isEmpty() || !(event.level instanceof ServerLevel level)) {
            return;
        }
        Stop stop = STOPS.get(level);
        if (stop == null) {
            return;
        }
        long now = level.getGameTime();
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(stop.owner);
        if (owner == null || !owner.isAlive() || owner.isSpectator() || owner.level() != level || now >= stop.until) {
            end(level);
            return;
        }
        boolean changed = false;
        for (ServerPlayer p : level.players()) { // quem chegou depois também para
            if (p != owner && canHold(p) && !stop.free.contains(p.getUUID()) && !stop.held.containsKey(p.getUUID()) && inRange(stop, p)) {
                hold(stop, p, now);
                changed = true;
            }
        }
        for (Held held : new ArrayList<>(stop.held.values())) {
            Entity e = held.entity;
            if (e.isRemoved() || e.level() != level || (e instanceof Player p && !canHold(p))) {
                stop.held.remove(e.getUUID());
                stop.free.add(e.getUUID());
                thaw(held);
                changed = true;
            } else if (e instanceof ServerPlayer p) {
                keep(p, held, now);
            } else {
                e.setDeltaMovement(Vec3.ZERO);
                if (!e.isPassenger() && !e.position().equals(held.at)) {
                    e.setPos(held.at); // item, flecha, barco... ainda caem um pouquinho a cada tick
                }
            }
        }
        touchBalls(level, stop);
        if (changed || now % 20L == 0L) {
            tell(level, stop);
        }
    }

    private static void keep(ServerPlayer p, Held held, long now) {
        p.setDeltaMovement(Vec3.ZERO);
        if (!p.isCreative()) {
            p.getAbilities().mayfly = true; // parado no ar: sem isto o servidor expulsa por "voar". O cliente nem fica sabendo
        }
        double drift = p.position().distanceTo(held.at);
        if (p.isPassenger() || now - held.since <= GRACE || drift > 3.0D) { // ainda não sabia que parou, ou foi teleportado
            held.at = p.position();
        } else if (drift > 0.1D) {
            p.connection.teleport(held.at.x, held.at.y, held.at.z, p.getYRot(), p.getXRot());
        }
    }

    /** Bola parada não percebe quem encosta nela: quem está solto e passa por ela fica com a bola. */
    private static void touchBalls(ServerLevel level, Stop stop) {
        for (Held held : new ArrayList<>(stop.held.values())) {
            if (!(held.entity instanceof BallEntity ball) || ball.isDead() || ball.getHolder() != null || ball.isPassenger()) {
                continue;
            }
            for (ServerPlayer p : level.players()) {
                double dx = ball.getX() - p.getX();
                double dz = ball.getZ() - p.getZ();
                double dy = ball.getY() - p.getY();
                if (dx * dx + dz * dz > 0.81D || dy < -1.3D || dy > 2.2D || stop.held.containsKey(p.getUUID()) || !canHold(p) || p.isPassenger()
                        || !FootballManager.hasBoots(p) || ball.isProtectedFrom(p) || FootballManager.isMineOrTeammate(p, ball)) {
                    continue;
                }
                ball.stolenBy(p); // solta a bola também
                level.playSound(null, p.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.9F, 1.2F);
                break;
            }
        }
    }

    // --------------------------------------------------------------- eventos

    /** Parado de verdade: sem andar, sem pensar, sem gastar efeito nem perder ar. */
    @SubscribeEvent
    public static void onLiving(LivingEvent.LivingTickEvent event) {
        if (frozen(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (frozen(event.getEntity())) {
            event.setCanceled(true);
        } else {
            release(event.getTarget());
        }
    }

    /** Dano de alguém solto (flecha, investida...) também solta. Fogo, afogamento e outros danos esperam o tempo voltar. */
    @SubscribeEvent
    public static void onHurt(LivingAttackEvent event) {
        if (!frozen(event.getEntity())) {
            return;
        }
        Entity by = event.getSource().getEntity();
        if (by != null && !frozen(by)) {
            release(event.getEntity());
        } else if (!event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityClick(PlayerInteractEvent.EntityInteract event) {
        if (frozen(event.getEntity())) {
            event.setCanceled(true);
        } else {
            release(event.getTarget());
        }
    }

    @SubscribeEvent
    public static void onEntityClickAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (frozen(event.getEntity())) {
            event.setCanceled(true);
        } else {
            release(event.getTarget());
        }
    }

    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (frozen(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (frozen(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onHitBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (frozen(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        new ArrayList<>(STOPS.keySet()).forEach(VampireSkill::end); // antes de o mundo salvar
        STOPS.clear();
    }

    private VampireSkill() {}
}
