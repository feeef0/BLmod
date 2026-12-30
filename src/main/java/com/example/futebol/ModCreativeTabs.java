package com.example.futebol;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FutebolMod.MOD_ID);

    private static final int[] TEAM_COLORS = {
            0xFFFFFF, 0xE63946, 0x2A6FDB, 0x2FB344, 0xF4D03F, 0xFF8C1A, 0x8E44AD, 0x1B1B22};

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("futebol",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.futebol"))
                    .icon(() -> new ItemStack(ModItems.BOOTS.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.BOOTS.get());
                        output.accept(ModItems.BALL.get());
                        output.accept(ModItems.GLOVES_BLUE.get());
                        output.accept(ModItems.GLOVES_RED.get());
                        output.accept(ModItems.GLASSES.get());
                        output.accept(ModItems.HALO.get());
                        output.accept(ModItems.UMBER_GLASSES.get());
                        output.accept(ModItems.JERSEY_TAXERS.get());
                        output.accept(ModItems.JERSEY_BASTARD.get());
                        output.accept(ModItems.JERSEY_UBERS.get());
                        output.accept(ModItems.JERSEY_PXG.get());
                        output.accept(ModItems.JERSEY_MANSHINE.get());
                        output.accept(ModItems.JERSEY_BARCHA.get());
                        for (int color : TEAM_COLORS) {
                            ItemStack vest = new ItemStack(ModItems.VEST.get());
                            ((DyeableLeatherItem) vest.getItem()).setColor(vest, color);
                            output.accept(vest);
                        }
                        output.accept(ModItems.GOAL.get());
                        output.accept(ModItems.GOAL_RED.get());
                        output.accept(ModItems.GOAL_BLUE.get());
                        output.accept(ModItems.AREA_BLUE.get());
                        output.accept(ModItems.AREA_RED.get());
                        output.accept(ModItems.KEEPER_BLUE_EGG.get());
                        output.accept(ModItems.KEEPER_RED_EGG.get());
                        output.accept(ModItems.PLAYER_EGG.get());
                        output.accept(ModItems.MIDFIELD.get());
                        output.accept(ModItems.TEAM.get());
                        output.accept(ModItems.MATCH.get());
                        output.accept(ModItems.OUT_BLUE.get());
                        output.accept(ModItems.OUT_RED.get());
                    })
                    .build());

    private ModCreativeTabs() {}
}
