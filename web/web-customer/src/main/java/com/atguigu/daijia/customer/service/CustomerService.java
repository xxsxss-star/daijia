package com.atguigu.daijia.customer.service;

import com.atguigu.daijia.model.vo.customer.CustomerLoginVo;

public interface CustomerService {


    /**
     * 乘客端登录
     * @param code
     * @return
     */
    String login(String code);

    /**
     * 获取乘客登录信息
     * @param token
     * @return
     */
    CustomerLoginVo getCustomerLoginInfo(String token);

    /**
     * 获取乘客登录信息,加了AOP
     * @param customerId
     * @return
     */
    CustomerLoginVo getCustomerInfo(Long customerId);
}
