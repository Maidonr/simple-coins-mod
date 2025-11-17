package com.ausuc.simplecoins.registry;

import com.ausuc.simplecoins.SimpleCoinsMod;
import com.ausuc.simplecoins.item.WalletItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModRegistry {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SimpleCoinsMod.MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(
            net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, SimpleCoinsMod.MODID);
    
    // 钱币 - 使用新的registerSimpleItem方法
    public static final DeferredItem<Item> COPPER_COIN = ITEMS.registerSimpleItem("copper_coin");
    public static final DeferredItem<Item> SILVER_COIN = ITEMS.registerSimpleItem("silver_coin");
    public static final DeferredItem<Item> GOLD_COIN = ITEMS.registerSimpleItem("gold_coin");
    
    // 钱包 - 使用新的registerItem方法（非弃用版本）
    public static final DeferredItem<Item> WALLET = ITEMS.registerItem("wallet", 
            WalletItem::new, 
            properties -> properties.stacksTo(1));
    
    // 创造模式标签页 - 使用正确的DeferredHolder类型
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SIMPLE_COINS_TAB = 
            CREATIVE_TABS.register("simple_coins_tab", 
                    () -> CreativeModeTab.builder()
                            .title(net.minecraft.network.chat.Component.translatable("itemGroup." + SimpleCoinsMod.MODID))
                            .icon(() -> new ItemStack(WALLET.get()))
                            .displayItems((parameters, output) -> {
                                output.accept(COPPER_COIN.get());
                                output.accept(SILVER_COIN.get());
                                output.accept(GOLD_COIN.get());
                                output.accept(WALLET.get());
                            })
                            .build());
}