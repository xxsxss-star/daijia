package com.atguigu.daijia.customer.service;

import com.atguigu.daijia.model.entity.customer.CustomerInfo;
import com.atguigu.daijia.model.vo.customer.CustomerLoginVo;
import com.baomidou.mybatisplus.extension.service.IService;

public interface CustomerInfoService extends IService<CustomerInfo> {

    /**
     * 小程序乘客登录
     * @param code
     * @return
     */
    Long login(String code);

    /**
     * 获取用户的登录信息
     * @param customerId
     * @return
     */
    CustomerLoginVo getCustomerInfo(Long customerId);

    /**
     * 获取客户OpenId
     * @param customerId
     * @return
     */
    String getCustomerOpenId(Long customerId);
}
