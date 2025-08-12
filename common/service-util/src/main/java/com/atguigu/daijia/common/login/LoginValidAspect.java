package com.atguigu.daijia.common.login;

import com.atguigu.daijia.common.constant.RedisConstant;
import com.atguigu.daijia.common.execption.GuiguException;
import com.atguigu.daijia.common.result.ResultCodeEnum;
import com.atguigu.daijia.common.util.AuthContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

@Component
@Aspect
@Slf4j
public class LoginValidAspect {

    @Autowired
    private HttpServletRequest httpServletRequest;
    @Autowired
    private RedisTemplate redisTemplate;


    @Around("execution(* com.atguigu.daijia.*.controller.*.*(..)) && @annotation(loginValid))")
    public Object IsValid(ProceedingJoinPoint proceedingJoinPoint, LoginValid loginValid) throws Throwable {
        log.info("登录校验Aspect");
        //1、首先取出Header中的token
        String token = httpServletRequest.getHeader("token");
        log.info("token={}",token);
        //2、判断token是否存在
        //不存在抛出异常
        if(StringUtils.isEmpty(token)){
            throw new GuiguException(ResultCodeEnum.LOGIN_AUTH);
        }
        //3、存在则从redis中取出customerId
        String customerId = (String) redisTemplate.opsForValue().get(RedisConstant.USER_LOGIN_KEY_PREFIX + token);
        //4、若token不存在，则抛出异常
        if(StringUtils.isEmpty(customerId)){
            throw new GuiguException(ResultCodeEnum.LOGIN_AUTH);
        }
        //5、存在则放入ThreadLocal中
        AuthContextHolder.setUserId(Long.parseLong(customerId));
        //6、返回
        return proceedingJoinPoint.proceed();
    }

}
