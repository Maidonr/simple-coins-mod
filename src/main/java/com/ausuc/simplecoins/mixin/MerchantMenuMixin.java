package com.ausuc.simplecoins.mixin;

import com.ausuc.simplecoins.event.TradeEventHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantMenu.class)
public abstract class MerchantMenuMixin {
    
    @Shadow
    private Merchant trader;
    
    @Shadow
    private MerchantContainer tradeContainer;
    
    /**
     * 在updateSellItem方法中注入，当交易槽位变化时尝试自动付款
     */
    @Inject(method = "updateSellItem", at = @At("TAIL"))
    private void onUpdateSellItem(CallbackInfo ci) {
        try {
            // 获取交易玩家
            Player player = this.trader.getTradingPlayer();
            if (player == null) {
                return;
            }
            
            // 调用交易事件处理器
            TradeEventHandler.tryHandleTradePayment((MerchantMenu)(Object)this, player);
            
        } catch (Exception e) {
            // 静默处理异常，避免影响原版功能
            System.err.println("交易自动付款处理出错: " + e.getMessage());
        }
    }
    
    /**
     * 在tryMoveItems方法中注入，当玩家点击交易时尝试自动付款
     */
    @Inject(method = "tryMoveItems", at = @At("HEAD"))
    private void onTryMoveItems(int selectedMerchantRecipe, CallbackInfo ci) {
        try {
            // 边界检查
            if (selectedMerchantRecipe < 0 || selectedMerchantRecipe >= ((MerchantMenu)(Object)this).getOffers().size()) {
                return;
            }
            
            // 获取交易玩家
            Player player = this.trader.getTradingPlayer();
            if (player == null) {
                return;
            }
            
            // 获取选中的交易报价
            MerchantOffer offer = ((MerchantMenu)(Object)this).getOffers().get(selectedMerchantRecipe);
            
            // 检查支付槽位是否为空，只有空的时候我们才自动填充
            if (this.tradeContainer.getItem(0).isEmpty() && this.tradeContainer.getItem(1).isEmpty()) {
                // 调用交易事件处理器
                TradeEventHandler.tryHandleTradePayment((MerchantMenu)(Object)this, player);
            }
            
        } catch (Exception e) {
            // 静默处理异常，避免影响原版功能
            System.err.println("交易点击处理出错: " + e.getMessage());
        }
    }
}