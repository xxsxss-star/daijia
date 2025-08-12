package com.atguigu.daijia.driver.service.impl;

import com.atguigu.daijia.common.execption.GuiguException;
import com.atguigu.daijia.common.result.Result;
import com.atguigu.daijia.common.result.ResultCodeEnum;
import com.atguigu.daijia.driver.client.OcrFeignClient;
import com.atguigu.daijia.driver.service.OcrService;
import com.atguigu.daijia.model.vo.driver.CosUploadVo;
import com.atguigu.daijia.model.vo.driver.DriverLicenseOcrVo;
import com.atguigu.daijia.model.vo.driver.IdCardOcrVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Service
@SuppressWarnings({"unchecked", "rawtypes"})
public class OcrServiceImpl implements OcrService {
    @Autowired
    private OcrFeignClient ocrFeignClient;

    /**
     * 身份证识别
     * @param file
     * @return
     */
    @Override
    public IdCardOcrVo idCardOcr(MultipartFile file) {
        //1、调用client
        Result<IdCardOcrVo> result = ocrFeignClient.idCardOcr(file);
        //2、判断接受数据是否正常
        if(result.getCode() != 200){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
       IdCardOcrVo idCardOcrVo = result.getData();
        if(idCardOcrVo == null){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        //3、返回
        return idCardOcrVo;
    }

    /**
     * 驾驶证识别
     * @param file
     * @return
     */
    @Override
    public DriverLicenseOcrVo driverLicenseOcr(MultipartFile file) {
        //1、调用client
        Result<DriverLicenseOcrVo> result = ocrFeignClient.driverLicenseOcr(file);
        //2、判断接受数据是否正常
        if(result.getCode() != 200){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        DriverLicenseOcrVo driverLicenseOcrVo = result.getData();
        if(driverLicenseOcrVo == null){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        //3、返回
        return driverLicenseOcrVo;
    }

}
