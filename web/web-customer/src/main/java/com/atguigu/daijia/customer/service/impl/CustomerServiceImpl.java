package com.atguigu.daijia.customer.service.impl;

import com.atguigu.daijia.common.constant.RedisConstant;
import com.atguigu.daijia.common.execption.GuiguException;
import com.atguigu.daijia.common.result.Result;
import com.atguigu.daijia.common.result.ResultCodeEnum;
import com.atguigu.daijia.customer.client.CustomerInfoFeignClient;
import com.atguigu.daijia.customer.service.CustomerService;
import com.atguigu.daijia.model.entity.customer.CustomerLoginLog;
import com.atguigu.daijia.model.vo.customer.CustomerLoginVo;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@SuppressWarnings({"unchecked", "rawtypes"})
public class CustomerServiceImpl implements CustomerService {
    @Autowired
    private CustomerInfoFeignClient customerInfoFeignClient;
    @Autowired
    private RedisTemplate redisTemplate;

    /**
     * 乘客端登录
     * @param code
     * @return
     */
    @Override
    public String login(String code) {
        //1、请求乘客client获取openId
        Result<Long> result = customerInfoFeignClient.login(code);
        //2、这里Result同意返回中有状态码，我们先判断状态码是否为200，不为200抛异常
        if (result.getCode() != 200){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        //3、状态码为200也不一定获取openId成功，判断openId是否存在，不存在抛异常
        Long customerId = result.getData();
        if (customerId == null){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        //4、生成一个随机的token用作登录凭证，放入redis中，并设置超时时间
        String token = UUID.randomUUID().toString().replaceAll("-","");
        redisTemplate.opsForValue().set(RedisConstant.USER_LOGIN_KEY_PREFIX + token,customerId.toString(),
                RedisConstant.USER_LOGIN_KEY_TIMEOUT, TimeUnit.SECONDS);
        //返回token
        return token;
    }

    /**
     * 获取乘客登录信息
     * @param token
     * @return
     */
    @Override
    public CustomerLoginVo getCustomerLoginInfo(String token) {
        //1、查询redis中是否存在该token
        String redisKey = RedisConstant.USER_LOGIN_KEY_PREFIX + token;
        String customerId = (String) redisTemplate.opsForValue().get(redisKey);//因为我们当时存入的时候就是以String存入的
        //2、若不存在则抛出异常
        if (StringUtils.isEmpty(customerId)){//判断字符串是否为空的工具类
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        //3、否则取出redis中的customerId
        //4、请求cilent获取用户登录信息
        Result<CustomerLoginVo> result = customerInfoFeignClient.getCustomerLoginInfo(Long.parseLong(customerId));
        //判断获取信息是否正常
        if(result.getCode() != 200){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        CustomerLoginVo customerLoginVo = result.getData();
        if(customerLoginVo == null){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        //返回数据
        return customerLoginVo;
    }

    /**
     * 获取乘客登录信息，加了AOP
     * @param customerId
     * @return
     */
    @Override
    public CustomerLoginVo getCustomerInfo(Long customerId) {
        Result<CustomerLoginVo> result = customerInfoFeignClient.getCustomerLoginInfo(customerId);
        //判断获取信息是否正常
        if(result.getCode() != 200){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        CustomerLoginVo customerLoginVo = result.getData();
        if(customerLoginVo == null){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        //返回数据
        return customerLoginVo;
    }

}
