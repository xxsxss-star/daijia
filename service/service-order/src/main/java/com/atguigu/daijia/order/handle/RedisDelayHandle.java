package com.atguigu.daijia.order.handle;

import com.atguigu.daijia.order.service.OrderInfoService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.checkerframework.checker.units.qual.A;
import org.redisson.api.RBlockingDeque;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class RedisDelayHandle {
    @Autowired
    private RedissonClient redissonClient;
    @Autowired
    private OrderInfoService orderInfoService;

    //在实例化之后执行
    @PostConstruct
    public void listener() {
        new Thread(()->{
            while (true){
                //获取到阻塞队列
                RBlockingDeque<String> blockingDeque = redissonClient.getBlockingDeque("queue_cancel");
                try {
                    //从阻塞队列中获取orderId
                    String orderId = blockingDeque.take();
                    //订单Id不为空，则调用取消订单的方法
                    if (!StringUtils.isEmpty(orderId)){
                        log.info("接收延时队列成功，订单id：{}", orderId);
                        orderInfoService.orderCancel(Long.parseLong(orderId));
                    }
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        });
    }


}
