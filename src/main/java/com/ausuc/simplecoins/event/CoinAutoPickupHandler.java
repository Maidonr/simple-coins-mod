package com.ausuc.simplecoins.event;

import com.ausuc.simplecoins.item.WalletItem;
import com.ausuc.simplecoins.registry.ModItems;

import net.minecraft.util.TriState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Method;
import java.util.Map;

public class CoinAutoPickupHandler {
    private static final Logger LOGGER = LogManager.getLogger();

    // Accessories API 反射相关常量
    private static final String ACCESSORIES_CAPABILITY_CLASS = "io.wispforest.accessories.api.AccessoriesCapability";
    private static final String ACCESSORIES_CONTAINER_CLASS = "io.wispforest.accessories.api.AccessoriesContainer";

    // 缓存的反射对象
    private static Class<?> accessoriesCapabilityClass;
    private static Class<?> accessoriesContainerClass;
    private static Method getMethod;
    private static Method getContainersMethod;
    private static Method getItemsMethod;

    // 初始化反射缓存
    static {
        initializeAccessoriesReflection();
    }

    /**
     * 初始化Accessories反射，缓存Class和Method对象
     */
    private static void initializeAccessoriesReflection() {
        try {
            // 加载Accessories相关类
            accessoriesCapabilityClass = Class.forName(ACCESSORIES_CAPABILITY_CLASS);
            accessoriesContainerClass = Class.forName(ACCESSORIES_CONTAINER_CLASS);

            // 获取AccessoriesCapability.get(LivingEntity)静态方法
            getMethod = accessoriesCapabilityClass.getMethod("get", net.minecraft.world.entity.LivingEntity.class);

            // 获取getContainers()实例方法
            getContainersMethod = accessoriesCapabilityClass.getMethod("getContainers");

            // 尝试获取AccessoriesContainer的获取物品方法
            try {
                getItemsMethod = accessoriesContainerClass.getMethod("getAllItems");
            } catch (NoSuchMethodException e) {
                // 尝试其他可能的方法名
                try {
                    getItemsMethod = accessoriesContainerClass.getMethod("getItems");
                } catch (NoSuchMethodException e2) {
                    LOGGER.warn("无法找到AccessoriesContainer的获取物品方法，腰带槽位扫描将不可用");
                }
            }

            LOGGER.info("Accessories反射初始化成功");

        } catch (ClassNotFoundException e) {
            LOGGER.info("Accessories模组未安装，腰带槽位扫描功能不可用");
        } catch (NoSuchMethodException e) {
            LOGGER.error("Accessories API方法未找到，腰带槽位扫描功能可能不可用", e);
        } catch (Exception e) {
            LOGGER.error("初始化Accessories反射时发生错误", e);
        }
    }

    /**
     * 检查Accessories模组是否可用
     */
    public static boolean isAccessoriesAvailable() {
        return accessoriesCapabilityClass != null && getMethod != null;
    }

    // ========== 原有的自动拾取逻辑保持不变 ==========

    @SubscribeEvent
    public static void onItemPickupPre(ItemEntityPickupEvent.Pre event) {
        LOGGER.info("物品拾取前事件触发");
        System.out.println("=== 物品拾取前事件触发 ===");

        Player player = event.getPlayer();
        ItemEntity itemEntity = event.getItemEntity();
        ItemStack pickedUpStack = itemEntity.getItem();

        System.out.println("Pre事件 - 玩家: " + player.getName().getString());
        System.out.println("Pre事件 - 物品: " + pickedUpStack);

        // 检查是否是硬币
        if (!isCoin(pickedUpStack) || pickedUpStack.isEmpty()) {
            return;
        }

        // 关键修复：只在硬币刚被玩家丢出时跳过自动拾取
        if (isRecentlyPlayerDroppedCoin(itemEntity, player)) {
            LOGGER.info("检测到玩家刚丢出的硬币，跳过自动拾取");
            System.out.println("检测到玩家刚丢出的硬币，跳过自动拾取");
            return;
        }

        // 查找钱包（现在会同时检查背包和腰带槽位）
        ItemStack wallet = findWalletOnPlayer(player);
        if (wallet.isEmpty()) {
            LOGGER.info("未找到钱包，允许原版拾取");
            return;
        }

        // 检查钱包空间
        if (wallet.getItem() instanceof WalletItem walletItem) {
            boolean canInsert = walletItem.canAutoInsert(wallet, pickedUpStack);
            LOGGER.info("钱包空间检查: {}", canInsert);
            System.out.println("钱包空间检查: " + canInsert);

            if (canInsert) {
                LOGGER.info("钱包有空间，阻止原版拾取并尝试插入");
                System.out.println("钱包有空间，阻止原版拾取并尝试插入");

                // 阻止原版拾取行为
                event.setCanPickup(TriState.FALSE);

                // 尝试将硬币放入钱包
                boolean insertSuccess = walletItem.tryAutoInsert(wallet, pickedUpStack, player);

                if (insertSuccess) {
                    // 由于tryAutoInsert内部已经处理了所有逻辑（包括回退到背包）
                    // 我们只需要销毁物品实体
                    itemEntity.discard();
                    LOGGER.info("硬币处理完成，丢弃实体");
                    System.out.println("硬币处理完成，丢弃实体");
                } else {
                    LOGGER.warn("插入操作失败，但之前检查有空间，可能存在竞态条件");
                    // 如果插入失败，允许硬币继续原版拾取流程
                    event.setCanPickup(TriState.TRUE);
                }
            }
        }
        System.out.println("=== Pre事件处理结束 ===\n");
    }

    /**
     * 查找玩家身上的钱包，优先检查腰带槽位，然后检查背包
     */
    public static ItemStack findWalletOnPlayer(Player player) {
        // 1. 优先检查腰带槽位（如果Accessories可用）
        ItemStack accessoryWallet = findWalletInAccessories(player);
        if (!accessoryWallet.isEmpty()) {
            LOGGER.info("在配件槽位中找到钱包");
            return accessoryWallet;
        }

        // 2. 然后检查主背包（保持原有逻辑）
        ItemStack inventoryWallet = findWalletInInventory(player);
        if (!inventoryWallet.isEmpty()) {
            LOGGER.info("在背包中找到钱包");
            return inventoryWallet;
        }

        LOGGER.info("未找到钱包");
        return ItemStack.EMPTY;
    }

    /**
     * 通过反射在Accessories槽位中查找钱包 - 安全版本
     */
    @SuppressWarnings("unchecked")
    private static ItemStack findWalletInAccessories(Player player) {
        // 1. 基础检查：Accessories API 是否可用
        if (!isAccessoriesAvailable()) {
            return ItemStack.EMPTY;
        }

        // 2. 新增安全阀：检查当前是否处于可能引发序列化错误的环境
        // 例如，当玩家实体正在被卸载或世界正在关闭时，跳过查找
        if (!isSafeToAccessAccessories(player)) {
            LOGGER.debug("当前环境不安全，跳过Accessories查找以避免序列化错误。");
            return ItemStack.EMPTY;
        }

        try {
            // 3. 获取AccessoriesCapability
            Object accessoryCapability = getMethod.invoke(null, player);
            if (accessoryCapability == null) {
                return ItemStack.EMPTY;
            }

            // 4. 获取所有容器
            Map<String, ?> containers = (Map<String, ?>) getContainersMethod.invoke(accessoryCapability);

            // 只查找belt容器
            Object beltContainer = containers.get("belt");
            if (beltContainer == null) {
                return ItemStack.EMPTY;
            }

            // 安全地获取基础容器并遍历
            return findWalletInContainerSafe(beltContainer);

        } catch (Exception e) {
            // 5. 更精确的异常捕获和日志记录
            // 特别是忽略与数据序列化/反序列化相关的底层异常
            if (e.getCause() instanceof java.io.IOException || e.getCause() instanceof RuntimeException
                    && e.getCause().getMessage() != null && e.getCause().getMessage().contains("serializ")) {
                LOGGER.debug("在Accessories数据不可访问时尝试读取（通常发生在保存期间，可忽略）: {}", e.getCause().getMessage());
            } else {
                // 记录其他非预期的错误
                LOGGER.error("在Accessories槽位中查找钱包时发生未知错误", e);
            }
            return ItemStack.EMPTY;
        }
    }

    /**
     * 新增方法：判断当前环境是否安全，可以访问Accessories数据
     */
    private static boolean isSafeToAccessAccessories(Player player) {
        // 检查玩家实体是否有效且未被标记为移除
        if (player.isRemoved()) {
            return false;
        }
        // 检查玩家所在的世界是否有效
        if (player.level() == null) {
            return false;
        }
        // 可以根据需要添加更多检查，例如特定的游戏阶段
        // if (player.level().isClientSide) { ... } // 如果需要，也可以选择在客户端跳过

        // 一个更积极的检查：如果知道错误发生在特定时刻（如玩家退出时），可以在此拦截
        // 例如，通过监听玩家退出事件并设置一个标志，但通常上述检查已足够。

        return true;
    }

    /**
     * 安全地在容器中查找钱包 - 只使用最基础的Container API
     */
    private static ItemStack findWalletInContainerSafe(Object container) {
        try {
            // 方法1: 尝试获取主要配件容器
            Method getAccessoriesMethod = container.getClass().getMethod("getAccessories");
            Object accessoriesContainer = getAccessoriesMethod.invoke(container);

            if (accessoriesContainer instanceof net.minecraft.world.Container) {
                ItemStack wallet = findWalletInVanillaContainer((net.minecraft.world.Container) accessoriesContainer);
                if (!wallet.isEmpty()) {
                    LOGGER.info("在主要配件容器中找到钱包");
                    return wallet;
                }
            }

            // 方法2: 尝试获取装饰配件容器
            Method getCosmeticMethod = container.getClass().getMethod("getCosmeticAccessories");
            Object cosmeticContainer = getCosmeticMethod.invoke(container);

            if (cosmeticContainer instanceof net.minecraft.world.Container) {
                ItemStack wallet = findWalletInVanillaContainer((net.minecraft.world.Container) cosmeticContainer);
                if (!wallet.isEmpty()) {
                    LOGGER.info("在装饰配件容器中找到钱包");
                    return wallet;
                }
            }

        } catch (Exception e) {
            LOGGER.error("安全查找钱包时出错", e);
        }

        return ItemStack.EMPTY;
    }

    /**
     * 使用原版Container接口遍历物品 - 最安全的方法
     */
    private static ItemStack findWalletInVanillaContainer(net.minecraft.world.Container container) {
        if (container == null)
            return ItemStack.EMPTY;

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof WalletItem) {
                LOGGER.info("在容器槽位{}找到钱包: {}", i, stack);
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * 检查是否是玩家刚丢出的硬币（只在短时间内跳过自动拾取）
     */
    private static boolean isRecentlyPlayerDroppedCoin(ItemEntity itemEntity, Player player) {
        try {
            // 方法1：检查物品实体的所有者
            Entity owner = itemEntity.getOwner();
            if (owner != null && owner.equals(player)) {
                // 关键修正：只在硬币刚被丢出时跳过自动拾取
                // 如果硬币已经存在一段时间（比如超过5秒），就允许自动拾取
                if (itemEntity.tickCount < 40) { // 100 ticks = 5秒
                    LOGGER.info("检测到玩家在1秒内丢出的硬币，跳过自动拾取");
                    return true;
                } else {
                    LOGGER.info("硬币存在时间超过1秒，允许自动拾取");
                    return false;
                }
            }

            // 方法2：检查拾取延迟（玩家丢出的硬币通常有短暂的拾取延迟）
            if (itemEntity.hasPickUpDelay() && itemEntity.tickCount < 30) {
                LOGGER.info("通过拾取延迟检测到刚丢出的硬币，跳过自动拾取");
                return true;
            }

            // 方法3：检查存在时间（非常新的物品实体可能是玩家丢出的）
            if (itemEntity.tickCount < 20) {
                LOGGER.info("通过存在时间检测到可能是刚丢出的硬币，跳过自动拾取");
                return true;
            }

        } catch (Exception e) {
            LOGGER.error("检查硬币来源时出错", e);
            // 出错时为了安全起见，跳过自动拾取
            return true;
        }

        // 默认情况下，允许自动拾取（自然掉落的硬币或存在时间较长的硬币）
        return false;
    }

    // 其他辅助方法保持不变...
    private static boolean isCoin(ItemStack stack) {
        // 修复：使用 ModItems.COPPER_COIN() 方法调用而不是字段
        boolean isCoin = stack.is(ModItems.COPPER_COIN()) ||
                stack.is(ModItems.SILVER_COIN()) ||
                stack.is(ModItems.GOLD_COIN());
        LOGGER.info("物品{}是硬币: {}", stack, isCoin);
        System.out.println("物品" + stack + "是硬币: " + isCoin);
        return isCoin;
    }

    private static ItemStack findWalletInInventory(Player player) {
        LOGGER.info("在背包中查找钱包，背包大小: {}", player.getInventory().getContainerSize());
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof WalletItem) {
                LOGGER.info("在背包槽位{}找到钱包: {}", i, stack);
                return stack;
            }
        }
        LOGGER.info("在背包中未找到钱包");
        return ItemStack.EMPTY;
    }
}