package com.atguigu.daijia.dispatch.xxl.job;

import com.atguigu.daijia.dispatch.mapper.XxlJobLogMapper;
import com.atguigu.daijia.dispatch.service.NewOrderService;
import com.atguigu.daijia.model.entity.dispatch.XxlJobLog;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 需要执行的具体任务
 */

@Component
public class JobHandler {

    @Autowired
    private NewOrderService newOrderService;
    @Autowired
    private XxlJobLogMapper xxlJobLogMapper;

    @XxlJob("newOrderTaskHandler")
    public void newOrderTaskHandler() {
        XxlJobLog xxlJobLog = new XxlJobLog();
        xxlJobLog.setJobId(XxlJobHelper.getJobId());//XxlJobHelper是个工具类，XxlJobHelper.getJobId()用于获取当前运行任务的任务id
        long start = System.currentTimeMillis();
        try{
            //执行任务：搜索附近司机
            newOrderService.executeTask(XxlJobHelper.getJobId());
            //成功状态
            xxlJobLog.setStatus(1);
        }
        catch (Exception e){
            xxlJobLog.setStatus(0);
            xxlJobLog.setError(e.getMessage());
            e.printStackTrace();
        }
        finally {
            //获取执行之后的时间
            long end = System.currentTimeMillis();
            //得到搜索司机运行时间
            long times = end - start;
            xxlJobLog.setTimes(times);
            xxlJobLogMapper.insert(xxlJobLog);
        }

    }

}
