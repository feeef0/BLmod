package com.example.futebol;

import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Receita secreta da Máscara de Pedra: o desenho do escudo, com pedra no lugar da madeira e redstone no lugar do ferro.
 * Por ser do tipo "especial", ela funciona na bancada mas nunca aparece no livro de receitas.
 */
public class MaskRecipe extends CustomRecipe {
    private static final String SHAPE = "PRP" + "PPP" + " P ";

    public MaskRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        if (grid.getWidth() != 3 || grid.getHeight() != 3) {
            return false;
        }
        for (int i = 0; i < 9; i++) {
            char c = SHAPE.charAt(i);
            Item wanted = c == 'P' ? Items.STONE : Items.REDSTONE;
            if (c == ' ' ? !grid.getItem(i).isEmpty() : !grid.getItem(i).is(wanted)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess registries) {
        return new ItemStack(ModItems.MASK.get());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= 3 && height >= 3;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.MASK.get();
    }
}
