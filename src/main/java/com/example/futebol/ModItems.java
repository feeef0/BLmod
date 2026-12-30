package com.example.futebol;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, FutebolMod.MOD_ID);

    public static final RegistryObject<Item> BOOTS = ITEMS.register("chuteira",
            () -> new FootballBootsItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> VEST = ITEMS.register("colete",
            () -> new VestItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> GLOVES_BLUE = gloves("luvas_azul", DyeColor.BLUE);
    public static final RegistryObject<Item> GLOVES_RED = gloves("luvas_vermelha", DyeColor.RED);
    public static final RegistryObject<Item> BALL = ITEMS.register("bola",
            () -> new BallItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> GOAL = ITEMS.register("gol",
            () -> new BlockItem(ModBlocks.GOAL.get(), new Item.Properties()));
    public static final RegistryObject<Item> MIDFIELD = ITEMS.register("meio_campo",
            () -> new BlockItem(ModBlocks.MIDFIELD.get(), new Item.Properties()));
    public static final RegistryObject<Item> OUT_BLUE = ITEMS.register("fora_azul",
            () -> new BlockItem(ModBlocks.OUT_BLUE.get(), new Item.Properties()));
    public static final RegistryObject<Item> OUT_RED = ITEMS.register("fora_vermelho",
            () -> new BlockItem(ModBlocks.OUT_RED.get(), new Item.Properties()));
    public static final RegistryObject<Item> GOAL_RED = ITEMS.register("gol_vermelho",
            () -> new BlockItem(ModBlocks.GOAL_RED.get(), new Item.Properties()));
    public static final RegistryObject<Item> GOAL_BLUE = ITEMS.register("gol_azul",
            () -> new BlockItem(ModBlocks.GOAL_BLUE.get(), new Item.Properties()));
    public static final RegistryObject<Item> AREA_BLUE = ITEMS.register("area_azul",
            () -> new BlockItem(ModBlocks.AREA_BLUE.get(), new Item.Properties()));
    public static final RegistryObject<Item> AREA_RED = ITEMS.register("area_vermelha",
            () -> new BlockItem(ModBlocks.AREA_RED.get(), new Item.Properties()));
    public static final RegistryObject<Item> KEEPER_BLUE_EGG = ITEMS.register("ovo_goleiro_azul",
            () -> new ForgeSpawnEggItem(ModEntities.KEEPER_BLUE, 0x2A6FDB, 0xF2F2F2, new Item.Properties()));
    public static final RegistryObject<Item> KEEPER_RED_EGG = ITEMS.register("ovo_goleiro_vermelho",
            () -> new ForgeSpawnEggItem(ModEntities.KEEPER_RED, 0xD62F2F, 0xF2F2F2, new Item.Properties()));
    public static final RegistryObject<Item> PLAYER_EGG = ITEMS.register("ovo_jogador",
            () -> new ForgeSpawnEggItem(ModEntities.PLAYER_NPC, 0x2FB344, 0xF2F2F2, new Item.Properties()));
    public static final RegistryObject<Item> TEAM = ITEMS.register("bloco_time",
            () -> new BlockItem(ModBlocks.TEAM.get(), new Item.Properties()));
    public static final RegistryObject<Item> MATCH = ITEMS.register("bloco_partida",
            () -> new BlockItem(ModBlocks.MATCH.get(), new Item.Properties()));

    /** Aparece no rosto durante o Estilo de Rua. */
    public static final RegistryObject<Item> GLASSES = ITEMS.register("oculos",
            () -> new Item(new Item.Properties().stacksTo(1)));

    /** Item secreto: fora da aba criativa e do livro de receitas (veja KingRecipe). */
    public static final RegistryObject<Item> KING = ITEMS.register("o_rei",
            () -> new KingItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    /** Libera o personagem secreto General Divino. */
    public static final RegistryObject<Item> HALO = ITEMS.register("aureola_divina",
            () -> new HaloItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    /** Item secreto do Deus Vampiro: fora da aba criativa e do livro de receitas (veja MaskRecipe). */
    public static final RegistryObject<Item> MASK = ITEMS.register("mascara_de_pedra",
            () -> new MaskItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    /** Libera o personagem secreto Umber. Este aparece na aba criativa e não tem receita. */
    public static final RegistryObject<Item> UMBER_GLASSES = ITEMS.register("oculos_aurudo",
            () -> new UmberGlassesItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> JERSEY_TAXERS = jersey("taxers", 0);
    public static final RegistryObject<Item> JERSEY_BASTARD = jersey("bastard", 1);
    public static final RegistryObject<Item> JERSEY_UBERS = jersey("ubers", 2);
    public static final RegistryObject<Item> JERSEY_PXG = jersey("pxg", 3);
    public static final RegistryObject<Item> JERSEY_MANSHINE = jersey("manshine", 4);
    public static final RegistryObject<Item> JERSEY_BARCHA = jersey("barcha", 5);

    private static RegistryObject<Item> gloves(String id, DyeColor color) {
        return ITEMS.register(id, () -> new GlovesItem(color, new Item.Properties().stacksTo(1)));
    }

    private static RegistryObject<Item> jersey(String id, int number) {
        return ITEMS.register("camisa_" + id, () -> new JerseyItem(id, number, new Item.Properties().stacksTo(1)));
    }

    private ModItems() {}
}
