package com.josp.storage;

/**
 * 获取库存回调
 *
 * @author yuhao.wang
 */
@FunctionalInterface
public interface IStockCallback {

    /**
     * 获取初始库存
     *
     * @return 初始库存数量
     */
    int getStock();
}
