package com.example.futebol;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Receita secreta de "O Rei": capacete de ferro no meio, blocos de quartzo em volta.
 * Por ser do tipo "especial", ela funciona na bancada mas nunca aparece no livro de receitas.
 */
public class KingRecipe extends CustomRecipe {

    public KingRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        if (grid.getWidth() != 3 || grid.getHeight() != 3) {
            return false;
        }
        for (int i = 0; i < 9; i++) {
            if (!grid.getItem(i).is(i == 4 ? Items.IRON_HELMET : Items.QUARTZ_BLOCK)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess registries) {
        return new ItemStack(ModItems.KING.get());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= 3 && height >= 3;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.KING.get();
    }
}
