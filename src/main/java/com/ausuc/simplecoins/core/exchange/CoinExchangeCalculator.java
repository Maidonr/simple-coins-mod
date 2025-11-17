package com.ausuc.simplecoins.core.exchange;

import com.ausuc.simplecoins.registry.ModRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import java.util.ArrayList;
import java.util.List; // 添加这个导入

/**
 * 硬币兑换计算器 - 基于总价值的最优空间分配
 */
public class CoinExchangeCalculator {

    private final int copperToSilverRate;
    private final int silverToGoldRate;

    public CoinExchangeCalculator(int copperToSilverRate, int silverToGoldRate) {
        this.copperToSilverRate = copperToSilverRate;
        this.silverToGoldRate = silverToGoldRate;
    }

    public CoinExchangeCalculator() {
        this(10, 10);
    }

    /**
     * 计算最优存入结果
     */
    public static class OptimalDepositResult {
        public final int goldToDeposit;
        public final int silverToDeposit;
        public final int copperToDeposit;
        public final int goldToRefund;
        public final int silverToRefund;
        public final int copperToRefund;
        public final boolean canDeposit;

        public OptimalDepositResult(int goldToDeposit, int silverToDeposit, int copperToDeposit,
                int goldToRefund, int silverToRefund, int copperToRefund,
                boolean canDeposit) {
            this.goldToDeposit = goldToDeposit;
            this.silverToDeposit = silverToDeposit;
            this.copperToDeposit = copperToDeposit;
            this.goldToRefund = goldToRefund;
            this.silverToRefund = silverToRefund;
            this.copperToRefund = copperToRefund;
            this.canDeposit = canDeposit;
        }
    }

    /**
     * 钱包内容分析
     */
    public static class WalletAnalysis {
        public final int currentGold;
        public final int currentSilver;
        public final int currentCopper;
        public final int otherItemsWeight;
        public final List<ItemStack> otherItems;

        public WalletAnalysis(int currentGold, int currentSilver, int currentCopper,
                int otherItemsWeight, List<ItemStack> otherItems) {
            this.currentGold = currentGold;
            this.currentSilver = currentSilver;
            this.currentCopper = currentCopper;
            this.otherItemsWeight = otherItemsWeight;
            this.otherItems = otherItems;
        }

        public int getAvailableWeight() {
            return 64 - otherItemsWeight;
        }
    }

    /**
     * 分析钱包内容
     */
    public WalletAnalysis analyzeWallet(BundleContents contents) {
        int gold = 0, silver = 0, copper = 0, otherWeight = 0;
        List<ItemStack> otherItems = new ArrayList<>();

        if (contents != null) {
            for (ItemStack item : contents.items()) {
                if (isCoin(item)) {
                    CoinType type = getCoinType(item);
                    if (type != null) {
                        switch (type) {
                            case GOLD -> gold += item.getCount();
                            case SILVER -> silver += item.getCount();
                            case COPPER -> copper += item.getCount();
                        }
                    }
                } else {
                    otherWeight += item.getCount();
                    otherItems.add(item.copy());
                }
            }
        }

        return new WalletAnalysis(gold, silver, copper, otherWeight, otherItems);
    }

    /**
     * 核心计算：最优存入方案（你的算法）
     */
    public OptimalDepositResult calculateOptimalDeposit(WalletAnalysis walletAnalysis,
            int depositGold, int depositSilver, int depositCopper) {
        // 1. 计算总价值
        int totalGold = walletAnalysis.currentGold + depositGold;
        int totalSilver = walletAnalysis.currentSilver + depositSilver;
        int totalCopper = walletAnalysis.currentCopper + depositCopper;

        // 2. 兑换计算
        int totalValue = totalGold * 100 + totalSilver * 10 + totalCopper;
        int idealGold = totalValue / 100;
        int remainder = totalValue % 100;
        int idealSilver = remainder / 10;
        int idealCopper = remainder % 10;

        // 3. 空间分配（你的算法）
        int availableWeight = walletAnalysis.getAvailableWeight();

        int goldToDeposit = Math.min(idealGold, availableWeight);
        int remainingWeight = availableWeight - goldToDeposit;

        int silverToDeposit = Math.min(idealSilver, remainingWeight);
        remainingWeight -= silverToDeposit;

        int copperToDeposit = Math.min(idealCopper, remainingWeight);

        // 4. 计算回退
        int goldToRefund = idealGold - goldToDeposit;
        int silverToRefund = idealSilver - silverToDeposit;
        int copperToRefund = idealCopper - copperToDeposit;

        boolean canDeposit = (goldToDeposit > 0 || silverToDeposit > 0 || copperToDeposit > 0);

        return new OptimalDepositResult(
                goldToDeposit, silverToDeposit, copperToDeposit,
                goldToRefund, silverToRefund, copperToRefund,
                canDeposit);
    }

    // 硬币工具方法
    public enum CoinType {
        COPPER(ModRegistry.COPPER_COIN.get()),
        SILVER(ModRegistry.SILVER_COIN.get()),
        GOLD(ModRegistry.GOLD_COIN.get());

        public final net.minecraft.world.item.Item item;

        CoinType(net.minecraft.world.item.Item item) {
            this.item = item;
        }

        public static CoinType fromItem(net.minecraft.world.item.Item item) {
            for (CoinType type : values()) {
                if (type.item == item) {
                    return type;
                }
            }
            return null;
        }
    }

    public static boolean isCoin(ItemStack stack) {
        if (stack.isEmpty())
            return false;
        return CoinType.fromItem(stack.getItem()) != null;
    }

    public static CoinType getCoinType(ItemStack stack) {
        return CoinType.fromItem(stack.getItem());
    }

    /**
     * 获取硬币的面值
     */
    public static int getCoinValue(ItemStack coin) {
        CoinType type = getCoinType(coin);
        if (type == null)
            return 0;
        switch (type) {
            case COPPER:
                return 1;
            case SILVER:
                return 10;
            case GOLD:
                return 100;
            default:
                return 0;
        }
    }

    /**
     * 计算物品堆的总价值
     */
    public static int getStackValue(ItemStack stack) {
        if (!isCoin(stack))
            return 0;
        return getCoinValue(stack) * stack.getCount();
    }
}