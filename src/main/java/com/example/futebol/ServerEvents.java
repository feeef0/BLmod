package com.example.futebol;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.network.chat.Component;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

/** Eventos do servidor: sincronização, tick dos jogadores e comandos. */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ServerEvents {

    /** Mundos das versões antigas: as luvas de lá viram as azuis, em vez de sumirem. */
    @SubscribeEvent
    public static void onMissing(MissingMappingsEvent event) {
        for (MissingMappingsEvent.Mapping<Item> old : event.getMappings(ForgeRegistries.Keys.ITEMS, FutebolMod.MOD_ID)) {
            if (old.getKey().getPath().equals("luvas")) {
                old.remap(ModItems.GLOVES_BLUE.get());
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FootballManager.sync(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FootballManager.sync(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getVehicle() instanceof RookEntity rook) {
            rook.playerLeft(player);
        }
        if (FootballManager.isDestroyerActive(event.getEntity().getUUID(), event.getEntity().level().getGameTime())) {
            event.getEntity().removeEffect(MobEffects.MOVEMENT_SPEED); // senão voltaria só com a velocidade, sem o fluxo
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            UmberSkill.cancel(player); // tira a Velocidade dele antes de o jogo salvar
            SpeedsterSkill.cancel(player);
        }
        FootballManager.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        FootballManager.copyData(event.getOriginal(), event.getEntity());
    }

    /** Quem está sendo levado pela torre do Gotham não escapa agachando. */
    @SubscribeEvent
    public static void onMount(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() instanceof RookEntity rook
                && event.getEntityMounting() instanceof ServerPlayer player && player.isShiftKeyDown()
                && player.isAlive() && !player.isSpectator() && rook.holds(player)) {
            event.setCanceled(true);
            rook.positionRider(player); // cancelar pula o tick em que a torre moveria ele
            player.displayClientMessage(Component.translatable("message.futebol.rook_held"), true);
        }
    }

    /** A torre não é salva no mundo: ao fechar, ela solta antes a bola e quem mais estiver levando. */
    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            level.getEntities(ModEntities.ROOK.get(), rook -> true).forEach(RookEntity::crash);
        }
    }

    /** O pulo do Belo e a descida do Guardião não causam dano de queda. */
    @SubscribeEvent
    public static void onFall(net.minecraftforge.event.entity.living.LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && (FootballManager.isBeloJumping(player.getUUID()) || NewSkills.guardianFalling(player.getUUID()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            FootballManager.tick(player);
        }
    }

    /** Skill secreta só aparece nos comandos para operador ou para quem já desbloqueou. */
    private static boolean canSee(CommandSourceStack src, FootballSkill s) {
        return !s.isSecret() || src.hasPermission(2)
                || (src.getEntity() instanceof ServerPlayer player && FootballManager.isUnlocked(player, s));
    }

    /**
     * /futebol skill <nome da skill>                   (qualquer jogador)
     * /futebol skill <nome da skill> <segundos 1-3600>  (operador: muda o tempo de recarga da ULT)
     * /futebol tempos                                   (qualquer jogador: lista os tempos de recarga)
     * /futebol bola                                      (operador: solta uma bola no meio campo mais próximo)
     * /futebol ult cheia                                 (operador: enche a ULT, para testar)
     */
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("futebol");

        LiteralArgumentBuilder<CommandSourceStack> skill = Commands.literal("skill");
        for (FootballSkill s : FootballSkill.values()) {
            skill.then(Commands.literal(s.id()).requires(src -> canSee(src, s)).executes(ctx -> {
                FootballManager.setSkill(ctx.getSource().getPlayerOrException(), s);
                return 1;
            }).then(Commands.argument("segundos", IntegerArgumentType.integer(1, 3600))
                    .requires(src -> src.hasPermission(2))
                    .executes(ctx -> {
                        int seconds = IntegerArgumentType.getInteger(ctx, "segundos");
                        s.rechargeConfig().set(seconds);
                        FutebolConfig.SPEC.save(); // continua valendo depois de reiniciar
                        ctx.getSource().sendSuccess(() -> Component.translatable("message.futebol.recharge_set",
                                Component.translatable(s.key()), seconds), true);
                        return seconds;
                    })));
        }
        root.then(skill);

        // /futebol tempos: mostra em quantos segundos cada skill recarrega
        root.then(Commands.literal("tempos").executes(ctx -> {
            for (FootballSkill s : FootballSkill.values()) {
                if (!canSee(ctx.getSource(), s)) {
                    continue;
                }
                ctx.getSource().sendSuccess(() -> Component.translatable(s.key())
                        .append(" (" + s.id() + "): " + s.rechargeSeconds() + "s"), false);
            }
            return 1;
        }));

        root.then(Commands.literal("bola").requires(src -> src.hasPermission(2)).executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            ServerLevel level = player.serverLevel();
            BlockPos mid = FootballSavedData.get(level).nearest(player.blockPosition());
            if (mid != null) {
                BallEntity.spawnAt(level, mid);
            } else {
                BallEntity ball = ModEntities.BALL.get().create(level);
                if (ball != null) {
                    ball.setPos(player.getX(), player.getY(), player.getZ());
                    level.addFreshEntity(ball);
                }
            }
            return 1;
        }));

        root.then(Commands.literal("ult").requires(src -> src.hasPermission(2))
                .then(Commands.literal("cheia").executes(ctx -> {
                    FootballManager.fillUlt(ctx.getSource().getPlayerOrException());
                    return 1;
                })));

        event.getDispatcher().register(root);
    }
}
