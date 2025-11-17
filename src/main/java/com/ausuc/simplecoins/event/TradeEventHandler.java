package com.ausuc.simplecoins.event;

import com.ausuc.simplecoins.item.WalletItem;
import com.ausuc.simplecoins.core.exchange.CoinExchangeCalculator;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 交易事件处理器 - 通过Mixin在updateSellItem和tryMoveItems时自动付款
 */
public class TradeEventHandler {
    private static final Logger LOGGER = LogManager.getLogger();
    
    /**
     * 处理交易自动付款 - 被Mixin调用
     */
    public static void tryHandleTradePayment(MerchantMenu menu, Player player) {
        try {
            // 获取当前激活的交易
            MerchantOffer activeOffer = getActiveOffer(menu);
            if (activeOffer == null) {
                return;
            }
            
            LOGGER.info("检测到激活交易，检查自动付款条件");
            
            // 检查交易需求是否包含钱币
            if (!containsCoins(activeOffer)) {
                return;
            }
            
            // 查找钱包
            ItemStack wallet = CoinAutoPickupHandler.findWalletOnPlayer(player);
            if (wallet.isEmpty()) {
                return;
            }
            
            // 获取交易容器
            MerchantContainer tradeContainer = getTradeContainer(menu);
            if (tradeContainer == null) {
                return;
            }
            
            // 检查支付槽位是否为空（只有空的时候我们才自动填充）
            if (!arePaymentSlotsEmpty(tradeContainer)) {
                LOGGER.info("支付槽位非空，跳过自动付款");
                return;
            }
            
            // 执行钱包付款逻辑
            processWalletPayment(player, wallet, activeOffer, tradeContainer);
            
        } catch (Exception e) {
            LOGGER.error("处理交易付款时出错", e);
        }
    }
    
    /**
     * 处理钱包付款
     */
    private static void processWalletPayment(Player player, ItemStack wallet, MerchantOffer offer, MerchantContainer tradeContainer) {
        try {
            WalletItem walletItem = (WalletItem) wallet.getItem();
            var walletAnalysis = getWalletAnalysis(wallet);
            int currentWalletValue = calculateWalletValue(walletAnalysis);
            
            // 计算交易需求总价值
            int requiredValue = calculateRequiredValue(offer);
            
            LOGGER.info("钱包价值: {}, 需求价值: {}", currentWalletValue, requiredValue);
            
            // 检查是否足够支付
            if (currentWalletValue < requiredValue) {
                if (player.level().isClientSide()) {
                    player.displayClientMessage(
                        Component.translatable("message.trade.insufficient_funds"), 
                        true
                    );
                }
                return;
            }
            
            // 计算需要"取出"的硬币数量（负数）
            int depositGold = -getCoinCount(offer.getCostA(), CoinExchangeCalculator.CoinType.GOLD) 
                             - getCoinCount(offer.getCostB(), CoinExchangeCalculator.CoinType.GOLD);
            int depositSilver = -getCoinCount(offer.getCostA(), CoinExchangeCalculator.CoinType.SILVER) 
                               - getCoinCount(offer.getCostB(), CoinExchangeCalculator.CoinType.SILVER);
            int depositCopper = -getCoinCount(offer.getCostA(), CoinExchangeCalculator.CoinType.COPPER) 
                               - getCoinCount(offer.getCostB(), CoinExchangeCalculator.CoinType.COPPER);
            
            LOGGER.info("需要取出的硬币 - 金: {}, 银: {}, 铜: {}", depositGold, depositSilver, depositCopper);
            
            // 使用现有的核心逻辑计算最优分配
            var result = walletItem.getCalculator().calculateOptimalDeposit(
                walletAnalysis, depositGold, depositSilver, depositCopper
            );
            
            // 应用结果到钱包
            if (result.canDeposit) {
                boolean success = applyDepositResult(walletItem, wallet, result, walletAnalysis.otherItems);
                if (success) {
                    LOGGER.info("钱包更新成功");
                    
                    // 创建需求钱币并放入支付槽位
                    fillPaymentSlots(tradeContainer, offer);
                    playSuccessSound(player);
                    LOGGER.info("交易自动付款完成");
                }
            }
            
        } catch (Exception e) {
            LOGGER.error("处理钱包付款时出错", e);
        }
    }
    
    /**
     * 获取激活的交易报价
     */
    private static MerchantOffer getActiveOffer(MerchantMenu menu) {
        try {
            // 通过反射获取activeOffer字段
            var field = MerchantMenu.class.getDeclaredField("activeOffer");
            field.setAccessible(true);
            return (MerchantOffer) field.get(menu);
        } catch (Exception e) {
            LOGGER.error("无法获取激活的交易报价", e);
            return null;
        }
    }
    
    /**
     * 检查支付槽位是否为空
     */
    private static boolean arePaymentSlotsEmpty(MerchantContainer tradeContainer) {
        return tradeContainer.getItem(0).isEmpty() && tradeContainer.getItem(1).isEmpty();
    }
    
    /**
     * 填充支付槽位
     */
    private static void fillPaymentSlots(MerchantContainer tradeContainer, MerchantOffer offer) {
        // 填充第一个支付槽位
        if (CoinExchangeCalculator.isCoin(offer.getCostA())) {
            tradeContainer.setItem(0, offer.getCostA().copy());
            LOGGER.info("已填充第一个支付槽位: {}", offer.getCostA());
        }
        
        // 填充第二个支付槽位
        if (!offer.getCostB().isEmpty() && CoinExchangeCalculator.isCoin(offer.getCostB())) {
            tradeContainer.setItem(1, offer.getCostB().copy());
            LOGGER.info("已填充第二个支付槽位: {}", offer.getCostB());
        }
    }
    
    // 辅助方法保持不变...
    private static MerchantContainer getTradeContainer(MerchantMenu menu) {
        try {
            var field = MerchantMenu.class.getDeclaredField("tradeContainer");
            field.setAccessible(true);
            return (MerchantContainer) field.get(menu);
        } catch (Exception e) {
            LOGGER.error("无法获取交易容器", e);
            return null;
        }
    }
    
    private static boolean containsCoins(MerchantOffer offer) {
        if (offer == null) return false;
        ItemStack costA = offer.getCostA();
        ItemStack costB = offer.getCostB();
        return CoinExchangeCalculator.isCoin(costA) || 
               (!costB.isEmpty() && CoinExchangeCalculator.isCoin(costB));
    }
    
    private static CoinExchangeCalculator.WalletAnalysis getWalletAnalysis(ItemStack wallet) {
        var contents = wallet.get(net.minecraft.core.component.DataComponents.BUNDLE_CONTENTS);
        return new CoinExchangeCalculator().analyzeWallet(contents);
    }
    
    private static int calculateWalletValue(CoinExchangeCalculator.WalletAnalysis analysis) {
        return analysis.currentGold * 100 + analysis.currentSilver * 10 + analysis.currentCopper;
    }
    
    private static int calculateRequiredValue(MerchantOffer offer) {
        int totalValue = 0;
        if (CoinExchangeCalculator.isCoin(offer.getCostA())) {
            totalValue += getStackValue(offer.getCostA());
        }
        if (!offer.getCostB().isEmpty() && CoinExchangeCalculator.isCoin(offer.getCostB())) {
            totalValue += getStackValue(offer.getCostB());
        }
        return totalValue;
    }
    
    private static int getStackValue(ItemStack stack) {
        if (!CoinExchangeCalculator.isCoin(stack)) return 0;
        return getCoinValue(stack) * stack.getCount();
    }
    
    private static int getCoinValue(ItemStack coin) {
        CoinExchangeCalculator.CoinType type = CoinExchangeCalculator.getCoinType(coin);
        if (type == null) return 0;
        switch (type) {
            case COPPER: return 1;
            case SILVER: return 10;
            case GOLD: return 100;
            default: return 0;
        }
    }
    
    private static int getCoinCount(ItemStack stack, CoinExchangeCalculator.CoinType coinType) {
        if (stack.isEmpty() || !CoinExchangeCalculator.isCoin(stack)) return 0;
        if (CoinExchangeCalculator.getCoinType(stack) == coinType) {
            return stack.getCount();
        }
        return 0;
    }
    
    private static boolean applyDepositResult(WalletItem walletItem, ItemStack wallet, 
                                            CoinExchangeCalculator.OptimalDepositResult result,
                                            java.util.List<ItemStack> otherItems) {
        try {
            var method = WalletItem.class.getDeclaredMethod("applyDepositResult", 
                ItemStack.class, CoinExchangeCalculator.OptimalDepositResult.class, java.util.List.class);
            method.setAccessible(true);
            return (boolean) method.invoke(walletItem, wallet, result, otherItems);
        } catch (Exception e) {
            LOGGER.error("应用存入结果失败: " + e.getMessage(), e);
            return false;
        }
    }
    
    private static void playSuccessSound(Player player) {
        player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 1.0F);
    }
}