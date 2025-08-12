package com.atguigu.daijia.coupon.service.impl;

import com.atguigu.daijia.common.constant.RedisConstant;
import com.atguigu.daijia.common.execption.GuiguException;
import com.atguigu.daijia.common.result.ResultCodeEnum;
import com.atguigu.daijia.coupon.mapper.CouponInfoMapper;
import com.atguigu.daijia.coupon.mapper.CustomerCouponMapper;
import com.atguigu.daijia.coupon.service.CouponInfoService;
import com.atguigu.daijia.model.entity.coupon.CouponInfo;
import com.atguigu.daijia.model.entity.coupon.CustomerCoupon;
import com.atguigu.daijia.model.form.coupon.UseCouponForm;
import com.atguigu.daijia.model.vo.base.PageVo;
import com.atguigu.daijia.model.vo.coupon.AvailableCouponVo;
import com.atguigu.daijia.model.vo.coupon.NoReceiveCouponVo;
import com.atguigu.daijia.model.vo.coupon.NoUseCouponVo;
import com.atguigu.daijia.model.vo.coupon.UsedCouponVo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@SuppressWarnings({"unchecked", "rawtypes"})
public class CouponInfoServiceImpl extends ServiceImpl<CouponInfoMapper, CouponInfo> implements CouponInfoService {

    @Autowired
    private CouponInfoMapper couponInfoMapper;
    @Autowired
    private CustomerCouponMapper customerCouponMapper;
    @Autowired
    private RedissonClient redissonClient;

    /**
     * 查询未领取优惠券分页列表
     * @param pageParam
     * @param customerId
     * @return
     */
    @Override
    public PageVo<NoReceiveCouponVo> findNoReceivePage(Page<CouponInfo> pageParam, Long customerId) {
        IPage<NoReceiveCouponVo> pageInfo = couponInfoMapper.findNoReceivePage(pageParam, customerId);
        return new PageVo<>(pageInfo.getRecords(),pageInfo.getPages(),pageInfo.getTotal());
    }

    /**
     * 查询未使用优惠券分页列表
     * @param pageParam
     * @param customerId
     * @return
     */
    @Override
    public PageVo<NoUseCouponVo> findNoUsePage(Page<CouponInfo> pageParam, Long customerId) {
        IPage<NoUseCouponVo> pageInfo = couponInfoMapper.findNoUsePage(pageParam, customerId);
        return new PageVo<>(pageInfo.getRecords(),pageInfo.getPages(),pageInfo.getTotal());
    }

    /**
     * 查询已使用优惠券分页列表
     * @param pageParam
     * @param customerId
     * @return
     */
    @Override
    public PageVo<UsedCouponVo> findUsedPage(Page<CouponInfo> pageParam, Long customerId) {
        IPage<UsedCouponVo> pageInfo = couponInfoMapper.findUsedPage(pageParam, customerId);
        return new PageVo<>(pageInfo.getRecords(),pageInfo.getPages(),pageInfo.getTotal());
    }

    /**
     * 领取优惠券
     * @param customerId
     * @param couponId
     * @return
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public Boolean receive(Long customerId, Long couponId) {
        //首先查询优惠劵
        CouponInfo couponInfo = couponInfoMapper.selectById(couponId);
        if (couponInfo == null){
            throw new GuiguException(ResultCodeEnum.DATA_ERROR);
        }
        //判断优惠劵的过期时间
        if (couponInfo.getExpireTime().before(new Date())){
            //若过期时间在此刻之前，则说明优惠劵已经过期了
            throw new GuiguException(ResultCodeEnum.COUPON_EXPIRE);
        }
        //检查优惠劵的库存，看领取量
        if (couponInfo.getPublishCount() != 0 && couponInfo.getReceiveCount() >= couponInfo.getPublishCount()){
            throw new GuiguException(ResultCodeEnum.COUPON_LESS);
        }

        RLock lock = null;

        try{
            // 初始化分布式锁
            //每人领取限制  与 优惠券发行总数 必须保证原子性，使用customerId减少锁的粒度，增加并发能力
            //因为这里的分布式锁是预防同一个乘客大量并行请求导致重复领取优惠劵
            lock = redissonClient.getLock(RedisConstant.COUPON_LOCK + customerId);
            boolean flag = lock.tryLock(RedisConstant.COUPON_LOCK_WAIT_TIME, RedisConstant.COUPON_LOCK_LEASE_TIME, TimeUnit.SECONDS);
            if (flag){
                //查看优惠劵的每人限领的个数
                if (couponInfo.getPerLimit() > 0){
                    //说明是限领的
                    LambdaQueryWrapper<CustomerCoupon> wrapper = new LambdaQueryWrapper<>();
                    wrapper.eq(CustomerCoupon::getCouponId,couponId);
                    wrapper.eq(CustomerCoupon::getCustomerId,customerId);
                    Long count = customerCouponMapper.selectCount(wrapper);
                    if (count >= couponInfo.getPerLimit()){
                        throw new GuiguException(ResultCodeEnum.COUPON_USER_LIMIT);
                    }
                }
                //更新优惠劵的库存（减一）
                int row = couponInfoMapper.updateReceiveCount(couponId);
                //增加记录数
                if (row == 1){
                    this.saveCustomerCoupon(customerId, couponId, couponInfo.getExpireTime());
                    return true;
                }
            }
        }catch (Exception e){
            e.printStackTrace();
        }
        throw new GuiguException(ResultCodeEnum.COUPON_LESS);
    }

    /**
     * 获取未使用的最佳优惠券信息
     * @param customerId
     * @param orderAmount
     * @return
     */
    @Override
    public List<AvailableCouponVo> findAvailableCoupon(Long customerId, BigDecimal orderAmount) {
        //定义一个容器，存放符合条件可以使用的优惠劵
        List<AvailableCouponVo> availableCouponVoList = new ArrayList<>();
        //查询用户未使用的优惠劵
        List<NoUseCouponVo> list = couponInfoMapper.findNoUseList(customerId);
        //处理现金券
        List<NoUseCouponVo> typeList = list.stream().filter(item -> item.getCouponType() == 1).collect(Collectors.toList());
        for (NoUseCouponVo noUseCouponVo:typeList){
            //没门槛，则要求订单的金额要大于优惠劵的优惠金额
            BigDecimal reduceAmount = noUseCouponVo.getAmount();
            if (noUseCouponVo.getConditionAmount().doubleValue() == 0 && orderAmount.subtract(reduceAmount).doubleValue() > 0){
                availableCouponVoList.add(this.buildBestNoUseCouponVo(noUseCouponVo,reduceAmount));
            }
            //有门槛，要求订单金额大于门槛要求
            if (noUseCouponVo.getConditionAmount().doubleValue() > 0 && orderAmount.subtract(noUseCouponVo.getConditionAmount()).doubleValue() > 0){
                availableCouponVoList.add(this.buildBestNoUseCouponVo(noUseCouponVo,reduceAmount));
            }
        }
        //处理折扣券
        List<NoUseCouponVo> type2List = list.stream().filter(item -> item.getCouponType() == 2).collect(Collectors.toList());
        //按照折扣力度进行排序
        for (NoUseCouponVo noUseCouponVo:type2List){
            //首先计算折扣之后的金额
            BigDecimal discountOrderAmount =
                    orderAmount.multiply(noUseCouponVo.getDiscount()).divide(new BigDecimal(10)).setScale(2, RoundingMode.HALF_UP);
            BigDecimal reduceAmount = orderAmount.subtract(discountOrderAmount);
            //没门槛
            if (noUseCouponVo.getConditionAmount().doubleValue() == 0){
                availableCouponVoList.add(this.buildBestNoUseCouponVo(noUseCouponVo,reduceAmount));
            }
            //有门槛
            if (noUseCouponVo.getConditionAmount().doubleValue() > 0 && orderAmount.subtract(noUseCouponVo.getConditionAmount()).doubleValue() > 0){
                availableCouponVoList.add(this.buildBestNoUseCouponVo(noUseCouponVo,reduceAmount));
            }
        }
        //排序
        if (!CollectionUtils.isEmpty(availableCouponVoList)){
            Collections.sort(availableCouponVoList, new Comparator<AvailableCouponVo>() {
                @Override
                public int compare(AvailableCouponVo o1, AvailableCouponVo o2) {
                    return o1.getReduceAmount().compareTo(o2.getReduceAmount());
                }
            });
        }
        return availableCouponVoList;
    }

    /**
     * 使用优惠券
     * @param useCouponForm
     * @return
     */
    @Transactional
    @Override
    public BigDecimal useCoupon(UseCouponForm useCouponForm) {
        //获取乘客优惠劵
        CustomerCoupon customerCoupon = customerCouponMapper.selectById(useCouponForm.getCustomerCouponId());
        if (customerCoupon == null){
            throw new GuiguException(ResultCodeEnum.ARGUMENT_VALID_ERROR);
        }
        //获取优惠劵信息
        CouponInfo couponInfo = couponInfoMapper.selectById(customerCoupon.getCouponId());
        if (couponInfo == null){
            throw new GuiguException(ResultCodeEnum.ARGUMENT_VALID_ERROR);
        }
        //校验该优惠劵是否为该乘客的
        if (customerCoupon.getCustomerId() != useCouponForm.getCustomerId()){
            throw new GuiguException(ResultCodeEnum.ILLEGAL_REQUEST);
        }
        //获取减免金额
        BigDecimal reduceAmount = null;
        if (couponInfo.getCouponType() == 1){
            //现金券
            //区分有无门槛
            //没门槛
            if (couponInfo.getConditionAmount().doubleValue() == 0 && useCouponForm.getOrderAmount().subtract(couponInfo.getAmount()).doubleValue() > 0){
                reduceAmount = couponInfo.getAmount();
            }
            //有门槛
            if (couponInfo.getConditionAmount().doubleValue() >0 &&
                    useCouponForm.getOrderAmount().subtract(couponInfo.getConditionAmount()).doubleValue() > 0){
                reduceAmount = couponInfo.getAmount();
            }
        }else if (couponInfo.getCouponType() == 2){
            //折扣券
            //折扣后的价格
            BigDecimal discountOrderAmount = useCouponForm.getOrderAmount()
                    .multiply(couponInfo.getDiscount()).divide(new BigDecimal(10)).setScale(2,RoundingMode.HALF_UP);
            //没门槛
            if (couponInfo.getConditionAmount().doubleValue() == 0 && useCouponForm.getOrderAmount().subtract(couponInfo.getAmount()).doubleValue() > 0){
                reduceAmount = useCouponForm.getOrderAmount().subtract(discountOrderAmount);
            }
            //有门槛
            if (couponInfo.getConditionAmount().doubleValue() >0 &&
                    useCouponForm.getOrderAmount().subtract(couponInfo.getConditionAmount()).doubleValue() > 0){
                reduceAmount = useCouponForm.getOrderAmount().subtract(discountOrderAmount);
            }
        }
        //更新数据
        if (reduceAmount.doubleValue() > 0){
            int row = couponInfoMapper.updateUseCount(couponInfo.getId());
            if (row == 1){
                CustomerCoupon updateCustomerCoupon = new CustomerCoupon();
                updateCustomerCoupon.setId(customerCoupon.getId());
                updateCustomerCoupon.setStatus(2);
                updateCustomerCoupon.setUsedTime(new Date());
                updateCustomerCoupon.setOrderId(useCouponForm.getOrderId());
                customerCouponMapper.updateById(updateCustomerCoupon);
                return reduceAmount;
            }
        }
        throw new GuiguException(ResultCodeEnum.DATA_ERROR);
    }

    private AvailableCouponVo buildBestNoUseCouponVo(NoUseCouponVo noUseCouponVo, BigDecimal reduceAmount) {
        AvailableCouponVo bestNoUseCouponVo = new AvailableCouponVo();
        BeanUtils.copyProperties(noUseCouponVo, bestNoUseCouponVo);
        bestNoUseCouponVo.setCouponId(noUseCouponVo.getId());
        bestNoUseCouponVo.setReduceAmount(reduceAmount);
        return bestNoUseCouponVo;
    }

    private void saveCustomerCoupon(Long customerId, Long couponId, Date expireTime) {
        CustomerCoupon customerCoupon = new CustomerCoupon();
        customerCoupon.setCouponId(couponId);
        customerCoupon.setCustomerId(customerId);
        customerCoupon.setExpireTime(expireTime);
        customerCoupon.setStatus(1);
        customerCoupon.setReceiveTime(new Date());
        customerCouponMapper.insert(customerCoupon);
    }

}
