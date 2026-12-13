package com.example.mekmulti;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

@Mod(MekMultiMod.MODID)
public class MekMultiMod {
    public static final String MODID = "mekmulti";
    public static final int TIERS = 4;

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final List<RegistryObject<Block>> CASINGS = new ArrayList<>();
    public static final List<RegistryObject<Block>> CONTROLLERS = new ArrayList<>();

    static {
        for (int i = 1; i <= TIERS; i++) {
            final int tier = i;
            CASINGS.add(reg("casing_tier" + tier, () -> new CasingBlock(tier)));
            CONTROLLERS.add(reg("controller_tier" + tier, () -> new ControllerBlock(tier)));
        }
    }

    public static final RegistryObject<BlockEntityType<ControllerBlockEntity>> CONTROLLER_BE =
        BLOCK_ENTITIES.register("controller", () ->
            BlockEntityType.Builder.of(ControllerBlockEntity::new,
                CONTROLLERS.stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.mekmulti"))
            .icon(() -> new ItemStack(CONTROLLERS.get(TIERS - 1).get()))
            .displayItems((params, out) -> {
                for (RegistryObject<Block> b : CASINGS) out.accept(b.get());
                for (RegistryObject<Block> b : CONTROLLERS) out.accept(b.get());
            })
            .build());

    private static RegistryObject<Block> reg(String name, Supplier<Block> factory) {
        RegistryObject<Block> block = BLOCKS.register(name, factory);
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    public MekMultiMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}
