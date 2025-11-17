package com.ausuc.simplecoins.registry;

// 简化的API引用类
public class ModItems {
    public static net.minecraft.world.item.Item COPPER_COIN() {
        return com.ausuc.simplecoins.registry.ModRegistry.COPPER_COIN.get();
    }
    
    public static net.minecraft.world.item.Item SILVER_COIN() {
        return com.ausuc.simplecoins.registry.ModRegistry.SILVER_COIN.get();
    }
    
    public static net.minecraft.world.item.Item GOLD_COIN() {
        return com.ausuc.simplecoins.registry.ModRegistry.GOLD_COIN.get();
    }
    
    public static net.minecraft.world.item.Item WALLET() {
        return com.ausuc.simplecoins.registry.ModRegistry.WALLET.get();
    }
}