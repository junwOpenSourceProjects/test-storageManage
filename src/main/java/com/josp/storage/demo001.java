package com.josp.storage;

/**
 * 库存扣减方案说明与示例入口：
 * 基于 Redis Lua 原子扣减与 Redisson 分布式锁初始化库存。
 */
public class demo001 {

    public static void main(String[] args) {
        IStockCallback callback = () -> 1000;
        System.out.println("示例初始库存回调值: " + callback.getStock());
        System.out.println("Lua 扣减脚本长度: " + StockService.STOCK_LUA.length());
    }
}
