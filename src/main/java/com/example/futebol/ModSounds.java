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

    private ModSounds() {}
}
