package com.example.futebol;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, FutebolMod.MOD_ID);

    public static final RegistryObject<SoundEvent> PEIDO = SOUNDS.register("peido",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(FutebolMod.MOD_ID, "peido")));
    public static final RegistryObject<SoundEvent> THE_ROOK = SOUNDS.register("the_rook",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(FutebolMod.MOD_ID, "the_rook")));

    public static final RegistryObject<SoundEvent> ZA_WARUDO = SOUNDS.register("za_warudo",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(FutebolMod.MOD_ID, "za_warudo")));

    public static final RegistryObject<SoundEvent> DANCA = SOUNDS.register("danca",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(FutebolMod.MOD_ID, "danca")));

    private ModSounds() {}
}
