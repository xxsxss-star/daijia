package com.atguigu.daijia.driver.service;

import org.springframework.web.multipart.MultipartFile;

public interface FileService {

    /**
     * 上传
     * @param file
     * @return
     */
    String upload(MultipartFile file);
}
