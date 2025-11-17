package com.ausuc.simplecoins.item;

import com.ausuc.simplecoins.core.exchange.CoinExchangeCalculator;
import com.ausuc.simplecoins.registry.ModRegistry;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import java.util.List; // 添加这个导入

public class WalletItem extends BundleItem {

    private final Object walletLock = new Object();
    private long lastSoundTime = 0;
    private final CoinExchangeCalculator calculator;

    public WalletItem(Properties properties) {
        super(properties);
        this.calculator = new CoinExchangeCalculator();
    }

    /**
     * 统一硬币处理方法
     */
    private boolean handleCoinDeposit(ItemStack wallet, ItemStack coins, Player player,
            SlotAccess slotAccess, boolean fromSlot) {
        synchronized (walletLock) {
            if (wallet.getCount() != 1 || !CoinExchangeCalculator.isCoin(coins) || coins.isEmpty()) {
                return false;
            }

            try {
                // 1. 分析钱包状态
                BundleContents currentContents = wallet.get(DataComponents.BUNDLE_CONTENTS);
                CoinExchangeCalculator.WalletAnalysis walletAnalysis = calculator.analyzeWallet(currentContents);

                // 2. 分析存入硬币
                CoinExchangeCalculator.CoinType coinType = CoinExchangeCalculator.getCoinType(coins);
                int depositGold = 0, depositSilver = 0, depositCopper = 0;

                switch (coinType) {
                    case GOLD -> depositGold = coins.getCount();
                    case SILVER -> depositSilver = coins.getCount();
                    case COPPER -> depositCopper = coins.getCount();
                }

                // 3. 计算最优方案
                CoinExchangeCalculator.OptimalDepositResult result = calculator.calculateOptimalDeposit(walletAnalysis,
                        depositGold, depositSilver, depositCopper);

                if (!result.canDeposit) {
                    // 完全无法存入，回退到背包
                    refundToPlayer(player, result.goldToRefund, result.silverToRefund, result.copperToRefund);
                    if (player != null && player.level().isClientSide()) {
                        player.displayClientMessage(Component.translatable("message.wallet.insufficient_space"), true);
                    }
                    return false;
                }

                // 4. 应用存入
                boolean success = applyDepositResult(wallet, result, walletAnalysis.otherItems);

                if (success) {
                    // 5. 处理源堆叠和回退
                    if (fromSlot) {
                        coins.setCount(0); // 清空槽位中的堆叠
                    } else {
                        if (slotAccess != null) {
                            slotAccess.set(ItemStack.EMPTY); // 清空鼠标堆叠
                        }
                    }

                    // 6. 回退无法存入的部分到背包
                    refundToPlayer(player, result.goldToRefund, result.silverToRefund, result.copperToRefund);

                    // 7. 播放音效
                    playInsertSound(player);

                    return true;
                }

            } catch (Exception e) {
                System.err.println("硬币存入错误: " + e.getMessage());
                e.printStackTrace();
            }

            return false;
        }
    }

    /**
     * 应用存入结果到钱包
     */
    private boolean applyDepositResult(ItemStack wallet, CoinExchangeCalculator.OptimalDepositResult result,
            List<ItemStack> otherItems) {
        try {
            BundleContents.Mutable newContents = new BundleContents.Mutable(BundleContents.EMPTY);

            // 1. 放入其他物品
            for (ItemStack item : otherItems) {
                if (newContents.tryInsert(item) == 0) {
                    return false;
                }
            }

            // 2. 放入硬币（按价值从高到低）
            if (result.goldToDeposit > 0) {
                ItemStack goldStack = new ItemStack(ModRegistry.GOLD_COIN.get(), result.goldToDeposit);
                if (newContents.tryInsert(goldStack) == 0)
                    return false;
            }
            if (result.silverToDeposit > 0) {
                ItemStack silverStack = new ItemStack(ModRegistry.SILVER_COIN.get(), result.silverToDeposit);
                if (newContents.tryInsert(silverStack) == 0)
                    return false;
            }
            if (result.copperToDeposit > 0) {
                ItemStack copperStack = new ItemStack(ModRegistry.COPPER_COIN.get(), result.copperToDeposit);
                if (newContents.tryInsert(copperStack) == 0)
                    return false;
            }

            // 3. 更新钱包
            wallet.set(DataComponents.BUNDLE_CONTENTS, newContents.toImmutable());
            return true;

        } catch (Exception e) {
            System.err.println("应用存入结果失败: " + e.getMessage());
            return false;
        }
    }

    /**
     * 回退硬币到玩家背包
     */
    private void refundToPlayer(Player player, int gold, int silver, int copper) {
        if (player == null)
            return;

        if (gold > 0) {
            ItemStack goldStack = new ItemStack(ModRegistry.GOLD_COIN.get(), gold);
            if (!player.getInventory().add(goldStack)) {
                player.drop(goldStack, false);
            }
        }
        if (silver > 0) {
            ItemStack silverStack = new ItemStack(ModRegistry.SILVER_COIN.get(), silver);
            if (!player.getInventory().add(silverStack)) {
                player.drop(silverStack, false);
            }
        }
        if (copper > 0) {
            ItemStack copperStack = new ItemStack(ModRegistry.COPPER_COIN.get(), copper);
            if (!player.getInventory().add(copperStack)) {
                player.drop(copperStack, false);
            }
        }
    }

    // 手动存入方法
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack wallet, ItemStack stackToInsert, Slot slot, ClickAction action,
            Player player, SlotAccess slotAccess) {
        synchronized (walletLock) {
            if (wallet.getCount() != 1)
                return false;

            if (CoinExchangeCalculator.isCoin(stackToInsert) && action == ClickAction.PRIMARY
                    && !stackToInsert.isEmpty()) {
                return handleCoinDeposit(wallet, stackToInsert, player, slotAccess, false);
            }

            return super.overrideOtherStackedOnMe(wallet, stackToInsert, slot, action, player, slotAccess);
        }
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack wallet, Slot slot, ClickAction action, Player player) {
        synchronized (walletLock) {
            if (wallet.getCount() != 1)
                return false;

            ItemStack stackInSlot = slot.getItem();
            if (CoinExchangeCalculator.isCoin(stackInSlot) && action == ClickAction.PRIMARY && !stackInSlot.isEmpty()) {
                return handleCoinDeposit(wallet, stackInSlot, player, null, true);
            }

            return super.overrideStackedOnOther(wallet, slot, action, player);
        }
    }

    /**
     * 自动插入方法 - 供CoinAutoPickupHandler调用
     */
    public boolean tryAutoInsert(ItemStack wallet, ItemStack coins, Player player) {
        return handleCoinDeposit(wallet, coins, player, null, false);
    }

    /**
     * 检查是否可以自动插入
     */
    public boolean canAutoInsert(ItemStack wallet, ItemStack stack) {
        synchronized (walletLock) {
            if (!CoinExchangeCalculator.isCoin(stack) || stack.isEmpty()) {
                return false;
            }

            // 简化检查：只要钱包还能放东西就可以
            BundleContents currentContents = wallet.get(DataComponents.BUNDLE_CONTENTS);
            CoinExchangeCalculator.WalletAnalysis analysis = calculator.analyzeWallet(currentContents);
            return analysis.getAvailableWeight() > 0;
        }
    }

    // 辅助方法
    private void playInsertSound(Entity entity) {
        long currentTime = System.currentTimeMillis();
        if (currentTime - lastSoundTime > 100) {
            entity.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + entity.level().getRandom().nextFloat() * 0.4F);
            lastSoundTime = currentTime;
        }
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 100;
    }

    /**
     * 获取计算器实例（供事件处理器使用）
     */
    public CoinExchangeCalculator getCalculator() {
        return this.calculator;
    }

    /**
     * 公共的applyDepositResult方法（解决访问权限问题）
     */
    public boolean applyDepositResultPublic(ItemStack wallet,
            CoinExchangeCalculator.OptimalDepositResult result,
            List<ItemStack> otherItems) {
        return applyDepositResult(wallet, result, otherItems);
    }

    
}