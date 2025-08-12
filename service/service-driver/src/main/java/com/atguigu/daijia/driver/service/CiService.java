package com.atguigu.daijia.driver.service;

import com.atguigu.daijia.model.vo.order.TextAuditingVo;

public interface CiService {

    /**
     * 图片上和接口
     * @param path
     * @return
     */
    public Boolean imageAuditing(String path);

    /**
     * 文本审核
     * @param content
     * @return
     */
    TextAuditingVo textAuditing(String content);
}
