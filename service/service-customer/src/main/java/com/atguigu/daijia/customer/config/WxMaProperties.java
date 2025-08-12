package com.atguigu.daijia.customer.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component //TODO 这里看看用@COnfiguration注解行不行
@Data
@ConfigurationProperties(prefix = "wx.miniapp") //这里写配置文件appId和secret的前缀
public class WxMaProperties {

    private String appId;
    private String secret;

}
