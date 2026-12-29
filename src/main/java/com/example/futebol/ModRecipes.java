package com.example.futebol;

import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, FutebolMod.MOD_ID);

    public static final RegistryObject<RecipeSerializer<KingRecipe>> KING = SERIALIZERS.register("o_rei",
            () -> new SimpleCraftingRecipeSerializer<>(KingRecipe::new));

    public static final RegistryObject<RecipeSerializer<HaloRecipe>> HALO = SERIALIZERS.register("aureola_divina",
            () -> new SimpleCraftingRecipeSerializer<>(HaloRecipe::new));

    public static final RegistryObject<RecipeSerializer<MaskRecipe>> MASK = SERIALIZERS.register("mascara_de_pedra",
            () -> new SimpleCraftingRecipeSerializer<>(MaskRecipe::new));

    private ModRecipes() {}
}
