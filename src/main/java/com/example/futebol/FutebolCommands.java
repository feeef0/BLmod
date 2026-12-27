package com.example.futebol;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** /ballcurve mostra a força do efeito; /ballcurve <valor> muda na hora (precisa de permissão de operador). */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FutebolCommands {
    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ballcurve")
                .requires(source -> source.hasPermission(2))
                .executes(context -> show(context.getSource()))
                .then(Commands.argument("valor", DoubleArgumentType.doubleArg(0.0D, 0.1D))
                        .executes(context -> {
                            FutebolConfig.BALL_CURVE.set(DoubleArgumentType.getDouble(context, "valor"));
                            FutebolConfig.SPEC.save(); // continua valendo depois de reiniciar
                            return show(context.getSource());
                        })));
    }

    private static int show(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("Força da curva: " + FutebolConfig.BALL_CURVE.get()), false);
        return 1;
    }

    private FutebolCommands() {}
}
