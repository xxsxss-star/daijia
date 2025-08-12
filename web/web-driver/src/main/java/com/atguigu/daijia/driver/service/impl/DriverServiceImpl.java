package com.atguigu.daijia.driver.service.impl;

import com.atguigu.daijia.common.constant.RedisConstant;
import com.atguigu.daijia.common.execption.GuiguException;
import com.atguigu.daijia.common.result.Result;
import com.atguigu.daijia.common.result.ResultCodeEnum;
import com.atguigu.daijia.dispatch.client.NewOrderFeignClient;
import com.atguigu.daijia.driver.client.DriverInfoFeignClient;
import com.atguigu.daijia.driver.service.DriverService;
import com.atguigu.daijia.map.client.LocationFeignClient;
import com.atguigu.daijia.model.form.driver.DriverFaceModelForm;
import com.atguigu.daijia.model.form.driver.UpdateDriverAuthInfoForm;
import com.atguigu.daijia.model.vo.driver.DriverAuthInfoVo;
import com.atguigu.daijia.model.vo.driver.DriverLoginVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@SuppressWarnings({"unchecked", "rawtypes"})
public class DriverServiceImpl implements DriverService {
    @Autowired
    private DriverInfoFeignClient driverInfoFeignClient;
    @Autowired
    private RedisTemplate redisTemplate;
    @Autowired
    private LocationFeignClient locationFeignClient;
    @Autowired
    private NewOrderFeignClient newOrderFeignClient;

    /**
     * 司机端登录
     * @param code
     * @return
     */
    @Override
    public String login(String code) {
        //1、根据code调用client请求登录服务
        Result<Long> result = driverInfoFeignClient.login(code);
        //2、判断状态码是否正常
        if (result.getCode() != 200){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        //3、判断是否正常获取到数据
        Long driverId = result.getData();
        if (driverId == null){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        //4、生成token，并存储到redis中
        String token = UUID.randomUUID().toString().replaceAll("-","");
        redisTemplate.opsForValue().set(RedisConstant.USER_LOGIN_KEY_PREFIX + token,
                driverId.toString(),
                RedisConstant.USER_LOGIN_KEY_TIMEOUT,
                TimeUnit.SECONDS);
        //5、返回token
        return token;
    }

    /**
     * 获取司机端信息
     * @param driverId
     * @return
     */
    @Override
    public DriverLoginVo getDriverInfo(Long driverId) {
        //1、根据driverId请求client获取司机信息
        Result<DriverLoginVo> result = driverInfoFeignClient.getDriverInfo(driverId);
        //2、校验状态码
        if (result.getCode() != 200){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        //3、校验信息
        DriverLoginVo driverLoginVo = result.getData();
        if(driverLoginVo == null){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        //4、返回信息
        return driverLoginVo;
    }

    /**
     * 获取司机认证信息
     * @param driverId
     * @return
     */
    @Override
    public DriverAuthInfoVo getDriverAuthInfo(Long driverId) {
        //1、请求client获取司机认证信息
        Result<DriverAuthInfoVo> driverAuthInfoVoResult = driverInfoFeignClient.getDriverAuthInfo(driverId);
        DriverAuthInfoVo driverAuthInfoVo = driverAuthInfoVoResult.getData();
        //2、返回认证信息
        return driverAuthInfoVo;
    }

    /**
     * 更新司机认证信息
     * @param updateDriverAuthInfoForm
     * @return
     */
    @Override
    public Boolean updateDriverAuthInfo(UpdateDriverAuthInfoForm updateDriverAuthInfoForm) {
        //1、调用cilent去更新司机认证信息
        Result<Boolean> booleanResult = driverInfoFeignClient.updateDriverAuthInfo(updateDriverAuthInfoForm);
        //2、返回结果
        return booleanResult.getData();
    }

    /**
     * 创建司机人脸模型
     * @param driverFaceModelForm
     * @return
     */
    @Override
    public Boolean creatDriverFaceModel(DriverFaceModelForm driverFaceModelForm) {
        //1、调用cilent创建人脸识别模型
        Result<Boolean> booleanResult = driverInfoFeignClient.creatDriverFaceModel(driverFaceModelForm);
        //2、返回
        return booleanResult.getData();
    }

    /**
     * 判断司机当日是否进行过人脸识别
     * @param driverId
     * @return
     */
    @Override
    public Boolean isFaceRecognition(Long driverId) {
        return driverInfoFeignClient.isFaceRecognition(driverId).getData();
    }

    /**
     * 验证司机人脸
     * @param driverFaceModelForm
     * @return
     */
    @Override
    public Boolean verifyDriverFace(DriverFaceModelForm driverFaceModelForm) {
        return driverInfoFeignClient.verifyDriverFace(driverFaceModelForm).getData();
    }

    /**
     * 开始接单服务
     * @param driverId
     * @return
     */
    @Override
    public Boolean startService(Long driverId) {
        //1 判断司机是否完成了认证
        DriverLoginVo driverLoginVo = driverInfoFeignClient.getDriverInfo(driverId).getData();
        if(driverLoginVo.getAuthStatus() != 2){
            throw new GuiguException(ResultCodeEnum.AUTH_ERROR);
        }
        //2 判断司机是否当日进行了人脸识别认证
        Boolean isFace = driverInfoFeignClient.isFaceRecognition(driverId).getData();
        if(!isFace){
            throw new GuiguException(ResultCodeEnum.FACE_ERROR);
        }
        //3 修改司机接单状态
        //更新订单状态 1 开始接单
        driverInfoFeignClient.updateServiceStatus(driverId,1);
        //4 删除司机位置
        locationFeignClient.removeDriverLocation(driverId);
        //5 清空临时队列信息
        newOrderFeignClient.clearNewOrderQueueData(driverId);
        return true;
    }

    /**
     * 停止接单服务
     * @param driverId
     * @return
     */
    @Override
    public Boolean stopService(Long driverId) {
        //更新订单状态 1 开始接单
        driverInfoFeignClient.updateServiceStatus(driverId,0);
        //4 删除司机位置
        locationFeignClient.removeDriverLocation(driverId);
        //5 清空临时队列信息
        newOrderFeignClient.clearNewOrderQueueData(driverId);
        return true;
    }

}
