// SimpleCoinsMod.java
package com.ausuc.simplecoins;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(SimpleCoinsMod.MODID)
public class SimpleCoinsMod {
    public static final String MODID = "simplecoins";
    private static final Logger LOGGER = LogManager.getLogger();

    public SimpleCoinsMod(IEventBus modEventBus) {
        LOGGER.info("=== SimpleCoinsMod 初始化开始 ===");

        // 注册物品和创造标签页
        com.ausuc.simplecoins.registry.ModRegistry.ITEMS.register(modEventBus);
        com.ausuc.simplecoins.registry.ModRegistry.CREATIVE_TABS.register(modEventBus);
        
        // 测试事件监听器
        testEventRegistration();

        LOGGER.info("=== SimpleCoinsMod 初始化完成 ===");
    }

    private void testEventRegistration() {
        try {
            LOGGER.info("开始注册事件监听器...");

            // 不要乱改我都不知道哪个是真的注册了
            new com.ausuc.simplecoins.event.CoinAutoPickupHandler();
            new com.ausuc.simplecoins.event.TradeEventHandler();

            LOGGER.info("事件监听器实例创建成功");

            // 不要乱改我都不知道哪个是真的注册了
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS
                    .register(com.ausuc.simplecoins.event.CoinAutoPickupHandler.class);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS
                    .register(com.ausuc.simplecoins.event.TradeEventHandler.class);

            LOGGER.info("事件监听器注册完成");
            

        } catch (Exception e) {
            LOGGER.error("注册事件监听器时出错: {}", e.getMessage(), e);
        }
    }

}