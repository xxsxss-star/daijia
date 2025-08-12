package com.atguigu.daijia.map.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.atguigu.daijia.common.execption.GuiguException;
import com.atguigu.daijia.common.result.ResultCodeEnum;
import com.atguigu.daijia.map.config.MapProperties;
import com.atguigu.daijia.map.service.MapService;
import com.atguigu.daijia.model.form.map.CalculateDrivingLineForm;
import com.atguigu.daijia.model.vo.map.DrivingLineVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@SuppressWarnings({"unchecked", "rawtypes"})
public class MapServiceImpl implements MapService {

    @Autowired
    private RestTemplate restTemplate;

    //获取配置文件里面的数据，这里只有一个参数，所以就不用一个配置文件单独处理了
    /*@Value("${tencent.map}")
    private String key;*/
    @Autowired
    private MapProperties mapProperties;

    /**
     * 计算驾驶线路
     * @param calculateDrivingLineForm
     * @return
     */
   /* @Override
    public DrivingLineVo calculateDrivingLine(CalculateDrivingLineForm calculateDrivingLineForm) {
        //1、请求腾讯地图接口
        //设置请求url
        String url = "https://apis.map.qq.com/ws/direction/v1/driving/?from={from}&to={to}&key={key}";
        //设置参数
        Map<String,String> map = new HashMap();
        map.put("from",calculateDrivingLineForm.getStartPointLatitude() + "," + calculateDrivingLineForm.getStartPointLongitude());
        map.put("to",calculateDrivingLineForm.getEndPointLatitude() + "," + calculateDrivingLineForm.getEndPointLongitude());
        map.put("key",mapProperties.getKey());
        log.info("key:{}",mapProperties.getKey());
        //2、请求接口
        JSONObject result = restTemplate.getForObject(url, JSONObject.class, map);
        //3、处理请求后的参数
        //查看请求是否正常,不正常就抛出异常
        if(result.getIntValue("status") != 0){
            throw new GuiguException(ResultCodeEnum.MAP_FAIL);
        }
        //分装返回结果
        DrivingLineVo drivingLineVo = new DrivingLineVo();
        //获取距离并将其单位转为公里
        JSONObject route = result.getJSONObject("result").getJSONArray("routes").getJSONObject(0);//只获取第一条路线
        drivingLineVo.setDistance(route.getBigDecimal("distance").divide(new BigDecimal(1000).setScale(2, RoundingMode.HALF_UP)));
        //获取时间
        drivingLineVo.setDuration(result.getBigDecimal("duration"));
        //获取方案路线坐标点串
        drivingLineVo.setPolyline(result.getJSONArray("polyline"));
        log.info("drivingLineVo:{}",drivingLineVo);
        return drivingLineVo;
    }*/

    @Override
    public DrivingLineVo calculateDrivingLine(CalculateDrivingLineForm calculateDrivingLineForm) {
        String url = "https://apis.map.qq.com/ws/direction/v1/driving/?from={from}&to={to}&key={key}";

        Map<String, String> map = new HashMap<>();
        map.put("from", calculateDrivingLineForm.getStartPointLatitude() + "," + calculateDrivingLineForm.getStartPointLongitude());
        map.put("to", calculateDrivingLineForm.getEndPointLatitude() + "," + calculateDrivingLineForm.getEndPointLongitude());
        //map.put("key", key);
        map.put("key",mapProperties.getKey());
        log.info("key:{}",mapProperties.getKey());

        JSONObject result = restTemplate.getForObject(url, JSONObject.class, map);
        int status = result.getIntValue("status");
        log.info("status:{}",status);
        if(status != 0) {
            throw new GuiguException(ResultCodeEnum.MAP_FAIL);
        }

        //返回第一条最佳线路
        JSONObject route = result.getJSONObject("result").getJSONArray("routes").getJSONObject(0);
        DrivingLineVo drivingLineVo = new DrivingLineVo();
        //单位：千米
        drivingLineVo.setDistance(route.getBigDecimal("distance").divide(new BigDecimal(1000)).setScale(2, RoundingMode.HALF_UP));
        drivingLineVo.setDuration(route.getBigDecimal("duration"));
        drivingLineVo.setPolyline(route.getJSONArray("polyline"));
        return drivingLineVo;
    }

}
