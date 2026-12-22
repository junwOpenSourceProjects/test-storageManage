package com.josp.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 库存 REST 接口
 *
 * @author yuhao.wang
 */
@RestController
public class StockController {

    private final StockService stockService;
    private final String keyPrefix;

    public StockController(StockService stockService,
                           @Value("${stock.key-prefix:redis_key:stock:}") String keyPrefix) {
        this.stockService = stockService;
        this.keyPrefix = keyPrefix;
    }

    @GetMapping(value = "/stock", produces = MediaType.APPLICATION_JSON_VALUE)
    public boolean stock(@RequestParam(defaultValue = "1") long commodityId) {
        String redisKey = keyPrefix + commodityId;
        long stock = stockService.stock(redisKey, 60 * 60, 2, () -> initStock(commodityId));
        return stock >= 0;
    }

    private int initStock(long commodityId) {
        return 1000;
    }

    @GetMapping(value = "/getStock", produces = MediaType.APPLICATION_JSON_VALUE)
    public Object getStock(@RequestParam(defaultValue = "1") long commodityId) {
        String redisKey = keyPrefix + commodityId;
        return stockService.getStock(redisKey);
    }

    @GetMapping(value = "/addStock", produces = MediaType.APPLICATION_JSON_VALUE)
    public Object addStock(@RequestParam(defaultValue = "2") long commodityId) {
        String redisKey = keyPrefix + commodityId;
        return stockService.addStock(redisKey, 2);
    }
}
