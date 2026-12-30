package com.example.futebol;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

/**
 * Jogador: o NPC de treino. Fica parado, de chuteiras, e veste a camisa ou o colete que derem para ele (botão direito).
 * Conta como jogador daquele time: recebe passe e domina a bola, mas nunca anda, chuta nem passa.
 */
@Mod.EventBusSubscriber(modid = FutebolMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class PlayerNpc extends PathfinderMob {
    /** Os que estão carregados em algum mundo do servidor (veja FootballManager.footballers). */
    static final Set<PlayerNpc> LOADED = new HashSet<>();

    public PlayerNpc(EntityType<? extends PlayerNpc> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.BOOTS.get()));
        this.setDropChance(EquipmentSlot.FEET, 0.0F);
        this.setDropChance(EquipmentSlot.CHEST, 2.0F); // a camisa volta inteira para o chão
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0D).add(Attributes.MOVEMENT_SPEED, 0.1D);
    }

    public static boolean isShirt(ItemStack stack) {
        return stack.getItem() instanceof JerseyItem || stack.getItem() instanceof VestItem;
    }

    /** Com uma camisa ou colete na mão: veste (e devolve o que ele usava). Agachado e de mão vazia: tira. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack worn = getItemBySlot(EquipmentSlot.CHEST);
        boolean strip = held.isEmpty() && hand == InteractionHand.MAIN_HAND && player.isShiftKeyDown() && !worn.isEmpty();
        if (!isShirt(held) && !strip) {
            return super.mobInteract(player, hand);
        }
        if (!level().isClientSide) {
            ItemStack old = worn.copy();
            boolean creative = player.getAbilities().instabuild;
            setItemSlot(EquipmentSlot.CHEST, held.isEmpty() ? ItemStack.EMPTY : held.copyWithCount(1));
            if (!held.isEmpty() && !creative) {
                held.shrink(1);
            }
            if (!old.isEmpty() && !(creative && player.getInventory().contains(old)) && !player.getInventory().add(old)) {
                player.drop(old, false);
            }
            playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 1.0F, 1.0F);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 20 == 0 && getHealth() < getMaxHealth()) {
            heal(1.0F);
        }
    }

    // ----------------------------------------------------------- propriedades

    @Override public boolean isPushable() { return false; } // encostar nele não tira do lugar
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean requiresCustomPersistence() { return true; }
    @Override public boolean canBeLeashed(Player player) { return false; }
    @Override public boolean canPickUpLoot() { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override protected boolean canRide(Entity vehicle) { return false; }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (level() instanceof ServerLevel) {
            LOADED.add(this);
        }
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        LOADED.remove(this);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LOADED.clear();
    }
}
